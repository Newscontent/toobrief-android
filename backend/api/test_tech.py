"""Unit tests for EyeNewz Tech helpers."""

from tech_html import render_model_html, render_story_html
from tech_seed import SEED_AI_MODELS
from tech_service import is_valid_email, normalize_email, slugify


class _Article:
    id = "story-1"
    headline = "New chip <launch>"
    summary = "A brief about chips."
    original_url = "https://example.com/story"
    publisher_id = "the-verge"
    publisher_name = "The Verge"
    publisher_home_url = "https://www.theverge.com/"
    published_at_epoch_millis = 1_700_000_000_000
    category = "Technology"
    reading_time_minutes = 2
    image_url = "https://cdn.example/hero.jpg"
    hosted_image_url = None
    poster_url = None
    thumbnail_url = None
    media_type = "image"
    video_url = None
    hosted_video_url = None
    why_it_matters = "It ships this week."
    takeaways = '["Faster NPU","On-device AI"]'
    license = "LicensedSummary"
    publish_status = "published"


class _Model:
    id = "m1"
    slug = "gpt-4o"
    name = "GPT-4o"
    vendor = "OpenAI"
    released_at = "2024-05"
    status = "ga"
    pricing = "free+paid"
    context_window = "128K"
    modalities = '["text","image"]'
    best_for = "Everyday chat"
    simple_take = "OpenAI’s all-rounder."
    pro_take = "Watch rate limits."
    website_url = "https://openai.com/chatgpt"
    related_categories = '["OpenAI"]'
    published = True
    sort_order = 10


def test_slugify_and_email():
    assert slugify("GPT 4o!") == "gpt-4o"
    assert slugify("") == "model"
    assert normalize_email("  Ada@EyeNewz.com ") == "ada@eyenewz.com"
    assert is_valid_email("ada@eyenewz.com")
    assert not is_valid_email("not-an-email")


def test_seed_cards_are_unique_and_complete():
    slugs = [item["slug"] for item in SEED_AI_MODELS]
    assert len(slugs) >= 15
    assert len(slugs) == len(set(slugs))
    for item in SEED_AI_MODELS:
        assert item["name"]
        assert item["vendor"]
        assert item["simple_take"]
        assert item["website_url"].startswith("https://")


def test_story_html_escapes_and_canonical():
    html = render_story_html(_Article())
    assert "New chip &lt;launch&gt;" in html
    assert "https://tech.eyenewz.com/story/story-1" in html
    assert "Read original" in html
    assert "<script" in html.lower() or "application/ld+json" in html


def test_model_html_includes_specs():
    html = render_model_html(_Model(), related=[])
    assert "GPT-4o" in html
    assert "128K" in html
    assert "https://tech.eyenewz.com/models/gpt-4o" in html
