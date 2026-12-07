from __future__ import annotations

from typing import Any

import httpx


class BankingApiError(RuntimeError):
    def __init__(self, status_code: int, code: str, message: str):
        super().__init__(message)
        self.status_code = status_code
        self.code = code
        self.message = message


class BankingApiClient:
    """
    Read-only client for the business read APIs. Every call forwards the exact caller
    JWT; no customer id is ever accepted from the model or request body.
    """

    def __init__(
        self,
        base_url: str,
        *,
        timeout_seconds: float = 10.0,
        client: httpx.AsyncClient | None = None,
    ):
        self._base_url = base_url.rstrip("/")
        self._owns_client = client is None
        self._client = client or httpx.AsyncClient(
            timeout=httpx.Timeout(timeout_seconds, connect=min(3.0, timeout_seconds))
        )

    async def aclose(self) -> None:
        if self._owns_client:
            await self._client.aclose()

    async def list_beneficiaries(
        self,
        authorization: str,
        *,
        status: str | None = None,
        query: str | None = None,
        limit: int = 20,
    ) -> list[dict[str, Any]]:
        params = {
            "status": status,
            "query": query,
            "limit": limit,
        }
        payload = await self._get("/api/beneficiaries", authorization, params)
        return payload if isinstance(payload, list) else []

    async def get_beneficiary(self, authorization: str, beneficiary_id: str) -> dict[str, Any]:
        payload = await self._get(f"/api/beneficiaries/{beneficiary_id}", authorization, None)
        if not isinstance(payload, dict):
            raise BankingApiError(
                502, "BANKING_API_INVALID_RESPONSE", "Unexpected beneficiary response."
            )
        return payload

    async def list_transfers(
        self,
        authorization: str,
        *,
        status: str | None = None,
        transfer_type: str | None = None,
        beneficiary_id: str | None = None,
        limit: int = 20,
    ) -> list[dict[str, Any]]:
        params = {
            "status": status,
            "type": transfer_type,
            "beneficiaryId": beneficiary_id,
            "limit": limit,
        }
        payload = await self._get("/api/transfers", authorization, params)
        return payload if isinstance(payload, list) else []

    async def get_transfer(self, authorization: str, transfer_id: str) -> dict[str, Any]:
        payload = await self._get(f"/api/transfers/{transfer_id}", authorization, None)
        if not isinstance(payload, dict):
            raise BankingApiError(
                502, "BANKING_API_INVALID_RESPONSE", "Unexpected transfer response."
            )
        return payload

    async def _get(
        self,
        path: str,
        authorization: str,
        params: dict[str, Any] | None,
    ) -> Any:
        if not authorization:
            raise BankingApiError(401, "UNAUTHORIZED", "A caller token is required.")
        cleaned_params = (
            {key: value for key, value in params.items() if value is not None} if params else None
        )
        try:
            response = await self._client.get(
                self._base_url + path,
                headers={
                    "Authorization": authorization,
                    "Accept": "application/json",
                },
                params=cleaned_params,
            )
        except httpx.RequestError as exc:
            raise BankingApiError(
                503,
                "BANKING_API_UNAVAILABLE",
                "The banking service is currently unavailable.",
            ) from exc

        if response.status_code >= 400:
            code, message = _error_details(response)
            raise BankingApiError(response.status_code, code, message)

        try:
            return response.json()
        except ValueError as exc:
            raise BankingApiError(
                502, "BANKING_API_INVALID_RESPONSE", "The banking service returned invalid JSON."
            ) from exc


def _error_details(response: httpx.Response) -> tuple[str, str]:
    try:
        payload = response.json()
    except ValueError:
        payload = {}
    code = str(payload.get("code") or f"BANKING_API_HTTP_{response.status_code}")
    message = str(payload.get("message") or "The banking service rejected the read request.")
    if response.status_code == 404:
        message = str(payload.get("message") or "The requested record was not found.")
    return code, message
