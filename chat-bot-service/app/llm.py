from __future__ import annotations

import logging
from typing import Any

import httpx

logger = logging.getLogger(__name__)


class LlmUnavailable(RuntimeError):
    pass


class LlmClient:
    """
    Minimal OpenAI-compatible chat-completions client. Credentials come only from the
    environment; prompts, tool outputs and tokens are never logged.
    """

    def __init__(
        self,
        base_url: str,
        api_key: str,
        model: str,
        *,
        timeout_seconds: float = 30.0,
        client: httpx.AsyncClient | None = None,
    ):
        self._base_url = base_url.rstrip("/")
        self._api_key = api_key
        self._model = model
        self._owns_client = client is None
        self._client = client or httpx.AsyncClient(timeout=timeout_seconds)

    async def aclose(self) -> None:
        if self._owns_client:
            await self._client.aclose()

    async def complete(
        self,
        messages: list[dict[str, Any]],
        tools: list[dict[str, Any]],
    ) -> dict[str, Any]:
        payload: dict[str, Any] = {
            "model": self._model,
            "messages": messages,
            "temperature": 0.1,
            "max_tokens": 700,
        }
        if tools:
            payload["tools"] = tools
            payload["tool_choice"] = "auto"
        try:
            response = await self._client.post(
                self._base_url + "/chat/completions",
                headers={
                    "Authorization": f"Bearer {self._api_key}",
                    "Content-Type": "application/json",
                },
                json=payload,
            )
        except httpx.RequestError as exc:
            logger.warning("LLM provider request failed: %s", type(exc).__name__)
            raise LlmUnavailable("The configured LLM provider is unreachable.") from exc

        if response.status_code >= 400:
            logger.warning("LLM provider returned HTTP %s", response.status_code)
            raise LlmUnavailable("The configured LLM provider rejected the request.")

        try:
            body = response.json()
            message = body["choices"][0]["message"]
        except (ValueError, KeyError, IndexError, TypeError) as exc:
            logger.warning("LLM provider returned an invalid response")
            raise LlmUnavailable(
                "The configured LLM provider returned an invalid response."
            ) from exc
        if not isinstance(message, dict):
            raise LlmUnavailable("The configured LLM provider returned an invalid message.")
        return message
