"""Send breaking-news push when a cluster trends with a fresh published story."""

import logging
import os

from sqlalchemy.orm import Session

from models import ArticleClusterRow, ArticleRow, now_ms
from notification_service import (
    article_already_notified,
    check_send_allowed,
    queue_notification,
    resolve_push_image_url,
    send_fcm_prefer_devices,
)
from notification_templates import render_lane_push

logger = logging.getLogger("trusted_news.breaking_news")

BREAKING_CLUSTER_SOURCES = int(os.getenv("BREAKING_NEWS_MIN_SOURCES", "3"))
BREAKING_MAX_AGE_MS = int(
    os.getenv("BREAKING_NEWS_MAX_AGE_MS", str(2 * 60 * 60 * 1000))
)


def maybe_notify_breaking_story(session: Session, article: ArticleRow) -> None:
    if article.publish_status != "published" or not article.cluster_id:
        return
    age_ms = now_ms() - article.published_at_epoch_millis
    if age_ms > BREAKING_MAX_AGE_MS:
        return

    cluster = session.get(ArticleClusterRow, article.cluster_id)
    if cluster is None or (cluster.source_count or 0) < BREAKING_CLUSTER_SOURCES:
        return
    if (cluster.trending_score or 0.0) < 2.0:
        return

    if article_already_notified(session, article.id):
        logger.info("Skipping breaking push for %s (already_notified)", article.id)
        return

    allowed, reason = check_send_allowed(session)
    if not allowed:
        logger.info(
            "Skipping breaking push for %s (%s)",
            article.id,
            reason,
        )
        return

    rendered = render_lane_push(
        "breaking",
        headline=article.headline,
        summary=article.summary or article.headline,
        why_it_matters=getattr(article, "why_it_matters", None) or "",
    )
    title = rendered["title"]
    body = rendered["body"]
    image_url = resolve_push_image_url(session, article=article)
    row = queue_notification(
        session,
        title=title,
        body=body,
        article_id=article.id,
        image_url=image_url,
        topic=rendered["topic"],
        lane=rendered["lane"],
        variant=rendered["variant"],
    )
    fcm_data: dict[str, str] = {
        "articleId": article.id,
        "clusterId": article.cluster_id,
        "notificationId": str(row.id),
        "lane": rendered["lane"],
        "variant": rendered["variant"],
    }
    if image_url:
        fcm_data["imageUrl"] = image_url
    topic_sent, device_sent = send_fcm_prefer_devices(
        session,
        rendered["topic"],
        title,
        body,
        fcm_data,
    )
    if topic_sent or device_sent > 0:
        row.sent = True
        logger.info(
            "Breaking notification sent for article %s devices=%s topic=%s",
            article.id,
            device_sent,
            topic_sent,
        )
