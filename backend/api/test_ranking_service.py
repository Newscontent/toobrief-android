"""Unit tests for ranking_service."""

import time

from models import ArticleRow
from ranking_service import (
    compute_importance_score,
    compute_rank_score,
    sort_articles_for_feed,
)


def _article(**kwargs) -> ArticleRow:
    row = ArticleRow(
        id=kwargs.get("id", "a1"),
        headline=kwargs.get("headline", "Test headline"),
        summary=kwargs.get("summary", "Summary text here"),
        original_url=kwargs.get("original_url", "https://example.com/a"),
        publisher_id="pub",
        publisher_name="Publisher",
        publisher_home_url="https://example.com",
        published_at_epoch_millis=kwargs.get(
            "published_at_epoch_millis", int(time.time() * 1000)
        ),
        category=kwargs.get("category", "Technology"),
        reading_time_minutes=2,
        image_url=kwargs.get(
            "image_url", "https://cdn.example.com/stories/hero-photo.jpg"
        ),
    )
    row.rank_score = kwargs.get("rank_score", 0.0)
    row.cluster_id = kwargs.get("cluster_id")
    return row


def test_freshness_higher_for_newer_articles():
    now = int(time.time() * 1000)
    fresh = _article(published_at_epoch_millis=now - 30 * 60 * 1000)
    old = _article(
        id="a2",
        published_at_epoch_millis=now - 48 * 60 * 60 * 1000,
    )
    assert compute_rank_score(fresh, now_ms=now) > compute_rank_score(old, now_ms=now)


def test_importance_composite_uses_trust_and_quality():
    article = _article()
    low = compute_importance_score(article, source_trust=0.3, quality_score=0.5)
    high = compute_importance_score(article, source_trust=0.9, quality_score=0.95)
    assert high > low


def test_sort_respects_user_interest():
    now = int(time.time() * 1000)
    tech = _article(id="tech", category="Technology", published_at_epoch_millis=now)
    sports = _article(
        id="sports",
        category="Sports",
        published_at_epoch_millis=now - 1000,
    )
    sorted_rows = sort_articles_for_feed(
        [sports, tech],
        user_interest_by_category={"Technology": 1.0, "Sports": 0.1},
    )
    assert sorted_rows[0].category == "Technology"
