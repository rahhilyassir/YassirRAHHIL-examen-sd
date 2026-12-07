from __future__ import annotations

from typing import Annotated, Any, Literal

from mcp.server.fastmcp import Context, FastMCP
from mcp.server.fastmcp.exceptions import ToolError
from mcp.server.transport_security import TransportSecuritySettings
from mcp.types import ToolAnnotations
from pydantic import Field

from .banking_api import BankingApiClient, BankingApiError
from .config import Settings
from .masking import mask_beneficiary, mask_transfer
from .security import AuthError, verify_bearer

BeneficiaryStatus = Literal["ACTIVE", "INACTIVE"]
TransferStatus = Literal["PENDING", "EXECUTED", "REJECTED", "CANCELED"]
TransferType = Literal["NORMAL", "INSTANT"]

READ_ONLY = ToolAnnotations(readOnlyHint=True, destructiveHint=False, idempotentHint=True)


def create_mcp_server(settings: Settings, api_client: BankingApiClient) -> FastMCP:
    mcp = FastMCP(
        name="banking-readonly-mcp",
        instructions=(
            "Read-only access to the authenticated customer's beneficiaries and transfers. "
            "Tools never accept a customer identifier; the caller's verified JWT defines scope."
        ),
        stateless_http=True,
        json_response=True,
        streamable_http_path="/mcp",
        transport_security=TransportSecuritySettings(
            enable_dns_rebinding_protection=True,
            allowed_hosts=list(settings.mcp_allowed_hosts),
            allowed_origins=list(settings.mcp_allowed_origins),
        ),
    )

    @mcp.tool(
        name="list_beneficiaries",
        description=(
            "List the authenticated customer's beneficiaries. Optional status filter and "
            "name/RIB search. Read-only."
        ),
        annotations=READ_ONLY,
        structured_output=True,
    )
    async def list_beneficiaries(
        ctx: Context,
        status: BeneficiaryStatus | None = None,
        query: Annotated[str | None, Field(max_length=80)] = None,
        limit: Annotated[int, Field(ge=1, le=50)] = 20,
    ) -> dict[str, Any]:
        authorization = _authorization(ctx, settings)
        try:
            rows = await api_client.list_beneficiaries(
                authorization, status=status, query=query, limit=limit
            )
        except BankingApiError as exc:
            raise _tool_error(exc) from exc
        masked = [mask_beneficiary(row) for row in rows]
        return {
            "count": len(masked),
            "beneficiaries": masked,
            "source": "banking-read-api",
            "readOnly": True,
        }

    @mcp.tool(
        name="get_beneficiary",
        description=(
            "Retrieve one beneficiary owned by the authenticated customer. Read-only; "
            "another customer's record is not accessible."
        ),
        annotations=READ_ONLY,
        structured_output=True,
    )
    async def get_beneficiary(
        ctx: Context,
        beneficiary_id: Annotated[str, Field(min_length=1, max_length=36)],
    ) -> dict[str, Any]:
        authorization = _authorization(ctx, settings)
        try:
            row = await api_client.get_beneficiary(authorization, beneficiary_id)
        except BankingApiError as exc:
            raise _tool_error(exc) from exc
        return {
            "beneficiary": mask_beneficiary(row),
            "source": "banking-read-api",
            "readOnly": True,
        }

    @mcp.tool(
        name="list_transfers",
        description=(
            "List the authenticated customer's transfer history with optional status, "
            "type and beneficiary filters. Read-only."
        ),
        annotations=READ_ONLY,
        structured_output=True,
    )
    async def list_transfers(
        ctx: Context,
        status: TransferStatus | None = None,
        transfer_type: TransferType | None = None,
        beneficiary_id: Annotated[str | None, Field(min_length=1, max_length=36)] = None,
        limit: Annotated[int, Field(ge=1, le=50)] = 20,
    ) -> dict[str, Any]:
        authorization = _authorization(ctx, settings)
        try:
            rows = await api_client.list_transfers(
                authorization,
                status=status,
                transfer_type=transfer_type,
                beneficiary_id=beneficiary_id,
                limit=limit,
            )
        except BankingApiError as exc:
            raise _tool_error(exc) from exc
        masked = [mask_transfer(row) for row in rows]
        return {
            "count": len(masked),
            "transfers": masked,
            "source": "banking-read-api",
            "readOnly": True,
        }

    @mcp.tool(
        name="get_transfer",
        description=(
            "Retrieve one transfer owned by the authenticated customer, including its "
            "current status. Read-only; cannot execute, cancel or reject."
        ),
        annotations=READ_ONLY,
        structured_output=True,
    )
    async def get_transfer(
        ctx: Context,
        transfer_id: Annotated[str, Field(min_length=1, max_length=36)],
    ) -> dict[str, Any]:
        authorization = _authorization(ctx, settings)
        try:
            row = await api_client.get_transfer(authorization, transfer_id)
        except BankingApiError as exc:
            raise _tool_error(exc) from exc
        return {
            "transfer": mask_transfer(row),
            "source": "banking-read-api",
            "readOnly": True,
        }

    return mcp


def _authorization(ctx: Context, settings: Settings) -> str:
    request = ctx.request_context.request
    if request is None:
        raise ToolError("Missing HTTP request context; no caller identity is available.")
    header = request.headers.get("authorization")
    if not header:
        raise ToolError("Unauthorized: the MCP request did not carry a Bearer token.")
    try:
        verify_bearer(header, settings)
    except AuthError as exc:
        raise ToolError(f"Unauthorized: {exc.message}") from exc
    return header


def _tool_error(error: BankingApiError) -> ToolError:
    if error.status_code == 404:
        return ToolError("NOT_FOUND: the requested record was not found for this customer.")
    if error.status_code in (401, 403):
        return ToolError("UNAUTHORIZED: the banking service rejected the caller identity.")
    if error.status_code >= 500 or error.status_code == 0:
        return ToolError(f"BANKING_API_UNAVAILABLE: {error.message}")
    return ToolError(f"{error.code}: {error.message}")
