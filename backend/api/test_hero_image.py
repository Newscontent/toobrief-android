"""Tests for hero image verify/rank helpers."""

from types import SimpleNamespace
from unittest.mock import MagicMock

from image_resolver import (
    image_url_variants,
    is_generic_publisher_image_url,
    normalize_image_url,
    score_image_url,
    upgrade_image_url,
)
from hero_image import VerifiedImage, apply_hero_to_article, pick_best_images


def test_toiimg_upgrade_keeps_thumb_path():
    """TOI CDN needs /thumb/; stripping it causes 404s on static.toiimg.com."""
    with_thumb = (
        "https://static.toiimg.com/thumb/msid-132917507,width-1280,height-720,"
        "resizemode-6,overlay-toi_sw,pt-32,y_pad-600/photo.jpg"
    )
    without_thumb = (
        "https://static.toiimg.com/msid-132917507,width-1280,height-720,"
        "resizemode-6,overlay-toi_sw,pt-32,y_pad-600/photo.jpg"
    )
    assert upgrade_image_url(with_thumb) == with_thumb
    assert "/thumb/msid-" in upgrade_image_url(without_thumb)
    assert normalize_image_url(with_thumb) == with_thumb
    variants = image_url_variants(without_thumb)
    assert with_thumb in variants or any("/thumb/msid-" in v for v in variants)


def test_upgrade_does_not_strip_bare_thumb():
    """Universal rule: never destroy /thumb/ paths used by publisher CDNs."""
    url = "https://cdn.example.com/thumb/story-hero.jpg"
    assert upgrade_image_url(url) == url


def test_toi_default_placeholder_is_generic():
    assert is_generic_publisher_image_url(
        "https://static.toiimg.com/photo/msid-47529300/47529300.jpg"
    )


def test_image_url_variants_keeps_original_and_upgrade():
    raw = "https://static.toiimg.com/msid-1,width-800/photo.jpg"
    variants = image_url_variants(raw)
    assert raw in variants
    assert any("/thumb/msid-" in v for v in variants)


def test_toiimg_photo_cms_left_alone():
    photo = "https://static.toiimg.com/photo/92222747.cms"
    assert upgrade_image_url(photo) == photo
    assert normalize_image_url(photo) == photo


def test_score_prefers_story_photo_over_logo():
    photo = score_image_url(
        "https://cdn.example.com/uploads/2026/07/story-photo.jpg",
        width=1200,
        height=675,
    )
    logo = score_image_url("https://cdn.example.com/assets/logo-icon.png", width=120, height=120)
    assert photo > logo


def test_generic_urls_rejected():
    assert is_generic_publisher_image_url("https://cdn.example.com/favicon.ico")
    assert is_generic_publisher_image_url("https://cdn.example.com/default-og.png")
    assert not is_generic_publisher_image_url(
        "https://images.example.com/2026/07/police-2-4.jpg"
    )


def test_apply_hero_sets_best_and_fallback(monkeypatch):
    article = SimpleNamespace(
        id="abc123",
        image_url=None,
        thumbnail_url=None,
        poster_url=None,
        hosted_image_url=None,
        image_aspect_ratio=None,
    )
    monkeypatch.setattr("hero_image.storage_enabled", lambda: False)
    best = VerifiedImage(
        url="https://cdn.example.com/a.jpg",
        width=800,
        height=450,
        body=b"x" * 9000,
        score=50,
        downloadable=True,
    )
    fallback = VerifiedImage(
        url="https://cdn.example.com/b.jpg",
        width=640,
        height=360,
        score=30,
        downloadable=False,
    )
    apply_hero_to_article(article, best, fallback)
    assert article.image_url == best.url
    assert article.thumbnail_url == fallback.url
    assert article.poster_url == best.url
    assert article.image_aspect_ratio == round(800 / 450, 4)


def test_pick_best_prefers_downloadable(monkeypatch):
    def fake_verify(client, url, referer=None):
        if "good" in url:
            return VerifiedImage(
                url=url,
                width=900,
                height=500,
                body=b"y" * 9000,
                score=80,
                downloadable=True,
            )
        if "blocked" in url:
            return VerifiedImage(url=url, score=40, downloadable=False)
        return None

    monkeypatch.setattr("hero_image.verify_image_url", fake_verify)
    monkeypatch.setattr(
        "hero_image.normalize_image_url",
        lambda url, base=None: url if url.startswith("http") else None,
    )
    monkeypatch.setattr("hero_image.upgrade_image_url", lambda url: url)
    monkeypatch.setattr(
        "hero_image.is_generic_publisher_image_url",
        lambda url: False,
    )
    monkeypatch.setattr(
        "hero_image.score_image_url",
        lambda url, width=0, height=0: 80 if "good" in url else 40,
    )

    best, fallback = pick_best_images(
        MagicMock(),
        [
            "https://cdn.example.com/blocked.jpg",
            "https://cdn.example.com/good.jpg",
            "https://cdn.example.com/dead.jpg",
        ],
        referer="https://example.com/story",
    )
    assert best is not None
    assert "good" in best.url
    assert best.downloadable is True
