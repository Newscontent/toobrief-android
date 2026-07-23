"""Tests for share text variants and postcard cadence helpers."""

from postcard_service import WEEKLY_CADENCE, generate_share_text_variants


def test_generate_share_text_variants_returns_unique_captions():
    variants = generate_share_text_variants(
        title="Mind Fuel Monday",
        base_share_text="Short news that teaches.",
        count=3,
    )
    assert len(variants) == 3
    texts = [v["shareText"] for v in variants]
    assert len(set(texts)) == 3
    assert any("Mind Fuel Monday" in t for t in texts)


def test_weekly_cadence_constants():
    assert WEEKLY_CADENCE["packsPerWeek"] == 1
    assert WEEKLY_CADENCE["variantsPerPack"] == 3
