from __future__ import annotations

import os
from dataclasses import dataclass

DETERMINISTIC = "deterministic"
SUPPORTED_PROVIDERS = {DETERMINISTIC, "openai", "openai-compatible"}


class SettingsError(RuntimeError):
    pass


@dataclass(frozen=True)
class Settings:
    jwt_secret: str
    jwt_issuer: str
    banking_api_base_url: str
    mcp_self_url: str
    llm_provider: str = DETERMINISTIC
    llm_base_url: str = "https://api.openai.com/v1"
    llm_api_key: str | None = None
    llm_model: str | None = None
    eureka_enabled: bool = False
    eureka_server_url: str = "http://localhost:8761/eureka/"
    service_host: str = "chat-bot-service"
    service_port: int = 8000
    http_timeout_seconds: float = 10.0
    mcp_allowed_hosts: tuple[str, ...] = (
        "localhost:*",
        "127.0.0.1:*",
        "[::1]:*",
        "chat-bot-service:*",
        "gateway-service:*",
    )
    mcp_allowed_origins: tuple[str, ...] = (
        "http://localhost:*",
        "http://127.0.0.1:*",
    )

    @property
    def llm_enabled(self) -> bool:
        return self.llm_provider != DETERMINISTIC

    @classmethod
    def from_env(cls) -> Settings:
        settings = cls(
            jwt_secret=os.getenv("JWT_SECRET", ""),
            jwt_issuer=os.getenv("JWT_ISSUER", "banking-transfers-poc"),
            banking_api_base_url=os.getenv(
                "BANKING_API_BASE_URL", "http://gateway-service:8080"
            ).rstrip("/"),
            mcp_self_url=os.getenv("MCP_SELF_URL", "http://127.0.0.1:8000/mcp"),
            llm_provider=os.getenv("CHATBOT_LLM_PROVIDER", DETERMINISTIC).strip().lower(),
            llm_base_url=(os.getenv("CHATBOT_LLM_BASE_URL") or "https://api.openai.com/v1").rstrip(
                "/"
            ),
            llm_api_key=os.getenv("CHATBOT_LLM_API_KEY") or None,
            llm_model=os.getenv("CHATBOT_LLM_MODEL") or None,
            eureka_enabled=os.getenv("EUREKA_ENABLED", "false").lower() == "true",
            eureka_server_url=os.getenv(
                "EUREKA_SERVER_URL", "http://localhost:8761/eureka/"
            ).rstrip("/")
            + "/",
            service_host=os.getenv("SERVICE_HOST", "chat-bot-service"),
            service_port=int(os.getenv("SERVICE_PORT", "8000")),
            http_timeout_seconds=float(os.getenv("CHATBOT_HTTP_TIMEOUT_SECONDS", "10")),
            mcp_allowed_hosts=_csv_tuple(
                os.getenv("MCP_ALLOWED_HOSTS"),
                (
                    "localhost:*",
                    "127.0.0.1:*",
                    "[::1]:*",
                    "chat-bot-service:*",
                    "gateway-service:*",
                ),
            ),
            mcp_allowed_origins=_csv_tuple(
                os.getenv("MCP_ALLOWED_ORIGINS"),
                ("http://localhost:*", "http://127.0.0.1:*"),
            ),
        )
        settings.validate()
        return settings

    def validate(self) -> None:
        if len(self.jwt_secret.encode("utf-8")) < 32:
            raise SettingsError(
                "JWT_SECRET must be set to at least 32 UTF-8 bytes for the chatbot."
            )
        if not self.banking_api_base_url.startswith(("http://", "https://")):
            raise SettingsError("BANKING_API_BASE_URL must be an http(s) URL.")
        if not self.mcp_self_url.startswith(("http://", "https://")):
            raise SettingsError("MCP_SELF_URL must be an http(s) URL.")
        if self.llm_provider not in SUPPORTED_PROVIDERS:
            raise SettingsError(
                f"CHATBOT_LLM_PROVIDER must be one of {sorted(SUPPORTED_PROVIDERS)}."
            )
        if self.llm_enabled and (not self.llm_api_key or not self.llm_model):
            raise SettingsError(
                "CHATBOT_LLM_PROVIDER is enabled but CHATBOT_LLM_API_KEY or "
                "CHATBOT_LLM_MODEL is missing. Use deterministic mode or provide credentials."
            )
        if self.llm_enabled and not self.llm_base_url.startswith(("http://", "https://")):
            raise SettingsError(
                "CHATBOT_LLM_BASE_URL must be an http(s) URL when the LLM is enabled."
            )
        if self.service_port <= 0 or self.service_port > 65535:
            raise SettingsError("SERVICE_PORT must be a valid TCP port.")


def _csv_tuple(value: str | None, default: tuple[str, ...]) -> tuple[str, ...]:
    if not value:
        return default
    values = tuple(item.strip() for item in value.split(",") if item.strip())
    return values or default
