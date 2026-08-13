"""Public EyeNewz Tech API + crawlable HTML pages."""

from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, Query, Request
from fastapi.responses import HTMLResponse, Response
from pydantic import BaseModel

from models import now_ms
from tech_html import render_model_html, render_not_found, render_story_html
from tech_service import (
    TECH_ORIGIN,
    add_waitlist,
    article_to_card,
    get_article,
    get_model_by_slug,
    home_payload,
    list_models,
    model_to_dict,
    related_news_for_model,
    section_payload,
    seed_ai_models,
)

router = APIRouter(tags=["tech"])


class WaitlistRequest(BaseModel):
    email: str
    platform: str = "ios"


def _session_factory(request: Request):
    return request.app.state.session_factory


def require_api_key_dep(request: Request):
    from main import require_api_key

    return require_api_key(request)


@router.get("/v1/tech/home")
def tech_home(request: Request, _: None = Depends(require_api_key_dep)):
    with _session_factory(request)() as session:
        seed_ai_models(session)
        return home_payload(session)


@router.get("/v1/tech/feed")
def tech_feed(
    request: Request,
    section: str = Query(default="news"),
    limit: int = Query(default=24, ge=1, le=50),
    _: None = Depends(require_api_key_dep),
):
    with _session_factory(request)() as session:
        return section_payload(session, section, limit=limit)


@router.get("/v1/tech/models")
def tech_models(request: Request, _: None = Depends(require_api_key_dep)):
    with _session_factory(request)() as session:
        seed_ai_models(session)
        return {
            "models": [model_to_dict(row) for row in list_models(session)],
            "generatedAtEpochMillis": now_ms(),
        }


@router.get("/v1/tech/models/{slug}")
def tech_model_detail(
    slug: str, request: Request, _: None = Depends(require_api_key_dep)
):
    with _session_factory(request)() as session:
        row = get_model_by_slug(session, slug)
        if row is None:
            raise HTTPException(status_code=404, detail="Model not found")
        related = related_news_for_model(session, row)
        return {
            "model": model_to_dict(row),
            "related": [article_to_card(item) for item in related],
        }


@router.get("/v1/tech/story/{article_id}")
def tech_story_json(
    article_id: str, request: Request, _: None = Depends(require_api_key_dep)
):
    with _session_factory(request)() as session:
        row = get_article(session, article_id)
        if row is None:
            raise HTTPException(status_code=404, detail="Article not found")
        return article_to_card(row)


@router.post("/v1/tech/waitlist")
def tech_waitlist(
    body: WaitlistRequest,
    request: Request,
    _: None = Depends(require_api_key_dep),
):
    with _session_factory(request)() as session:
        try:
            _row, created = add_waitlist(
                session,
                body.email,
                platform=body.platform,
                user_agent=request.headers.get("user-agent", ""),
            )
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {
        "accepted": True,
        "created": created,
        "message": "You're on the iOS waitlist."
        if created
        else "You're already on the list.",
    }


@router.get("/v1/tech/pages/story/{article_id}", response_class=HTMLResponse)
def tech_story_page(article_id: str, request: Request):
    with _session_factory(request)() as session:
        row = get_article(session, article_id)
        if row is None:
            return HTMLResponse(render_not_found("Story"), status_code=404)
        return HTMLResponse(render_story_html(row))


@router.get("/v1/tech/pages/models/{slug}", response_class=HTMLResponse)
def tech_model_page(slug: str, request: Request):
    with _session_factory(request)() as session:
        seed_ai_models(session)
        row = get_model_by_slug(session, slug)
        if row is None:
            return HTMLResponse(render_not_found("Model"), status_code=404)
        related = related_news_for_model(session, row)
        return HTMLResponse(render_model_html(row, related))


@router.get("/v1/tech/sitemap.xml")
def tech_sitemap(request: Request):
    with _session_factory(request)() as session:
        seed_ai_models(session)
        models = list_models(session)
        news = section_payload(session, "news", limit=40)["articles"]
        blogs = section_payload(session, "blogs", limit=20)["articles"]
        videos = section_payload(session, "videos", limit=20)["articles"]
    urls = [
        f"{TECH_ORIGIN}/",
        f"{TECH_ORIGIN}/news",
        f"{TECH_ORIGIN}/blogs",
        f"{TECH_ORIGIN}/models",
        f"{TECH_ORIGIN}/videos",
        f"{TECH_ORIGIN}/space",
        f"{TECH_ORIGIN}/gadgets",
        f"{TECH_ORIGIN}/compare",
        f"{TECH_ORIGIN}/get",
    ]
    for model in models:
        urls.append(f"{TECH_ORIGIN}/models/{model.slug}")
    for article in news + blogs + videos:
        urls.append(article["storyUrl"])
    # De-dupe while preserving order
    seen = set()
    unique = []
    for url in urls:
        if url in seen:
            continue
        seen.add(url)
        unique.append(url)
    body = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">',
    ]
    for url in unique:
        body.append(f"  <url><loc>{url}</loc></url>")
    body.append("</urlset>")
    return Response("\n".join(body) + "\n", media_type="application/xml")
