"""Tests for feed quality gates (hero image + freshness)."""

from types import SimpleNamespace

from feed_quality import apply_feed_quality_filters, feed_cutoff_ms, has_real_hero_image


def test_has_real_hero_image_rejects_empty_and_logo():
    assert not has_real_hero_image(SimpleNamespace(image_url=None, poster_url=None, thumbnail_url=None))
    assert not has_real_hero_image(
        SimpleNamespace(image_url="https://cdn.example/favicon.ico", poster_url=None, thumbnail_url=None)
    )
    assert has_real_hero_image(
        SimpleNamespace(
            image_url="https://cdn.example/story/photo-123.jpg",
            poster_url=None,
            thumbnail_url=None,
        )
    )


def test_apply_feed_quality_filters_drops_imageless(monkeypatch):
    monkeypatch.setattr("feed_quality.FEED_REQUIRE_HERO_IMAGE", True)
    rows = [
        SimpleNamespace(image_url="", poster_url=None, thumbnail_url=None, id="a"),
        SimpleNamespace(
            image_url="https://cdn.example/news/hero.webp",
            poster_url=None,
            thumbnail_url=None,
            id="b",
        ),
    ]
    kept = apply_feed_quality_filters(rows)
    assert [r.id for r in kept] == ["b"]


def test_feed_cutoff_is_recent():
    now = 1_700_000_000_000
    cutoff = feed_cutoff_ms(now)
    # Default 72h window
    assert now - cutoff == 72 * 3_600_000
