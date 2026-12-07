from __future__ import annotations

from typing import Any

import httpx
import pytest
from app.banking_api import BankingApiError
from app.config import Settings
from app.mcp_server import create_mcp_server
from mcp import ClientSession
from mcp.client.streamable_http import streamablehttp_client

from tests.conftest import make_settings, make_token

BENEFICIARY = {
    "id": "b1",
    "firstName": "Mouna",
    "lastName": "Alaoui",
    "rib": "022780000098765432101218",
    "personType": "INDIVIDUAL",
    "status": "ACTIVE",
    "createdAt": "2026-01-01T00:00:00Z",
}
TRANSFER = {
    "id": "t1",
    "beneficiaryId": "b1",
    "beneficiaryFirstName": "Mouna",
    "beneficiaryLastName": "Alaoui",
    "sourceAccountRib": "011780000012345678901232",
    "amount": 150.00,
    "currency": "MAD",
    "description": "Rent",
    "type": "NORMAL",
    "status": "PENDING",
    "requestedAt": "2026-01-01T00:00:00Z",
}


class StubBankingApi:
    def __init__(self) -> None:
        self.fail_list = False

    async def list_beneficiaries(
        self,
        authorization: str,
        *,
        status: str | None = None,
        query: str | None = None,
        limit: int = 20,
    ) -> list[dict[str, Any]]:
        if self.fail_list:
            raise BankingApiError(
                503, "BANKING_API_UNAVAILABLE", "The banking service is unavailable."
            )
        return [BENEFICIARY]

    async def get_beneficiary(self, authorization: str, beneficiary_id: str) -> dict[str, Any]:
        if beneficiary_id == "missing":
            raise BankingApiError(404, "BENEFICIARY_NOT_FOUND", "Beneficiary not found.")
        return BENEFICIARY

    async def list_transfers(self, authorization: str, **kwargs: Any) -> list[dict[str, Any]]:
        return [TRANSFER]

    async def get_transfer(self, authorization: str, transfer_id: str) -> dict[str, Any]:
        if transfer_id == "missing":
            raise BankingApiError(404, "TRANSFER_NOT_FOUND", "Transfer not found.")
        return TRANSFER


async def _with_session(settings: Settings, mcp, auth_header: str | None):
    starlette_app = mcp.streamable_http_app()
    transport = httpx.ASGITransport(app=starlette_app)

    def factory(headers=None, timeout=None, auth=None):
        return httpx.AsyncClient(
            transport=transport,
            base_url="http://localhost:8000",
            headers=headers,
            timeout=timeout,
            auth=auth,
        )

    headers = {"Authorization": auth_header} if auth_header else {}
    async with mcp.session_manager.run():
        async with streamablehttp_client(
            "http://localhost:8000/mcp",
            headers=headers,
            httpx_client_factory=factory,
        ) as (read_stream, write_stream, _):
            async with ClientSession(read_stream, write_stream) as session:
                await session.initialize()
                yield session


@pytest.mark.asyncio
async def test_mcp_advertises_only_read_only_tools() -> None:
    settings = make_settings()
    mcp = create_mcp_server(settings, StubBankingApi())
    token = make_token(settings)

    async for session in _with_session(settings, mcp, f"Bearer {token}"):
        result = await session.list_tools()

    names = {tool.name for tool in result.tools}
    assert names == {"list_beneficiaries", "get_beneficiary", "list_transfers", "get_transfer"}
    assert not any(
        word in name
        for name in names
        for word in ("create", "cancel", "execute", "reject", "update", "delete")
    )
    for tool in result.tools:
        properties = (tool.inputSchema or {}).get("properties", {})
        assert "customer_id" not in properties
        assert "customerId" not in properties


@pytest.mark.asyncio
async def test_mcp_tool_invocation_returns_masked_customer_data() -> None:
    settings = make_settings()
    mcp = create_mcp_server(settings, StubBankingApi())
    token = make_token(settings)

    async for session in _with_session(settings, mcp, f"Bearer {token}"):
        result = await session.call_tool("list_beneficiaries", {"status": "ACTIVE"})
        transfer_result = await session.call_tool("get_transfer", {"transfer_id": "t1"})

    assert result.isError is False
    assert result.structuredContent["count"] == 1
    beneficiary = result.structuredContent["beneficiaries"][0]
    assert beneficiary["rib"] == "****1218"
    assert "022780000098765432101218" not in str(result.structuredContent)

    assert transfer_result.isError is False
    transfer = transfer_result.structuredContent["transfer"]
    assert transfer["sourceAccountRib"] == "****1232"
    assert transfer["amount"] == "150.00"


@pytest.mark.asyncio
async def test_mcp_rejects_missing_or_invalid_caller_identity() -> None:
    settings = make_settings()

    missing_mcp = create_mcp_server(settings, StubBankingApi())
    async for session in _with_session(settings, missing_mcp, None):
        missing = await session.call_tool("list_beneficiaries", {})

    assert missing.isError is True
    assert "Unauthorized" in str(missing.content)

    invalid_mcp = create_mcp_server(settings, StubBankingApi())
    async for session in _with_session(settings, invalid_mcp, "Bearer invalid-token"):
        invalid = await session.call_tool("list_beneficiaries", {})

    assert invalid.isError is True
    assert "Unauthorized" in str(invalid.content)


@pytest.mark.asyncio
async def test_mcp_rejects_operator_only_token() -> None:
    settings = make_settings()
    mcp = create_mcp_server(settings, StubBankingApi())
    token = make_token(settings, roles=("OPERATOR",))

    async for session in _with_session(settings, mcp, f"Bearer {token}"):
        result = await session.call_tool("list_beneficiaries", {})

    assert result.isError is True
    assert "Unauthorized" in str(result.content)


@pytest.mark.asyncio
async def test_mcp_reports_not_found_and_business_outage_clearly() -> None:
    settings = make_settings()
    api = StubBankingApi()
    mcp = create_mcp_server(settings, api)
    token = make_token(settings)

    async for session in _with_session(settings, mcp, f"Bearer {token}"):
        missing = await session.call_tool("get_beneficiary", {"beneficiary_id": "missing"})

    assert missing.isError is True
    assert "NOT_FOUND" in str(missing.content)

    api.fail_list = True
    outage_mcp = create_mcp_server(settings, api)
    async for session in _with_session(settings, outage_mcp, f"Bearer {token}"):
        outage = await session.call_tool("list_beneficiaries", {})

    assert outage.isError is True
    assert "BANKING_API_UNAVAILABLE" in str(outage.content)
