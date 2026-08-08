"""JWT session auth + RBAC for the web admin / newsroom dashboard."""

from __future__ import annotations

import os
import secrets
import time
from dataclasses import dataclass
from typing import Callable, Optional

import bcrypt
import jwt
from fastapi import Depends, HTTPException, Request, Response
from sqlalchemy.orm import Session

ADMIN_USERNAME = os.getenv("ADMIN_USERNAME", "admin").strip()
ADMIN_PASSWORD_HASH = os.getenv("ADMIN_PASSWORD_HASH", "").strip()
ADMIN_JWT_SECRET = os.getenv("ADMIN_JWT_SECRET", os.getenv("ADMIN_API_KEY", "")).strip()
ADMIN_SESSION_HOURS = max(1, int(os.getenv("ADMIN_SESSION_HOURS", "12")))
ADMIN_API_KEY = os.getenv("ADMIN_API_KEY", "").strip()
COOKIE_NAME = "admin_session"
JWT_ALGORITHM = "HS256"

ROLE_OWNER = "owner"
ROLE_ADMIN = "admin"
ROLE_EDITOR = "editor"
ROLE_REVIEWER = "reviewer"
ROLE_ANALYST = "analyst"
ROLE_DEVELOPER = "developer"

ALL_ROLES = {
    ROLE_OWNER,
    ROLE_ADMIN,
    ROLE_EDITOR,
    ROLE_REVIEWER,
    ROLE_ANALYST,
    ROLE_DEVELOPER,
}

# Broad access for legacy ops pages (any authenticated staff).
ANY_STAFF = tuple(sorted(ALL_ROLES))
OPS_WRITE = (ROLE_OWNER, ROLE_ADMIN)
OPS_READ = (ROLE_OWNER, ROLE_ADMIN, ROLE_DEVELOPER, ROLE_REVIEWER)
EDITORIAL_WRITE = (ROLE_OWNER, ROLE_ADMIN, ROLE_EDITOR, ROLE_REVIEWER)
EDITORIAL_REVIEW = (ROLE_OWNER, ROLE_ADMIN, ROLE_REVIEWER)
ANALYTICS_READ = (ROLE_OWNER, ROLE_ADMIN, ROLE_ANALYST, ROLE_REVIEWER)
USER_MGMT = (ROLE_OWNER,)

_WEAK_JWT_SECRETS = {
    "",
    "change-me",
    "change-me-to-a-long-random-string",
    "secret",
    "admin",
}


@dataclass
class StaffPrincipal:
    id: Optional[str]
    username: str
    email: str
    role: str
    display_name: str
    policy_acknowledged: bool = False

    def __str__(self) -> str:
        return self.username


def _jwt_secret_is_secure() -> bool:
    return ADMIN_JWT_SECRET not in _WEAK_JWT_SECRETS and len(ADMIN_JWT_SECRET) >= 24


def hash_password(password: str) -> str:
    return bcrypt.hashpw(password.encode("utf-8"), bcrypt.gensalt()).decode("utf-8")


def verify_password_hash(password: str, password_hash: str) -> bool:
    if not password_hash:
        return False
    try:
        return bcrypt.checkpw(password.encode("utf-8"), password_hash.encode("utf-8"))
    except ValueError:
        return False


def verify_password(password: str) -> bool:
    """Legacy env-hash check (owner bootstrap)."""
    return verify_password_hash(password, ADMIN_PASSWORD_HASH)


def authenticate(username: str, password: str) -> bool:
    """Legacy single-admin auth — kept for scripts/tests."""
    if username.strip() != ADMIN_USERNAME:
        return False
    return verify_password(password)


def create_session_token(
    username: str,
    *,
    role: str = ROLE_ADMIN,
    user_id: Optional[str] = None,
    email: str = "",
) -> str:
    if not _jwt_secret_is_secure():
        raise HTTPException(
            status_code=503,
            detail=(
                "ADMIN_JWT_SECRET is missing or too weak. "
                "Set a random secret of at least 24 characters."
            ),
        )
    expires = int(time.time()) + ADMIN_SESSION_HOURS * 3600
    payload = {
        "sub": username,
        "exp": expires,
        "role": role if role in ALL_ROLES else ROLE_ADMIN,
        "uid": user_id or "",
        "email": email or "",
    }
    return jwt.encode(payload, ADMIN_JWT_SECRET, algorithm=JWT_ALGORITHM)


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


def _principal_from_payload(payload: dict) -> Optional[StaffPrincipal]:
    role = str(payload.get("role") or "")
    if role not in ALL_ROLES:
        # Legacy tokens with role=admin remain valid as admin.
        if role == "admin":
            role = ROLE_ADMIN
        else:
            return None
    username = str(payload.get("sub") or "").strip()
    if not username:
        return None
    uid = str(payload.get("uid") or "").strip() or None
    return StaffPrincipal(
        id=uid,
        username=username,
        email=str(payload.get("email") or ""),
        role=role,
        display_name=username,
        policy_acknowledged=False,
    )


def _apply_staff_row(principal: StaffPrincipal, row) -> None:
    principal.id = row.id
    principal.email = row.email
    principal.display_name = row.display_name
    principal.role = row.role
    principal.policy_acknowledged = bool(row.policy_acknowledged_at_epoch_millis)


def _ensure_owner_staff_row(session) -> Optional[object]:
    """Create owner staff row from env credentials when missing (cookie enrichment)."""
    import uuid

    from models import StaffUserRow, now_ms

    if not ADMIN_USERNAME or not ADMIN_PASSWORD_HASH:
        return None
    existing = (
        session.query(StaffUserRow)
        .filter(StaffUserRow.username == ADMIN_USERNAME)
        .first()
    )
    if existing:
        return existing
    owner = StaffUserRow(
        id=str(uuid.uuid4()),
        email=f"{ADMIN_USERNAME}@eyenewz.local",
        username=ADMIN_USERNAME,
        display_name="Owner",
        password_hash=ADMIN_PASSWORD_HASH,
        role=ROLE_OWNER,
        status="active",
        invited_by=None,
        created_at_epoch_millis=now_ms(),
        updated_at_epoch_millis=now_ms(),
        last_login_at_epoch_millis=None,
    )
    session.add(owner)
    session.commit()
    return owner


def _enrich_principal_from_db(principal: StaffPrincipal, session_factory) -> StaffPrincipal:
    """Attach staff_users id/role/policy — by uid first, then by username (legacy cookies)."""
    from models import StaffUserRow

    with session_factory() as session:
        row = None
        if principal.id:
            row = (
                session.query(StaffUserRow)
                .filter(StaffUserRow.id == principal.id)
                .first()
            )
        if row is None and principal.username:
            row = (
                session.query(StaffUserRow)
                .filter(StaffUserRow.username == principal.username)
                .first()
            )
        if row is None and principal.username == ADMIN_USERNAME:
            row = _ensure_owner_staff_row(session)

        if row is None:
            return principal
        if row.status != "active":
            raise HTTPException(status_code=401, detail="Account deactivated")
        _apply_staff_row(principal, row)
    return principal


def resolve_principal(request: Request) -> StaffPrincipal:
    token = request.cookies.get(COOKIE_NAME, "")
    if token:
        payload = decode_session_token(token)
        if payload:
            principal = _principal_from_payload(payload)
            if principal:
                session_factory = getattr(request.app.state, "session_factory", None)
                if session_factory:
                    try:
                        _enrich_principal_from_db(principal, session_factory)
                    except HTTPException:
                        raise
                    except Exception:
                        pass
                return principal

    if ADMIN_API_KEY:
        provided = request.headers.get("X-API-Key", "").strip()
        if secrets.compare_digest(provided, ADMIN_API_KEY):
            return StaffPrincipal(
                id=None,
                username="api-key",
                email="",
                role=ROLE_OWNER,
                display_name="API Key",
                policy_acknowledged=True,
            )

    raise HTTPException(status_code=401, detail="Admin authentication required")


def require_admin(request: Request) -> str:
    """Backward-compatible dependency: any authenticated staff, returns username."""
    return resolve_principal(request).username


def require_staff(request: Request) -> StaffPrincipal:
    return resolve_principal(request)


def require_role(*roles: str) -> Callable[[Request], StaffPrincipal]:
    allowed = set(roles) or set(ALL_ROLES)

    def _dep(request: Request) -> StaffPrincipal:
        principal = resolve_principal(request)
        if principal.role not in allowed:
            raise HTTPException(
                status_code=403,
                detail=f"Role '{principal.role}' cannot access this resource",
            )
        return principal

    return _dep


def authenticate_staff(
    session: Session, username_or_email: str, password: str
) -> Optional[StaffPrincipal]:
    """Authenticate against staff_users, with env owner bootstrap fallback."""
    from models import StaffUserRow, now_ms
    import uuid

    identity = username_or_email.strip()
    if not identity:
        return None

    row = (
        session.query(StaffUserRow)
        .filter(
            (StaffUserRow.username == identity) | (StaffUserRow.email == identity.lower())
        )
        .first()
    )
    if row:
        if row.status != "active":
            return None
        if not verify_password_hash(password, row.password_hash):
            return None
        row.last_login_at_epoch_millis = now_ms()
        row.updated_at_epoch_millis = now_ms()
        session.commit()
        return StaffPrincipal(
            id=row.id,
            username=row.username,
            email=row.email,
            role=row.role,
            display_name=row.display_name,
            policy_acknowledged=bool(row.policy_acknowledged_at_epoch_millis),
        )

    # Bootstrap: env admin credentials become owner and are upserted once.
    if identity == ADMIN_USERNAME and verify_password(password):
        existing = (
            session.query(StaffUserRow)
            .filter(StaffUserRow.username == ADMIN_USERNAME)
            .first()
        )
        if existing:
            if existing.status != "active":
                return None
            if not verify_password_hash(password, existing.password_hash):
                # Keep env hash in sync for bootstrap owner.
                existing.password_hash = ADMIN_PASSWORD_HASH or existing.password_hash
            existing.last_login_at_epoch_millis = now_ms()
            existing.updated_at_epoch_millis = now_ms()
            session.commit()
            return StaffPrincipal(
                id=existing.id,
                username=existing.username,
                email=existing.email,
                role=existing.role,
                display_name=existing.display_name,
                policy_acknowledged=bool(existing.policy_acknowledged_at_epoch_millis),
            )

        if not ADMIN_PASSWORD_HASH:
            return None
        owner = StaffUserRow(
            id=str(uuid.uuid4()),
            email=f"{ADMIN_USERNAME}@eyenewz.local",
            username=ADMIN_USERNAME,
            display_name="Owner",
            password_hash=ADMIN_PASSWORD_HASH,
            role=ROLE_OWNER,
            status="active",
            invited_by=None,
            created_at_epoch_millis=now_ms(),
            updated_at_epoch_millis=now_ms(),
            last_login_at_epoch_millis=now_ms(),
        )
        session.add(owner)
        session.commit()
        return StaffPrincipal(
            id=owner.id,
            username=owner.username,
            email=owner.email,
            role=ROLE_OWNER,
            display_name=owner.display_name,
            policy_acknowledged=False,
        )

    return None
