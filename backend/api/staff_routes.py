"""Staff user management + invite accept routes."""

from __future__ import annotations

from typing import Optional

from fastapi import APIRouter, Depends, HTTPException, Request
from pydantic import BaseModel, Field

from admin_auth import (
    StaffPrincipal,
    USER_MGMT,
    require_role,
    require_staff,
)
from staff_service import (
    accept_invite,
    acknowledge_policy,
    change_password,
    create_invite,
    list_invites,
    list_staff,
    update_staff,
)

router = APIRouter(prefix="/api/v1/admin", tags=["staff"])


class InviteRequest(BaseModel):
    email: str
    role: str = "editor"


class AcceptInviteRequest(BaseModel):
    token: str
    username: str
    displayName: str = ""
    password: str


class StaffPatchRequest(BaseModel):
    role: Optional[str] = None
    status: Optional[str] = None
    displayName: Optional[str] = None


class PasswordChangeRequest(BaseModel):
    currentPassword: str
    newPassword: str = Field(min_length=10)


def _session_factory(request: Request):
    return request.app.state.session_factory


@router.get("/staff")
def admin_list_staff(
    request: Request,
    _: StaffPrincipal = Depends(require_role(*USER_MGMT)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        return {"users": list_staff(session), "invites": list_invites(session)}


@router.post("/staff/invite")
def admin_invite_staff(
    body: InviteRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*USER_MGMT)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            invite, raw_token = create_invite(
                session,
                email=body.email,
                role=body.role,
                invited_by=principal.id or principal.username,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {
        "invite": invite,
        "inviteToken": raw_token,
        "notice": (
            "Share the invite token securely with the teammate. "
            "They accept via POST /api/v1/admin/staff/accept-invite."
        ),
    }


@router.post("/staff/accept-invite")
def admin_accept_invite(body: AcceptInviteRequest, request: Request):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            user = accept_invite(
                session,
                token=body.token,
                username=body.username,
                display_name=body.displayName,
                password=body.password,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {"accepted": True, "user": user}


@router.patch("/staff/{user_id}")
def admin_patch_staff(
    user_id: str,
    body: StaffPatchRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*USER_MGMT)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            user = update_staff(
                session,
                user_id,
                role=body.role,
                status=body.status,
                display_name=body.displayName,
                actor_id=principal.id,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return user


@router.post("/staff/policy/acknowledge")
def admin_ack_policy(
    request: Request,
    principal: StaffPrincipal = Depends(require_staff),
):
    if principal.username == "api-key":
        raise HTTPException(
            status_code=400, detail="API key cannot acknowledge policy"
        )
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        staff_id = principal.id
        if not staff_id:
            from models import StaffUserRow

            row = (
                session.query(StaffUserRow)
                .filter(StaffUserRow.username == principal.username)
                .first()
            )
            if not row or row.status != "active":
                raise HTTPException(
                    status_code=400,
                    detail="Staff account not found. Sign out and sign in again.",
                )
            staff_id = row.id
        try:
            user = acknowledge_policy(session, staff_id)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return user


@router.post("/staff/password")
def admin_change_password(
    body: PasswordChangeRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_staff),
):
    if not principal.id:
        raise HTTPException(status_code=400, detail="API key has no password")
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            change_password(
                session,
                principal.id,
                current_password=body.currentPassword,
                new_password=body.newPassword,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {"accepted": True}


@router.get("/editorial/policy")
def editorial_policy(_: StaffPrincipal = Depends(require_staff)):
    return {
        "title": "EyeNewz Editorial Policy",
        "version": "2026-08-03",
        "rules": [
            "Write original ~80-word summaries in your own words. Do not copy source text verbatim beyond short attributed quotes.",
            "Always include a working link to the original publisher source.",
            "Fact-check names, numbers, and dates before submitting.",
            "Upload rights-cleared images, or explicitly mark publisher OG image use under attribution.",
            "Never publish AI drafts without human rewrite and review.",
            "Honor takedown requests promptly via Unpublish.",
            "Contact legal@eyenewz.com for publisher/copyright concerns.",
        ],
    }
