from __future__ import annotations

from dataclasses import dataclass

import jwt
from jwt import InvalidTokenError

from .config import Settings

ROLE_CUSTOMER = "CUSTOMER"


class AuthError(RuntimeError):
    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code
        self.message = message


@dataclass(frozen=True)
class AuthenticatedCustomer:
    customer_id: str
    display_name: str
    roles: tuple[str, ...]


def extract_bearer(authorization: str | None) -> str:
    if not authorization:
        raise AuthError("UNAUTHORIZED", "A bearer token is required.")
    scheme, _, token = authorization.partition(" ")
    if scheme.lower() != "bearer" or not token.strip():
        raise AuthError("UNAUTHORIZED", "A valid Bearer token is required.")
    return token.strip()


def verify_bearer(authorization: str | None, settings: Settings) -> AuthenticatedCustomer:
    token = extract_bearer(authorization)
    try:
        claims = jwt.decode(
            token,
            settings.jwt_secret,
            algorithms=["HS256"],
            issuer=settings.jwt_issuer,
            options={"require": ["exp", "sub", "iss"], "verify_aud": False},
        )
    except InvalidTokenError as exc:
        raise AuthError("UNAUTHORIZED", "The bearer token is invalid or expired.") from exc

    roles_claim = claims.get("roles") or []
    roles = tuple(str(role) for role in roles_claim) if isinstance(roles_claim, list) else ()
    if ROLE_CUSTOMER not in roles:
        raise AuthError("FORBIDDEN", "This capability is available to customers only.")
    customer_id = str(claims["sub"])
    display_name = str(claims.get("name") or customer_id)
    return AuthenticatedCustomer(customer_id=customer_id, display_name=display_name, roles=roles)
