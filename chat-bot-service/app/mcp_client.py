from __future__ import annotations

import json
from contextlib import AsyncExitStack
from dataclasses import dataclass
from typing import Any, Protocol

from mcp import ClientSession
from mcp.client.streamable_http import streamablehttp_client
from mcp.shared._httpx_utils import McpHttpClientFactory


class ToolCallError(RuntimeError):
    pass


@dataclass(frozen=True)
class ToolDescriptor:
    name: str
    description: str
    input_schema: dict[str, Any]


class McpToolClient(Protocol):
    async def list_tools(self) -> list[ToolDescriptor]: ...

    async def call_tool(self, name: str, arguments: dict[str, Any]) -> Any: ...


class HttpMcpToolClient:
    """MCP client over the streamable-HTTP transport, with the caller JWT header."""

    def __init__(
        self,
        url: str,
        authorization: str,
        *,
        timeout_seconds: float = 30.0,
        client_factory: McpHttpClientFactory | None = None,
    ):
        self._url = url
        self._authorization = authorization
        self._timeout = timeout_seconds
        self._client_factory = client_factory
        self._stack: AsyncExitStack | None = None
        self._session: ClientSession | None = None

    async def __aenter__(self) -> HttpMcpToolClient:
        self._stack = AsyncExitStack()
        kwargs: dict[str, Any] = {
            "headers": {"Authorization": self._authorization},
            "timeout": self._timeout,
            "sse_read_timeout": max(self._timeout, 60.0),
        }
        if self._client_factory is not None:
            kwargs["httpx_client_factory"] = self._client_factory
        read_stream, write_stream, _ = await self._stack.enter_async_context(
            streamablehttp_client(self._url, **kwargs)
        )
        self._session = await self._stack.enter_async_context(
            ClientSession(read_stream, write_stream)
        )
        await self._session.initialize()
        return self

    async def __aexit__(self, exc_type, exc, tb) -> None:
        if self._stack is not None:
            await self._stack.aclose()
            self._stack = None
            self._session = None

    async def list_tools(self) -> list[ToolDescriptor]:
        session = self._require_session()
        result = await session.list_tools()
        return [
            ToolDescriptor(
                name=tool.name,
                description=tool.description or "",
                input_schema=tool.inputSchema or {"type": "object", "properties": {}},
            )
            for tool in result.tools
        ]

    async def call_tool(self, name: str, arguments: dict[str, Any]) -> Any:
        session = self._require_session()
        result = await session.call_tool(name, arguments)
        if result.isError:
            raise ToolCallError(_error_text(result))
        if result.structuredContent is not None:
            return result.structuredContent
        text = "\n".join(
            block.text for block in result.content if getattr(block, "type", None) == "text"
        ).strip()
        if not text:
            return {}
        try:
            return json.loads(text)
        except ValueError:
            return {"text": text}

    def _require_session(self) -> ClientSession:
        if self._session is None:
            raise ToolCallError("The MCP session is not open.")
        return self._session


def _error_text(result: Any) -> str:
    parts = [
        block.text
        for block in result.content
        if getattr(block, "type", None) == "text" and getattr(block, "text", None)
    ]
    return "\n".join(parts).strip() or "The MCP tool returned an error."
