"""JWT session auth for the web admin dashboard."""

import os
import secrets
import time
from typing import Optional

import bcrypt
import jwt
from fastapi import HTTPException, Request, Response

ADMIN_USERNAME = os.getenv("ADMIN_USERNAME", "admin").strip()
ADMIN_PASSWORD_HASH = os.getenv("ADMIN_PASSWORD_HASH", "").strip()
ADMIN_JWT_SECRET = os.getenv("ADMIN_JWT_SECRET", os.getenv("ADMIN_API_KEY", "")).strip()
ADMIN_SESSION_HOURS = max(1, int(os.getenv("ADMIN_SESSION_HOURS", "12")))
ADMIN_API_KEY = os.getenv("ADMIN_API_KEY", "").strip()
COOKIE_NAME = "admin_session"
JWT_ALGORITHM = "HS256"
_WEAK_JWT_SECRETS = {
    "",
    "change-me",
    "change-me-to-a-long-random-string",
    "secret",
    "admin",
}


def _jwt_secret_is_secure() -> bool:
    return ADMIN_JWT_SECRET not in _WEAK_JWT_SECRETS and len(ADMIN_JWT_SECRET) >= 24


def verify_password(password: str) -> bool:
    if not ADMIN_PASSWORD_HASH:
        return False
    try:
        return bcrypt.checkpw(
            password.encode("utf-8"),
            ADMIN_PASSWORD_HASH.encode("utf-8"),
        )
    except ValueError:
        return False


def authenticate(username: str, password: str) -> bool:
    if username.strip() != ADMIN_USERNAME:
        return False
    return verify_password(password)


def create_session_token(username: str) -> str:
    if not _jwt_secret_is_secure():
        raise HTTPException(
            status_code=503,
            detail=(
                "ADMIN_JWT_SECRET is missing or too weak. "
                "Set a random secret of at least 24 characters."
            ),
        )
    expires = int(time.time()) + ADMIN_SESSION_HOURS * 3600
    return jwt.encode(
        {"sub": username, "exp": expires, "role": "admin"},
        ADMIN_JWT_SECRET,
        algorithm=JWT_ALGORITHM,
    )


def decode_session_token(token: str) -> Optional[dict]:
    if not _jwt_secret_is_secure():
        return None
    try:
        return jwt.decode(token, ADMIN_JWT_SECRET, algorithms=[JWT_ALGORITHM])
    except jwt.PyJWTError:
        return None


def set_session_cookie(response: Response, token: str) -> None:
    response.set_cookie(
        key=COOKIE_NAME,
        value=token,
        httponly=True,
        secure=os.getenv("ADMIN_COOKIE_SECURE", "true").lower() in {"1", "true", "yes"},
        samesite="lax",
        max_age=ADMIN_SESSION_HOURS * 3600,
        path="/",
    )


def clear_session_cookie(response: Response) -> None:
    response.delete_cookie(key=COOKIE_NAME, path="/")


def require_admin(request: Request) -> str:
    """Accept JWT cookie or legacy X-API-Key header."""
    token = request.cookies.get(COOKIE_NAME, "")
    if token:
        payload = decode_session_token(token)
        if payload and payload.get("role") == "admin":
            return str(payload.get("sub") or "admin")

    if ADMIN_API_KEY:
        provided = request.headers.get("X-API-Key", "").strip()
        if secrets.compare_digest(provided, ADMIN_API_KEY):
            return "api-key"

    raise HTTPException(status_code=401, detail="Admin authentication required")
