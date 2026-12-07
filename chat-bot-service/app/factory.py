import logging
import re
import uuid
from contextlib import asynccontextmanager
from datetime import UTC, datetime
from typing import Annotated, Any, Literal

from fastapi import Depends, FastAPI, Header, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field
from starlette.exceptions import HTTPException as StarletteHTTPException

from .banking_api import BankingApiClient
from .chat import ChatResponse, ChatService, ToolSessionFactory
from .config import Settings
from .eureka import EurekaRegistrar
from .llm import LlmClient, LlmUnavailable
from .mcp_client import HttpMcpToolClient
from .mcp_server import create_mcp_server
from .security import AuthenticatedCustomer, AuthError, verify_bearer

logger = logging.getLogger(__name__)
CORRELATION_HEADER = "X-Correlation-Id"
SAFE_CORRELATION = re.compile(r"[A-Za-z0-9._-]{1,64}")


class ChatMessage(BaseModel):
    role: Literal["user", "assistant"]
    content: str = Field(min_length=1, max_length=2000)


class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=2000)
    history: list[ChatMessage] = Field(default_factory=list, max_length=8)


def create_app(
    settings: Settings | None = None,
    *,
    api_client: BankingApiClient | None = None,
    mcp_server: Any | None = None,
    tool_session_factory: ToolSessionFactory | None = None,
    llm_client: LlmClient | None = None,
    eureka_registrar: EurekaRegistrar | None = None,
) -> FastAPI:
    resolved_settings = settings or Settings.from_env()
    owns_api_client = api_client is None
    resolved_api_client = api_client or BankingApiClient(
        resolved_settings.banking_api_base_url,
        timeout_seconds=resolved_settings.http_timeout_seconds,
    )
    resolved_mcp = mcp_server or create_mcp_server(resolved_settings, resolved_api_client)
    resolved_tool_factory = tool_session_factory or (
        lambda authorization: HttpMcpToolClient(resolved_settings.mcp_self_url, authorization)
    )
    if llm_client is None and resolved_settings.llm_enabled:
        llm_client = LlmClient(
            resolved_settings.llm_base_url,
            resolved_settings.llm_api_key or "",
            resolved_settings.llm_model or "",
        )
    resolved_llm = llm_client
    chat_service = ChatService(resolved_settings, resolved_tool_factory, resolved_llm)
    registrar = eureka_registrar or EurekaRegistrar(resolved_settings)

    mcp_app = resolved_mcp.streamable_http_app()

    @asynccontextmanager
    async def lifespan(app: FastAPI):
        del app
        async with resolved_mcp.session_manager.run():
            await registrar.start()
            try:
                yield
            finally:
                await registrar.stop()
                if owns_api_client:
                    await resolved_api_client.aclose()
                if resolved_llm is not None:
                    await resolved_llm.aclose()

    app = FastAPI(
        title="Banking Transfers POC Chatbot",
        version="0.1.0",
        description="Read-only MCP-backed assistant. No write capabilities are exposed.",
        lifespan=lifespan,
    )
    app.state.settings = resolved_settings
    app.state.chat_service = chat_service
    app.state.mcp = resolved_mcp
    app.state.api_client = resolved_api_client

    def correlation_id(request: Request) -> str:
        state_value = getattr(request.state, "correlation_id", None)
        return str(state_value or "")

    @app.middleware("http")
    async def correlation_middleware(request: Request, call_next):
        incoming = request.headers.get(CORRELATION_HEADER)
        cid = incoming if incoming and SAFE_CORRELATION.fullmatch(incoming) else str(uuid.uuid4())
        request.state.correlation_id = cid
        response = await call_next(request)
        response.headers[CORRELATION_HEADER] = cid
        return response

    def require_customer(
        authorization: Annotated[str | None, Header(alias="Authorization")] = None,
    ) -> AuthenticatedCustomer:
        return verify_bearer(authorization, resolved_settings)

    @app.get("/health")
    async def health() -> dict[str, Any]:
        return {
            "status": "UP",
            "service": "chat-bot-service",
            "mode": resolved_settings.llm_provider,
            "readOnly": True,
        }

    @app.get("/actuator/health")
    async def actuator_health() -> dict[str, Any]:
        return {"status": "UP"}

    @app.post("/api/chat", response_model=ChatResponse)
    async def chat(
        body: ChatRequest,
        request: Request,
        customer: Annotated[AuthenticatedCustomer, Depends(require_customer)],
    ) -> ChatResponse:
        return await chat_service.chat(
            customer,
            request.headers.get("Authorization") or "",
            body.message.strip(),
            [message.model_dump() for message in body.history],
        )

    @app.exception_handler(AuthError)
    async def auth_error_handler(request: Request, exc: AuthError) -> JSONResponse:
        status = 403 if exc.code == "FORBIDDEN" else 401
        return _error_response(request, status, exc.code, exc.message)

    @app.exception_handler(LlmUnavailable)
    async def llm_error_handler(request: Request, exc: LlmUnavailable) -> JSONResponse:
        return _error_response(
            request,
            502,
            "LLM_UNAVAILABLE",
            f"The configured LLM provider is unavailable: {exc}",
        )

    @app.exception_handler(RequestValidationError)
    async def validation_error_handler(
        request: Request, exc: RequestValidationError
    ) -> JSONResponse:
        fields: dict[str, str] = {}
        for error in exc.errors():
            location = [str(part) for part in error.get("loc", []) if part != "body"]
            field = ".".join(location) or "request"
            fields.setdefault(field, str(error.get("msg", "Invalid value.")))
        return _error_response(
            request,
            400,
            "VALIDATION_ERROR",
            "Request validation failed.",
            details={"fields": fields},
        )

    @app.exception_handler(StarletteHTTPException)
    async def http_error_handler(request: Request, exc: StarletteHTTPException) -> JSONResponse:
        code = {
            401: "UNAUTHORIZED",
            403: "FORBIDDEN",
            404: "NOT_FOUND",
            405: "METHOD_NOT_ALLOWED",
        }.get(exc.status_code, "REQUEST_ERROR")
        return _error_response(request, exc.status_code, code, str(exc.detail))

    @app.exception_handler(Exception)
    async def unexpected_error_handler(request: Request, exc: Exception) -> JSONResponse:
        cid = correlation_id(request)
        logger.exception("Unhandled chatbot error [correlationId=%s]", cid)
        return _error_response(
            request,
            500,
            "INTERNAL_ERROR",
            f"An unexpected error occurred. Reference: {cid}",
        )

    app.mount("/", mcp_app)
    return app


def _error_response(
    request: Request,
    status: int,
    code: str,
    message: str,
    details: dict[str, Any] | None = None,
) -> JSONResponse:
    cid = getattr(request.state, "correlation_id", None)
    return JSONResponse(
        status_code=status,
        content={
            "timestamp": datetime.now(UTC).isoformat(),
            "status": status,
            "error": _reason(status),
            "code": code,
            "message": message,
            "path": request.url.path,
            "correlationId": cid,
            "details": details or {},
        },
        headers={CORRELATION_HEADER: str(cid or "")},
    )


def _reason(status: int) -> str:
    return {
        400: "Bad Request",
        401: "Unauthorized",
        403: "Forbidden",
        404: "Not Found",
        405: "Method Not Allowed",
        422: "Unprocessable Entity",
        500: "Internal Server Error",
        502: "Bad Gateway",
    }.get(status, "Error")
