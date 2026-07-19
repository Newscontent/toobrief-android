"""Send breaking-news push when a cluster trends with a fresh published story."""

import logging
import os

from sqlalchemy.orm import Session

from models import ArticleClusterRow, ArticleRow, now_ms
from notification_service import queue_notification, send_fcm_to_topic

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

    title = "Breaking: " + article.headline[:80]
    body = article.summary[:120] if article.summary else article.headline[:120]
    queue_notification(session, title=title, body=body, article_id=article.id)
    fcm_data: dict[str, str] = {
        "articleId": article.id,
        "clusterId": article.cluster_id,
    }
    if article.image_url:
        fcm_data["imageUrl"] = article.image_url
    sent = send_fcm_to_topic(
        "breaking",
        title,
        body,
        fcm_data,
    )
    if sent:
        logger.info("Breaking notification sent for article %s", article.id)
