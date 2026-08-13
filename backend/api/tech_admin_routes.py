"""Admin CRUD for ModelWatch cards."""

from __future__ import annotations

from typing import Optional

from fastapi import APIRouter, Depends, HTTPException, Request
from pydantic import BaseModel, Field

from admin_auth import EDITORIAL_WRITE, StaffPrincipal, require_role
from tech_service import (
    delete_model,
    list_models,
    model_to_dict,
    seed_ai_models,
    upsert_model,
)

router = APIRouter(prefix="/api/v1/admin/tech", tags=["tech-admin"])


class ModelUpsertRequest(BaseModel):
    slug: Optional[str] = None
    name: Optional[str] = None
    vendor: Optional[str] = None
    releasedAt: Optional[str] = None
    status: Optional[str] = None
    pricing: Optional[str] = None
    contextWindow: Optional[str] = None
    modalities: Optional[list[str]] = None
    bestFor: Optional[str] = None
    simpleTake: Optional[str] = None
    proTake: Optional[str] = None
    websiteUrl: Optional[str] = None
    relatedCategories: Optional[list[str]] = None
    published: Optional[bool] = None
    sortOrder: Optional[int] = Field(default=None, ge=0, le=10000)


def _session_factory(request: Request):
    return request.app.state.session_factory


@router.get("/models")
def admin_list_models(
    request: Request,
    _: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    with _session_factory(request)() as session:
        seed_ai_models(session)
        return {"models": [model_to_dict(row) for row in list_models(session, published_only=False)]}


@router.post("/models/seed")
def admin_seed_models(
    request: Request,
    _: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    with _session_factory(request)() as session:
        created = seed_ai_models(session)
        return {"created": created, "models": [model_to_dict(row) for row in list_models(session, published_only=False)]}


@router.post("/models")
def admin_create_model(
    body: ModelUpsertRequest,
    request: Request,
    _: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    if not (body.name or "").strip():
        raise HTTPException(status_code=400, detail="Name is required")
    with _session_factory(request)() as session:
        try:
            row = upsert_model(session, body.model_dump(exclude_unset=True))
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        return model_to_dict(row)


@router.patch("/models/{model_id}")
def admin_patch_model(
    model_id: str,
    body: ModelUpsertRequest,
    request: Request,
    _: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    with _session_factory(request)() as session:
        try:
            row = upsert_model(
                session, body.model_dump(exclude_unset=True), model_id=model_id
            )
        except KeyError as exc:
            raise HTTPException(status_code=404, detail="Model not found") from exc
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        return model_to_dict(row)


@router.delete("/models/{model_id}")
def admin_delete_model(
    model_id: str,
    request: Request,
    _: StaffPrincipal = Depends(require_role(*EDITORIAL_WRITE)),
):
    with _session_factory(request)() as session:
        try:
            delete_model(session, model_id)
        except KeyError as exc:
            raise HTTPException(status_code=404, detail="Model not found") from exc
    return {"deleted": True}
