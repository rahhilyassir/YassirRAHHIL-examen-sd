from __future__ import annotations

import datetime

import pytest
from app.config import Settings, SettingsError
from app.security import AuthError, extract_bearer, verify_bearer

from tests.conftest import make_settings, make_token


def test_verifies_valid_customer_token(settings: Settings) -> None:
    token = make_token(settings)

    customer = verify_bearer(f"Bearer {token}", settings)

    assert customer.customer_id == "CUST-001"
    assert customer.display_name == "Demo Customer"
    assert "CUSTOMER" in customer.roles


def test_accepts_lowercase_bearer_scheme(settings: Settings) -> None:
    token = make_token(settings)

    customer = verify_bearer(f"bearer {token}", settings)

    assert customer.customer_id == "CUST-001"


def test_rejects_missing_header(settings: Settings) -> None:
    with pytest.raises(AuthError, match="bearer token"):
        verify_bearer(None, settings)


def test_rejects_malformed_header(settings: Settings) -> None:
    with pytest.raises(AuthError):
        verify_bearer("Basic abc", settings)


def test_rejects_token_signed_with_another_secret(settings: Settings) -> None:
    other = make_settings(jwt_secret="another-test-secret-with-at-least-32-bytes-abcdef")
    token = make_token(other)

    with pytest.raises(AuthError, match="invalid or expired"):
        verify_bearer(f"Bearer {token}", settings)


def test_rejects_expired_token(settings: Settings) -> None:
    token = make_token(settings, expires_delta=datetime.timedelta(seconds=-5))

    with pytest.raises(AuthError):
        verify_bearer(f"Bearer {token}", settings)


def test_rejects_operator_only_token(settings: Settings) -> None:
    token = make_token(settings, roles=("OPERATOR",))

    with pytest.raises(AuthError) as failure:
        verify_bearer(f"Bearer {token}", settings)

    assert failure.value.code == "FORBIDDEN"


def test_extract_bearer_strips_whitespace(settings: Settings) -> None:
    assert extract_bearer("Bearer   abc  ") == "abc"


def test_settings_reject_short_secret(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("JWT_SECRET", "too-short")
    monkeypatch.setenv("BANKING_API_BASE_URL", "http://localhost:8080")
    with pytest.raises(SettingsError, match="32"):
        Settings.from_env()


def test_settings_require_llm_credentials_when_enabled(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("JWT_SECRET", "x" * 40)
    monkeypatch.setenv("CHATBOT_LLM_PROVIDER", "openai")
    monkeypatch.delenv("CHATBOT_LLM_API_KEY", raising=False)
    monkeypatch.delenv("CHATBOT_LLM_MODEL", raising=False)

    with pytest.raises(SettingsError, match="CHATBOT_LLM_API_KEY"):
        Settings.from_env()


def test_default_settings_are_deterministic(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("JWT_SECRET", "x" * 40)
    monkeypatch.delenv("CHATBOT_LLM_PROVIDER", raising=False)

    settings = Settings.from_env()

    assert settings.llm_provider == "deterministic"
    assert settings.llm_enabled is False
