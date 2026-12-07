from __future__ import annotations

import datetime
from typing import Any

import jwt
import pytest
from app.config import Settings

TEST_SECRET = "test-only-jwt-secret-with-at-least-32-bytes-1234567890"
TEST_ISSUER = "banking-transfers-poc"


def make_settings(**overrides: Any) -> Settings:
    values: dict[str, Any] = {
        "jwt_secret": TEST_SECRET,
        "jwt_issuer": TEST_ISSUER,
        "banking_api_base_url": "http://gateway-service-test:8080",
        "mcp_self_url": "http://localhost:8000/mcp",
        "llm_provider": "deterministic",
        "eureka_enabled": False,
        "eureka_server_url": "http://localhost:8761/eureka/",
    }
    values.update(overrides)
    return Settings(**values)


def make_token(
    settings: Settings,
    *,
    subject: str = "CUST-001",
    roles: tuple[str, ...] = ("CUSTOMER",),
    expires_delta: datetime.timedelta = datetime.timedelta(hours=1),
    name: str = "Demo Customer",
) -> str:
    now = datetime.datetime.now(datetime.UTC)
    claims = {
        "sub": subject,
        "iss": settings.jwt_issuer,
        "iat": now,
        "exp": now + expires_delta,
        "name": name,
        "roles": list(roles),
    }
    return jwt.encode(claims, settings.jwt_secret, algorithm="HS256")


@pytest.fixture
def settings() -> Settings:
    return make_settings()


@pytest.fixture
def token(settings: Settings) -> str:
    return make_token(settings)
