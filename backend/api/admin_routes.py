"""Admin dashboard API routes."""

from collections import defaultdict
from typing import Optional

from fastapi import (
    APIRouter,
    Depends,
    File,
    HTTPException,
    Query,
    Request,
    Response,
    UploadFile,
)
from pydantic import BaseModel
from sqlalchemy import desc, func

from admin_auth import (
    authenticate_staff,
    clear_session_cookie,
    create_session_token,
    require_admin,
    require_staff,
    set_session_cookie,
    StaffPrincipal,
)
from admin_ops import (
    get_ops_health,
    get_providers_status,
    get_system_snapshot,
    list_provider_failures,
    article_admin_image_url,
)
from admin_service import (
    get_analytics,
    get_cockpit,
    get_dashboard_stats,
    get_ingest_details,
    get_notification_stats,
    list_admin_actions,
    list_articles,
    list_notifications,
    list_sources,
    update_source,
)
from feed_cache import invalidate_feed_cache
from models import AdminActionRow, ArticleRow, now_ms
from postcard_service import (
    create_postcard,
    delete_postcard,
    list_postcards,
    store_postcard_image,
    update_postcard,
)

router = APIRouter(prefix="/api/v1/admin", tags=["admin"])


class AdminLoginRequest(BaseModel):
    username: str
    password: str


class AdminArticleAction(BaseModel):
    note: str = ""


class AdminNotificationRequest(BaseModel):
    title: str = ""
    body: str = ""
    articleId: Optional[str] = None
    imageUrl: Optional[str] = None
    topic: str = "breaking"
    lane: Optional[str] = None
    variant: Optional[str] = None
    headline: Optional[str] = None
    summary: Optional[str] = None
    whyItMatters: Optional[str] = None
    bypassRateLimit: bool = False


class AdminTestNotificationRequest(BaseModel):
    articleId: Optional[str] = None
    imageUrl: Optional[str] = None
    title: str = "EyeNewz test"
    body: str = "Test push from admin cockpit"


class PushDigestSlotRequest(BaseModel):
    id: Optional[str] = None
    timeIst: str
    heading: str
    lane: str = "breaking"


class PushDigestScheduleRequest(BaseModel):
    enabled: bool = True
    mode: str = "interval"
    intervalMinutes: int = 30
    intervalHeading: str = ""
    intervalLane: str = "rotate"
    pushesPerDay: int = 3
    slots: list[PushDigestSlotRequest] = []


class PushDigestRunNowRequest(BaseModel):
    slotId: Optional[str] = None
    force: bool = False


class PendingArticleDto(BaseModel):
    id: str
    headline: str
    summary: str
    publisherName: str
    category: str
    publishedAtEpochMillis: int
    publishStatus: str
    reasons: list[str] = []
    imageUrl: Optional[str] = None
    originalUrl: Optional[str] = None


class PendingArticlesResponse(BaseModel):
    articles: list[PendingArticleDto]
    total: int


class SourcePatchRequest(BaseModel):
    enabled: Optional[bool] = None
    trustScore: Optional[float] = None


class PostcardCreateRequest(BaseModel):
    title: str
    imageUrl: str = ""
    shareText: str = (
        "Mind Fuel for India — short news that actually teaches you something."
    )
    ctaLabel: str = "Share App"
    enabled: bool = False
    sortOrder: int = 0
    insertEveryN: int = 8
    startsAtEpochMillis: Optional[int] = None
    endsAtEpochMillis: Optional[int] = None


class PostcardPatchRequest(BaseModel):
    title: Optional[str] = None
    imageUrl: Optional[str] = None
    shareText: Optional[str] = None
    ctaLabel: Optional[str] = None
    enabled: Optional[bool] = None
    sortOrder: Optional[int] = None
    insertEveryN: Optional[int] = None
    startsAtEpochMillis: Optional[int] = None
    endsAtEpochMillis: Optional[int] = None
    clearStartsAt: bool = False
    clearEndsAt: bool = False


def _get_session_factory(request: Request):
    return request.app.state.session_factory


@router.post("/login")
def admin_login(body: AdminLoginRequest, response: Response, request: Request):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        principal = authenticate_staff(session, body.username, body.password)
    if not principal:
        raise HTTPException(status_code=401, detail="Invalid username or password")
    token = create_session_token(
        principal.username,
        role=principal.role,
        user_id=principal.id,
        email=principal.email,
    )
    set_session_cookie(response, token)
    return {
        "accepted": True,
        "username": principal.username,
        "role": principal.role,
        "displayName": principal.display_name,
        "policyAcknowledged": principal.policy_acknowledged,
    }


@router.post("/logout")
def admin_logout(response: Response, _: str = Depends(require_admin)):
    clear_session_cookie(response)
    return {"accepted": True}


@router.get("/me")
def admin_me(
    response: Response,
    principal: StaffPrincipal = Depends(require_staff),
):
    # Re-issue cookie with uid after enrichment so legacy sessions get a staff id.
    if principal.id and principal.username != "api-key":
        token = create_session_token(
            principal.username,
            role=principal.role,
            user_id=principal.id,
            email=principal.email,
        )
        set_session_cookie(response, token)
    return {
        "username": principal.username,
        "role": principal.role,
        "id": principal.id,
        "email": principal.email,
        "displayName": principal.display_name,
        "policyAcknowledged": principal.policy_acknowledged,
    }


@router.get("/health")
def admin_health(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return get_ops_health(session)


@router.get("/providers")
def admin_providers(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return get_providers_status(session)


@router.post("/providers/{provider_name}/enable")
def admin_enable_provider(
    provider_name: str,
    request: Request,
    actor: str = Depends(require_admin),
):
    from source_service import set_provider_enabled

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        result = set_provider_enabled(session, provider_name, True)
        if not result.get("found"):
            raise HTTPException(status_code=404, detail="Provider not found")
        session.add(
            AdminActionRow(
                article_id=f"provider:{result['provider']}",
                action="enable_provider",
                actor=actor,
                note=f"updated={result['updated']}",
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
        return {"accepted": True, **result}


@router.post("/providers/{provider_name}/disable")
def admin_disable_provider(
    provider_name: str,
    request: Request,
    actor: str = Depends(require_admin),
):
    from source_service import set_provider_enabled

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        result = set_provider_enabled(session, provider_name, False)
        if not result.get("found"):
            raise HTTPException(status_code=404, detail="Provider not found")
        session.add(
            AdminActionRow(
                article_id=f"provider:{result['provider']}",
                action="disable_provider",
                actor=actor,
                note=f"updated={result['updated']}",
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
        return {"accepted": True, **result}


@router.get("/providers/failures")
def admin_provider_failures(
    request: Request,
    provider: str = Query(default=""),
    limit: int = Query(default=50, ge=1, le=200),
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return list_provider_failures(session, provider=provider, limit=limit)


@router.get("/system")
def admin_system(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return get_system_snapshot(session)


@router.get("/dashboard")
def admin_dashboard(
    request: Request,
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return get_dashboard_stats(session)


@router.get("/cockpit")
def admin_cockpit(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return get_cockpit(session)


@router.get("/articles")
def admin_list_articles(
    request: Request,
    page: int = Query(default=1, ge=1),
    pageSize: int = Query(default=30, ge=1, le=100),
    publishStatus: str = Query(default=""),
    category: str = Query(default=""),
    search: str = Query(default=""),
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return list_articles(
            session,
            page=page,
            page_size=pageSize,
            publish_status=publishStatus,
            category=category,
            search=search,
        )


@router.get("/articles/pending", response_model=PendingArticlesResponse)
def admin_pending_articles(
    request: Request,
    limit: int = Query(default=50, ge=1, le=200),
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "pending_review")
            .order_by(desc(ArticleRow.published_at_epoch_millis))
            .limit(limit)
            .all()
        )
        article_ids = [row.id for row in rows]
        actions = (
            session.query(AdminActionRow)
            .filter(AdminActionRow.article_id.in_(article_ids))
            .filter(AdminActionRow.action == "queued_review")
            .order_by(desc(AdminActionRow.recorded_at_epoch_millis))
            .all()
            if article_ids
            else []
        )
        reasons_by_article: dict[str, list[str]] = defaultdict(list)
        for action in actions:
            if action.note:
                reasons_by_article[action.article_id].extend(action.note.split(","))

        articles = [
            PendingArticleDto(
                id=row.id,
                headline=row.headline,
                summary=row.summary,
                publisherName=row.publisher_name,
                category=row.category,
                publishedAtEpochMillis=row.published_at_epoch_millis,
                publishStatus=row.publish_status,
                reasons=reasons_by_article.get(row.id, []),
                imageUrl=article_admin_image_url(row),
                originalUrl=row.original_url,
            )
            for row in rows
        ]
        total = (
            session.query(func.count(ArticleRow.id))
            .filter(ArticleRow.publish_status == "pending_review")
            .scalar()
            or 0
        )
        return PendingArticlesResponse(articles=articles, total=total)


@router.get("/sources")
def admin_sources(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return {"sources": list_sources(session)}


@router.patch("/sources/{source_id}")
def admin_patch_source(
    source_id: str,
    body: SourcePatchRequest,
    request: Request,
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        try:
            result = update_source(
                session,
                source_id,
                enabled=body.enabled,
                trust_score=body.trustScore,
            )
        except ValueError as exc:
            raise HTTPException(status_code=404, detail=str(exc)) from exc
    invalidate_feed_cache()
    return result


@router.get("/ingest")
def admin_ingest(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return get_ingest_details(session)


@router.post("/ingest/run")
def admin_run_ingest(
    request: Request,
    actor: str = Depends(require_admin),
):
    from celery_app import celery_app

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        session.add(
            AdminActionRow(
                article_id="system",
                action="run_ingest",
                actor=actor,
                note="",
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    task = celery_app.send_task("tasks.run_ingest")
    return {"accepted": True, "taskId": task.id}


@router.post("/jobs/publish-pending")
def admin_publish_pending(
    request: Request,
    actor: str = Depends(require_admin),
):
    from celery_app import celery_app

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        session.add(
            AdminActionRow(
                article_id="system",
                action="publish_pending",
                actor=actor,
                note="",
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    task = celery_app.send_task("tasks.publish_pending_raw")
    return {"accepted": True, "taskId": task.id}


@router.post("/jobs/recompute-rankings")
def admin_recompute_rankings(
    request: Request,
    actor: str = Depends(require_admin),
):
    from celery_app import celery_app

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        session.add(
            AdminActionRow(
                article_id="system",
                action="recompute_rankings",
                actor=actor,
                note="",
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    task = celery_app.send_task("tasks.recompute_rankings")
    return {"accepted": True, "taskId": task.id}


@router.post("/notifications/test")
def admin_test_notification(
    request: Request,
    body: AdminTestNotificationRequest = AdminTestNotificationRequest(),
    actor: str = Depends(require_admin),
):
    from notification_service import (
        queue_notification,
        resolve_push_image_url,
        send_fcm_prefer_devices,
    )

    title = (body.title or "EyeNewz test").strip() or "EyeNewz test"
    push_body = (body.body or "Test push from admin cockpit").strip() or (
        "Test push from admin cockpit"
    )
    SessionLocal = _get_session_factory(request)
    topic_sent = False
    device_sent = 0
    notification_id = None
    image_url = None
    with SessionLocal() as session:
        if body.imageUrl is not None and not str(body.imageUrl).strip():
            image_url = None
        else:
            image_url = resolve_push_image_url(
                session,
                article_id=body.articleId,
                explicit_url=body.imageUrl,
            )
        row = queue_notification(
            session,
            title=title,
            body=push_body,
            article_id=body.articleId,
            image_url=image_url,
            topic="breaking",
            lane="breaking",
            variant="a",
        )
        notification_id = row.id
        fcm_data: dict[str, str] = {
            "notificationId": str(notification_id),
            "lane": "breaking",
            "variant": "a",
        }
        if body.articleId:
            fcm_data["articleId"] = body.articleId
        if image_url:
            fcm_data["imageUrl"] = image_url
        topic_sent, device_sent = send_fcm_prefer_devices(
            session, "breaking", title, push_body, fcm_data
        )
        if topic_sent or device_sent > 0:
            row.sent = True
        session.add(
            AdminActionRow(
                article_id=body.articleId or "system",
                action="test_push",
                actor=actor,
                note=f"deviceSent={device_sent};image={'yes' if image_url else 'no'}",
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    return {
        "accepted": True,
        "sent": bool(topic_sent or device_sent > 0),
        "topicSent": bool(topic_sent),
        "deviceSent": device_sent,
        "notificationId": notification_id,
        "imageUrl": image_url,
    }


@router.get("/analytics")
def admin_analytics(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return get_analytics(session)


@router.get("/analytics/retention")
def admin_retention_report(
    request: Request,
    days: int = Query(default=14, ge=2, le=90),
    _: str = Depends(require_admin),
):
    """D1/D7 retention — admin-only (was previously behind the shared mobile API key)."""
    from retention_analytics import compute_retention

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return compute_retention(session, days=days)


@router.get("/notifications")
def admin_notifications(
    request: Request,
    limit: int = Query(default=50, ge=1, le=200),
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return {
            "notifications": list_notifications(session, limit=limit),
            "stats": get_notification_stats(session),
        }


@router.get("/notifications/schedule")
def admin_get_notification_schedule(
    request: Request,
    _: str = Depends(require_admin),
):
    from push_digest_service import schedule_status

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return schedule_status(session)


@router.put("/notifications/schedule")
def admin_put_notification_schedule(
    body: PushDigestScheduleRequest,
    request: Request,
    actor: str = Depends(require_admin),
):
    from push_digest_service import save_push_digest_settings, schedule_status

    mode = (body.mode or "interval").strip().lower()
    if mode not in {"interval", "slots"}:
        raise HTTPException(status_code=400, detail="mode must be interval or slots")
    if body.pushesPerDay < 1 or body.pushesPerDay > 6:
        raise HTTPException(status_code=400, detail="pushesPerDay must be 1–6")
    if body.intervalMinutes < 15 or body.intervalMinutes > 120:
        raise HTTPException(status_code=400, detail="intervalMinutes must be 15–120")
    payload = {
        "enabled": body.enabled,
        "mode": mode,
        "intervalMinutes": body.intervalMinutes,
        "intervalHeading": body.intervalHeading,
        "intervalLane": body.intervalLane,
        "pushesPerDay": body.pushesPerDay,
        "slots": [slot.model_dump() for slot in body.slots],
    }
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        save_push_digest_settings(session, payload)
        session.add(
            AdminActionRow(
                article_id="system",
                action="push_digest_schedule",
                actor=actor,
                note=f"enabled={body.enabled};mode={mode};interval={body.intervalMinutes};pushesPerDay={body.pushesPerDay}",
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
        return schedule_status(session)


@router.post("/notifications/schedule/run-now")
def admin_run_digest_now(
    body: PushDigestRunNowRequest,
    request: Request,
    actor: str = Depends(require_admin),
):
    from push_digest_service import (
        get_push_digest_settings,
        send_digest_for_slot,
        send_interval_digest,
    )

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        settings = get_push_digest_settings(session)
        mode = settings.get("mode") or "interval"
        if mode == "interval" and not body.slotId:
            result = send_interval_digest(session, settings, force=bool(body.force))
            action_note = (
                f"mode=interval;sent={result.get('sent')};reason={result.get('reason')}"
            )
        else:
            slot_id = body.slotId
            if not slot_id:
                raise HTTPException(status_code=400, detail="slotId required in slots mode")
            slot = next(
                (s for s in (settings.get("slots") or []) if s.get("id") == slot_id),
                None,
            )
            if slot is None:
                raise HTTPException(status_code=404, detail="Unknown slotId")
            result = send_digest_for_slot(session, slot, force=bool(body.force))
            action_note = (
                f"slot={slot_id};sent={result.get('sent')};reason={result.get('reason')}"
            )
        session.add(
            AdminActionRow(
                article_id=result.get("articleId") or "system",
                action="push_digest_run_now",
                actor=actor,
                note=action_note,
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
        return result


def _admin_update_article(
    request: Request,
    article_id: str,
    *,
    action: str,
    publish_status: Optional[str] = None,
    editor_boost: Optional[float] = None,
    actor: str,
    note: str = "",
) -> dict:
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        row = session.get(ArticleRow, article_id)
        if row is None:
            raise HTTPException(status_code=404, detail="Article not found")
        if publish_status is not None:
            row.publish_status = publish_status
        if editor_boost is not None:
            row.editor_boost = editor_boost
        session.add(
            AdminActionRow(
                article_id=article_id,
                action=action,
                actor=actor,
                note=note,
                recorded_at_epoch_millis=now_ms(),
            )
        )
        session.commit()
    invalidate_feed_cache()
    return {"accepted": True, "articleId": article_id, "action": action}


@router.post("/articles/{article_id}/approve")
def admin_approve_article(
    article_id: str,
    body: AdminArticleAction,
    request: Request,
    actor: str = Depends(require_admin),
):
    return _admin_update_article(
        request,
        article_id,
        action="approve",
        publish_status="published",
        actor=actor,
        note=body.note,
    )


@router.post("/articles/{article_id}/reject")
def admin_reject_article(
    article_id: str,
    body: AdminArticleAction,
    request: Request,
    actor: str = Depends(require_admin),
):
    return _admin_update_article(
        request,
        article_id,
        action="reject",
        publish_status="rejected",
        actor=actor,
        note=body.note,
    )


@router.post("/articles/{article_id}/boost")
def admin_boost_article(
    article_id: str,
    body: AdminArticleAction,
    request: Request,
    actor: str = Depends(require_admin),
):
    return _admin_update_article(
        request,
        article_id,
        action="boost",
        editor_boost=5.0,
        actor=actor,
        note=body.note,
    )


@router.post("/notifications/send")
def admin_send_notification(
    body: AdminNotificationRequest,
    request: Request,
    _: str = Depends(require_admin),
):
    from notification_service import (
        check_send_allowed,
        queue_notification,
        resolve_push_image_url,
        send_fcm_prefer_devices,
    )
    from notification_templates import render_lane_push

    SessionLocal = _get_session_factory(request)
    sent = False
    topic_sent = False
    device_sent = 0
    notification_id = None
    title = ""
    push_body = ""
    topic = "breaking"
    lane = ""
    variant = ""
    image_url = None
    with SessionLocal() as session:
        if not body.bypassRateLimit:
            allowed, reason = check_send_allowed(session)
            if not allowed:
                raise HTTPException(
                    status_code=429,
                    detail=f"Push blocked ({reason}). Use bypassRateLimit for emergencies.",
                )

        title = (body.title or "").strip()
        push_body = (body.body or "").strip()
        topic = (body.topic or "breaking").strip() or "breaking"
        lane = (body.lane or "").strip().lower()
        variant = (body.variant or "").strip().lower()

        if lane:
            rendered = render_lane_push(
                lane,
                headline=body.headline or title or "News brief",
                summary=body.summary or push_body,
                why_it_matters=body.whyItMatters or "",
                variant=variant or None,
            )
            title = rendered["title"]
            push_body = rendered["body"]
            topic = rendered["topic"]
            lane = rendered["lane"]
            variant = rendered["variant"]
        elif not title or not push_body:
            raise HTTPException(
                status_code=400,
                detail="title and body are required when lane is not set",
            )

        if body.imageUrl is not None and not str(body.imageUrl).strip():
            image_url = None
        else:
            image_url = resolve_push_image_url(
                session,
                article_id=body.articleId,
                explicit_url=body.imageUrl,
            )
        row = queue_notification(
            session,
            title=title,
            body=push_body,
            article_id=body.articleId,
            image_url=image_url,
            topic=topic,
            lane=lane,
            variant=variant,
        )
        notification_id = row.id
        fcm_data: dict[str, str] = {
            "notificationId": str(notification_id),
            "lane": lane or "",
            "variant": variant or "",
        }
        if body.articleId:
            fcm_data["articleId"] = body.articleId
        if image_url:
            fcm_data["imageUrl"] = image_url
        # Prefer registered device tokens; fall back to topic only when none
        # delivered — dual topic+token send caused duplicate tray notifications.
        topic_sent, device_sent = send_fcm_prefer_devices(
            session,
            topic,
            title,
            push_body,
            fcm_data,
        )
        sent = bool(topic_sent or device_sent > 0)
        if sent:
            row.sent = True
            session.commit()
    return {
        "accepted": True,
        "sent": bool(sent),
        "topicSent": bool(topic_sent),
        "deviceSent": device_sent,
        "title": title,
        "body": push_body,
        "topic": topic,
        "lane": lane,
        "variant": variant,
        "notificationId": notification_id,
        "imageUrl": image_url,
    }


@router.post("/notifications/daily-spark")
def admin_send_daily_spark(
    request: Request,
    _: str = Depends(require_admin),
    title: str = "Today’s brief ready",
    body: str = "Finish today's 10 stories — keep your streak alive.",
):
    """Send the daily ritual reminder to the daily_spark FCM topic (title capped ~40 chars)."""
    from notification_service import send_fcm_to_topic

    safe_title = (title or "Today’s brief ready").strip()[:40]
    safe_body = (body or "Finish today's 10 stories — keep your streak alive.").strip()[:120]
    sent = send_fcm_to_topic(
        "daily_spark",
        safe_title,
        safe_body,
        {},
    )
    return {
        "accepted": True,
        "sent": bool(sent),
        "topic": "daily_spark",
        "title": safe_title,
        "body": safe_body,
    }


@router.get("/postcards")
def admin_list_postcards(request: Request, _: str = Depends(require_admin)):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return {"postcards": list_postcards(session)}


@router.post("/postcards")
def admin_create_postcard(
    body: PostcardCreateRequest,
    request: Request,
    _: str = Depends(require_admin),
):
    if not body.imageUrl.strip():
        raise HTTPException(status_code=400, detail="imageUrl is required")
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        row = create_postcard(
            session,
            title=body.title,
            image_url=body.imageUrl,
            share_text=body.shareText,
            cta_label=body.ctaLabel,
            enabled=body.enabled,
            sort_order=body.sortOrder,
            insert_every_n=body.insertEveryN,
            starts_at_epoch_millis=body.startsAtEpochMillis,
            ends_at_epoch_millis=body.endsAtEpochMillis,
        )
        from postcard_service import postcard_to_dict

        return postcard_to_dict(row, include_stats=True)


@router.post("/postcards/upload")
async def admin_upload_postcard_image(
    file: UploadFile = File(...),
    _: str = Depends(require_admin),
):
    data = await file.read()
    try:
        url = store_postcard_image(
            data,
            content_type=file.content_type or "application/octet-stream",
            filename_hint=file.filename or "",
        )
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {"imageUrl": url}


@router.patch("/postcards/{postcard_id}")
def admin_patch_postcard(
    postcard_id: str,
    body: PostcardPatchRequest,
    request: Request,
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        try:
            row = update_postcard(
                session,
                postcard_id,
                title=body.title,
                image_url=body.imageUrl,
                share_text=body.shareText,
                cta_label=body.ctaLabel,
                enabled=body.enabled,
                sort_order=body.sortOrder,
                insert_every_n=body.insertEveryN,
                starts_at_epoch_millis=body.startsAtEpochMillis,
                ends_at_epoch_millis=body.endsAtEpochMillis,
                clear_starts_at=body.clearStartsAt,
                clear_ends_at=body.clearEndsAt,
            )
        except ValueError as exc:
            raise HTTPException(status_code=404, detail=str(exc)) from exc
        from postcard_service import postcard_to_dict

        return postcard_to_dict(row, include_stats=True)


@router.delete("/postcards/{postcard_id}")
def admin_delete_postcard(
    postcard_id: str,
    request: Request,
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        try:
            delete_postcard(session, postcard_id)
        except ValueError as exc:
            raise HTTPException(status_code=404, detail=str(exc)) from exc
    return {"accepted": True, "id": postcard_id}


class PostcardVariantsRequest(BaseModel):
    title: str = "Share EyeNewz"
    shareText: str = ""
    count: int = 3


@router.post("/postcards/variants")
def admin_postcard_variants(
    body: PostcardVariantsRequest,
    _: str = Depends(require_admin),
):
    from postcard_service import generate_share_text_variants, WEEKLY_CADENCE

    return {
        "variants": generate_share_text_variants(
            title=body.title,
            base_share_text=body.shareText,
            count=body.count,
        ),
        "cadence": WEEKLY_CADENCE,
    }


@router.get("/postcards/cadence")
def admin_postcard_cadence(request: Request, _: str = Depends(require_admin)):
    from postcard_service import weekly_cadence_status

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return weekly_cadence_status(session)


@router.get("/ads/status")
def admin_ads_status(request: Request, _: str = Depends(require_admin)):
    from ads_gate import ads_enabled

    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return ads_enabled(session)


@router.get("/audit")
def admin_audit_log(
    request: Request,
    limit: int = Query(default=100, ge=1, le=500),
    _: str = Depends(require_admin),
):
    SessionLocal = _get_session_factory(request)
    with SessionLocal() as session:
        return {"actions": list_admin_actions(session, limit=limit)}
