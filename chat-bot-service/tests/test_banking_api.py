from __future__ import annotations

import httpx
import pytest
from app.banking_api import BankingApiClient, BankingApiError


@pytest.mark.asyncio
async def test_forwards_authorization_and_query_parameters() -> None:
    seen: dict[str, object] = {}

    async def handler(request: httpx.Request) -> httpx.Response:
        seen["auth"] = request.headers.get("Authorization")
        seen["path"] = request.url.path
        seen["status"] = request.url.params.get("status")
        seen["limit"] = request.url.params.get("limit")
        return httpx.Response(
            200,
            json=[
                {
                    "id": "b1",
                    "firstName": "Mouna",
                    "lastName": "Alaoui",
                    "rib": "022780000098765432101218",
                    "personType": "INDIVIDUAL",
                    "status": "ACTIVE",
                }
            ],
        )

    async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as http:
        api = BankingApiClient("http://gateway:8080", client=http)
        rows = await api.list_beneficiaries("Bearer caller-token", status="ACTIVE", limit=5)

    assert seen["auth"] == "Bearer caller-token"
    assert seen["path"] == "/api/beneficiaries"
    assert seen["status"] == "ACTIVE"
    assert seen["limit"] == "5"
    assert rows[0]["id"] == "b1"


@pytest.mark.asyncio
async def test_omits_none_query_parameters() -> None:
    seen: dict[str, object] = {}

    async def handler(request: httpx.Request) -> httpx.Response:
        seen["params"] = dict(request.url.params)
        return httpx.Response(200, json=[])

    async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as http:
        api = BankingApiClient("http://gateway:8080", client=http)
        await api.list_transfers("Bearer token", limit=10)

    assert seen["params"] == {"limit": "10"}


@pytest.mark.asyncio
async def test_maps_not_found_error() -> None:
    async def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(
            404,
            json={
                "code": "TRANSFER_NOT_FOUND",
                "message": "Transfer not found.",
            },
        )

    async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as http:
        api = BankingApiClient("http://gateway:8080", client=http)
        with pytest.raises(BankingApiError) as failure:
            await api.get_transfer("Bearer token", "unknown")

    assert failure.value.status_code == 404
    assert failure.value.code == "TRANSFER_NOT_FOUND"


@pytest.mark.asyncio
async def test_maps_network_failure_to_503() -> None:
    async def handler(request: httpx.Request) -> httpx.Response:
        raise httpx.ConnectError("connection refused", request=request)

    async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as http:
        api = BankingApiClient("http://gateway:8080", client=http)
        with pytest.raises(BankingApiError) as failure:
            await api.list_beneficiaries("Bearer token")

    assert failure.value.status_code == 503
    assert failure.value.code == "BANKING_API_UNAVAILABLE"


@pytest.mark.asyncio
async def test_rejects_missing_caller_token() -> None:
    api = BankingApiClient("http://gateway:8080")
    try:
        with pytest.raises(BankingApiError) as failure:
            await api.list_beneficiaries("")
        assert failure.value.status_code == 401
    finally:
        await api.aclose()
