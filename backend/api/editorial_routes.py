"""Editorial CMS routes under /api/v1/admin/editorial."""

from __future__ import annotations

from typing import Optional

from fastapi import APIRouter, Depends, File, HTTPException, Query, Request, UploadFile
from pydantic import BaseModel, Field

from admin_auth import (
    EDITORIAL_REVIEW,
    EDITORIAL_WRITE,
    ROLE_EDITOR,
    ROLE_OWNER,
    ROLE_ADMIN,
    ROLE_REVIEWER,
    StaffPrincipal,
    require_role,
)
from editorial_service import (
    approve_draft,
    create_draft,
    editorial_performance,
    extract_from_url,
    get_draft,
    list_drafts,
    reject_draft,
    store_editorial_image,
    submit_draft,
    unpublish_draft,
    update_draft,
)
from feed_cache import invalidate_feed_cache

router = APIRouter(prefix="/api/v1/admin/editorial", tags=["editorial"])


class DraftCreateRequest(BaseModel):
    headline: str = ""
    summary: str = ""
    category: str = "general"
    tags: list[str] = Field(default_factory=list)
    sourceUrl: str = ""
    sourceName: str = ""
    imageUrl: Optional[str] = None
    imageRights: str = "uploaded"
    language: str = "en"
    region: str = "in"


class DraftPatchRequest(BaseModel):
    headline: Optional[str] = None
    summary: Optional[str] = None
    category: Optional[str] = None
    tags: Optional[list[str]] = None
    sourceUrl: Optional[str] = None
    sourceName: Optional[str] = None
    imageUrl: Optional[str] = None
    imageRights: Optional[str] = None
    language: Optional[str] = None
    region: Optional[str] = None


class ExtractRequest(BaseModel):
    url: str


class ReviewNoteRequest(BaseModel):
    note: str = ""
    scheduleAtEpochMillis: Optional[int] = None


class UnpublishRequest(BaseModel):
    reason: str = ""


def _session_factory(request: Request):
    return request.app.state.session_factory


def _actor_id(principal: StaffPrincipal) -> str:
    return principal.id or principal.username


def _is_reviewer(principal: StaffPrincipal) -> bool:
    return principal.role in {ROLE_OWNER, ROLE_ADMIN, ROLE_REVIEWER}


@router.post("/extract")
def editorial_extract(
    body: ExtractRequest,
    _: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    try:
        return extract_from_url(body.url)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    except Exception as exc:
        raise HTTPException(
            status_code=502, detail=f"Failed to fetch source URL: {exc}"
        ) from exc


@router.post("/media")
async def editorial_upload_media(
    file: UploadFile = File(...),
    _: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    data = await file.read()
    try:
        url = store_editorial_image(
            data,
            content_type=file.content_type or "application/octet-stream",
            filename_hint=file.filename or "",
        )
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {"imageUrl": url}


@router.get("/drafts")
def editorial_list_drafts(
    request: Request,
    status: Optional[str] = None,
    mine: bool = False,
    limit: int = Query(50, ge=1, le=200),
    offset: int = Query(0, ge=0),
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    SessionLocal = _session_factory(request)
    authored_by = None
    if principal.role == ROLE_EDITOR or mine:
        authored_by = _actor_id(principal)
    with SessionLocal() as session:
        items, total = list_drafts(
            session, status=status, authored_by=authored_by, limit=limit, offset=offset
        )
    return {"drafts": items, "total": total}


@router.post("/drafts")
def editorial_create_draft(
    body: DraftCreateRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        draft = create_draft(
            session,
            authored_by=_actor_id(principal),
            headline=body.headline,
            summary=body.summary,
            category=body.category,
            tags=body.tags,
            source_url=body.sourceUrl,
            source_name=body.sourceName,
            image_url=body.imageUrl,
            image_rights=body.imageRights,
            language=body.language,
            region=body.region,
        )
    return draft


@router.get("/drafts/{draft_id}")
def editorial_get_draft(
    draft_id: str,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            draft = get_draft(session, draft_id)
        except ValueError as exc:
            raise HTTPException(status_code=404, detail=str(exc)) from exc
    if principal.role == ROLE_EDITOR and draft["authoredBy"] != _actor_id(principal):
        raise HTTPException(status_code=403, detail="Not your draft")
    return draft


@router.patch("/drafts/{draft_id}")
def editorial_patch_draft(
    draft_id: str,
    body: DraftPatchRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            draft = update_draft(
                session,
                draft_id,
                actor_id=_actor_id(principal),
                is_reviewer=_is_reviewer(principal),
                **body.model_dump(exclude_unset=True),
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return draft


@router.post("/drafts/{draft_id}/submit")
def editorial_submit(
    draft_id: str,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            draft = submit_draft(session, draft_id, actor_id=_actor_id(principal))
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return draft


@router.post("/drafts/{draft_id}/approve")
def editorial_approve(
    draft_id: str,
    body: ReviewNoteRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_REVIEW)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            draft = approve_draft(
                session,
                draft_id,
                reviewer_id=_actor_id(principal),
                schedule_at_epoch_millis=body.scheduleAtEpochMillis,
                note=body.note,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    if draft.get("status") == "published":
        invalidate_feed_cache()
    return draft


@router.post("/drafts/{draft_id}/reject")
def editorial_reject(
    draft_id: str,
    body: ReviewNoteRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_REVIEW)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            draft = reject_draft(
                session,
                draft_id,
                reviewer_id=_actor_id(principal),
                note=body.note,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return draft


@router.post("/drafts/{draft_id}/unpublish")
def editorial_unpublish(
    draft_id: str,
    body: UnpublishRequest,
    request: Request,
    principal: StaffPrincipal = Depends(require_role(*EDITORIAL_REVIEW)),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        try:
            draft = unpublish_draft(
                session,
                draft_id,
                actor_id=_actor_id(principal),
                reason=body.reason,
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    invalidate_feed_cache()
    return draft


@router.get("/performance")
def editorial_perf(
    request: Request,
    days: int = Query(7, ge=1, le=90),
    _: StaffPrincipal = Depends(
        require_role(ROLE_OWNER, ROLE_ADMIN, ROLE_REVIEWER, ROLE_EDITOR, "analyst")
    ),
):
    SessionLocal = _session_factory(request)
    with SessionLocal() as session:
        return editorial_performance(session, days=days)
