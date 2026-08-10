"""Staff user management: invites, roles, policy acknowledgment."""

from __future__ import annotations

import hashlib
import re
import secrets
import uuid
from typing import Optional

from sqlalchemy.orm import Session

from admin_auth import ALL_ROLES, ROLE_OWNER, hash_password, verify_password_hash
from models import StaffInviteRow, StaffUserRow, now_ms

INVITE_TTL_MS = 7 * 24 * 3600 * 1000
EMAIL_RE = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")


def _token_hash(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


def validate_role(role: str) -> str:
    role = (role or "").strip().lower()
    if role not in ALL_ROLES:
        raise ValueError(f"Invalid role: {role}")
    return role


def validate_email(email: str) -> str:
    email = (email or "").strip().lower()
    if not EMAIL_RE.match(email):
        raise ValueError("Invalid email address")
    return email


def staff_to_dict(row: StaffUserRow) -> dict:
    return {
        "id": row.id,
        "email": row.email,
        "username": row.username,
        "displayName": row.display_name,
        "role": row.role,
        "status": row.status,
        "invitedBy": row.invited_by,
        "policyAcknowledged": bool(row.policy_acknowledged_at_epoch_millis),
        "lastLoginAtEpochMillis": row.last_login_at_epoch_millis,
        "createdAtEpochMillis": row.created_at_epoch_millis,
    }


def invite_to_dict(row: StaffInviteRow) -> dict:
    return {
        "id": row.id,
        "email": row.email,
        "role": row.role,
        "status": row.status,
        "invitedBy": row.invited_by,
        "expiresAtEpochMillis": row.expires_at_epoch_millis,
        "createdAtEpochMillis": row.created_at_epoch_millis,
        "acceptedAtEpochMillis": row.accepted_at_epoch_millis,
    }


def list_staff(session: Session) -> list[dict]:
    rows = session.query(StaffUserRow).order_by(StaffUserRow.created_at_epoch_millis).all()
    return [staff_to_dict(r) for r in rows]


def list_invites(session: Session) -> list[dict]:
    rows = (
        session.query(StaffInviteRow)
        .filter(StaffInviteRow.status == "pending")
        .order_by(StaffInviteRow.created_at_epoch_millis.desc())
        .all()
    )
    return [invite_to_dict(r) for r in rows]


def create_invite(
    session: Session,
    *,
    email: str,
    role: str,
    invited_by: str,
) -> tuple[dict, str]:
    email = validate_email(email)
    role = validate_role(role)
    if role == ROLE_OWNER:
        raise ValueError("Cannot invite another owner; promote manually if needed")

    existing = (
        session.query(StaffUserRow).filter(StaffUserRow.email == email).first()
    )
    if existing:
        raise ValueError("A staff user with this email already exists")

    # Invalidate prior pending invites for same email.
    for old in (
        session.query(StaffInviteRow)
        .filter(StaffInviteRow.email == email, StaffInviteRow.status == "pending")
        .all()
    ):
        old.status = "revoked"

    raw_token = secrets.token_urlsafe(32)
    invite = StaffInviteRow(
        id=str(uuid.uuid4()),
        email=email,
        role=role,
        token_hash=_token_hash(raw_token),
        invited_by=invited_by,
        status="pending",
        expires_at_epoch_millis=now_ms() + INVITE_TTL_MS,
        created_at_epoch_millis=now_ms(),
    )
    session.add(invite)
    session.commit()
    return invite_to_dict(invite), raw_token


def accept_invite(
    session: Session,
    *,
    token: str,
    username: str,
    display_name: str,
    password: str,
) -> dict:
    token = (token or "").strip()
    if not token:
        raise ValueError("Invite token required")
    username = (username or "").strip().lower()
    display_name = (display_name or "").strip() or username
    if len(username) < 3 or not re.match(r"^[a-z0-9._-]+$", username):
        raise ValueError("Username must be 3+ chars: letters, digits, . _ -")
    if len(password) < 10:
        raise ValueError("Password must be at least 10 characters")

    invite = (
        session.query(StaffInviteRow)
        .filter(StaffInviteRow.token_hash == _token_hash(token))
        .first()
    )
    if not invite or invite.status != "pending":
        raise ValueError("Invite not found or already used")
    if invite.expires_at_epoch_millis < now_ms():
        invite.status = "expired"
        session.commit()
        raise ValueError("Invite expired")

    if session.query(StaffUserRow).filter(StaffUserRow.username == username).first():
        raise ValueError("Username already taken")
    if session.query(StaffUserRow).filter(StaffUserRow.email == invite.email).first():
        raise ValueError("Email already registered")

    user = StaffUserRow(
        id=str(uuid.uuid4()),
        email=invite.email,
        username=username,
        display_name=display_name,
        password_hash=hash_password(password),
        role=invite.role,
        status="active",
        invited_by=invite.invited_by,
        created_at_epoch_millis=now_ms(),
        updated_at_epoch_millis=now_ms(),
    )
    invite.status = "accepted"
    invite.accepted_at_epoch_millis = now_ms()
    session.add(user)
    session.commit()
    return staff_to_dict(user)


def update_staff(
    session: Session,
    user_id: str,
    *,
    role: Optional[str] = None,
    status: Optional[str] = None,
    display_name: Optional[str] = None,
    actor_id: Optional[str] = None,
) -> dict:
    row = session.query(StaffUserRow).filter(StaffUserRow.id == user_id).first()
    if not row:
        raise ValueError("Staff user not found")
    if actor_id and row.id == actor_id and status == "inactive":
        raise ValueError("Cannot deactivate yourself")
    if role is not None:
        role = validate_role(role)
        if row.role == ROLE_OWNER and role != ROLE_OWNER:
            owners = (
                session.query(StaffUserRow)
                .filter(StaffUserRow.role == ROLE_OWNER, StaffUserRow.status == "active")
                .count()
            )
            if owners <= 1:
                raise ValueError("Cannot demote the last owner")
        row.role = role
    if status is not None:
        status = status.strip().lower()
        if status not in {"active", "inactive"}:
            raise ValueError("Status must be active or inactive")
        if row.role == ROLE_OWNER and status == "inactive":
            owners = (
                session.query(StaffUserRow)
                .filter(StaffUserRow.role == ROLE_OWNER, StaffUserRow.status == "active")
                .count()
            )
            if owners <= 1:
                raise ValueError("Cannot deactivate the last owner")
        row.status = status
    if display_name is not None:
        row.display_name = display_name.strip() or row.display_name
    row.updated_at_epoch_millis = now_ms()
    session.commit()
    return staff_to_dict(row)


def acknowledge_policy(session: Session, user_id: str) -> dict:
    row = session.query(StaffUserRow).filter(StaffUserRow.id == user_id).first()
    if not row:
        raise ValueError("Staff user not found")
    row.policy_acknowledged_at_epoch_millis = now_ms()
    row.updated_at_epoch_millis = now_ms()
    session.commit()
    return staff_to_dict(row)


def change_password(
    session: Session, user_id: str, *, current_password: str, new_password: str
) -> None:
    row = session.query(StaffUserRow).filter(StaffUserRow.id == user_id).first()
    if not row:
        raise ValueError("Staff user not found")
    if not verify_password_hash(current_password, row.password_hash):
        raise ValueError("Current password is incorrect")
    if len(new_password) < 10:
        raise ValueError("Password must be at least 10 characters")
    row.password_hash = hash_password(new_password)
    row.updated_at_epoch_millis = now_ms()
    session.commit()
