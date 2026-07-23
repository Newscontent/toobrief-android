"""Lane-aware push copy templates with A/B title variants (Mind Fuel growth loop)."""

from __future__ import annotations

import random
from typing import Any

# FCM topics users can subscribe to from settings / onboarding.
LANE_DEFINITIONS: dict[str, dict[str, Any]] = {
    "exam": {
        "label": "Exam & Current Affairs",
        "topic": "Exam_Current_Affairs",
        "why_prefix": "Why it matters for exams",
        "titles_a": [
            "Exam brief: {headline}",
            "Current affairs signal",
            "UPSC/SSC · {headline}",
        ],
        "titles_b": [
            "Mind Fuel · exams",
            "Learn this in 60 words",
            "Today’s CA brief: {headline}",
        ],
        "body": "{why} — {summary}",
    },
    "ai": {
        "label": "AI / Tech / Careers",
        "topic": "Artificial_Intelligence",
        "why_prefix": "Why builders should care",
        "titles_a": [
            "AI brief: {headline}",
            "Tech signal for builders",
            "Model / tools update",
        ],
        "titles_b": [
            "Mind Fuel · AI",
            "Skip the doomscroll — read this",
            "Career-ready AI brief",
        ],
        "body": "{why} — {summary}",
    },
    "civic": {
        "label": "Curiosity / Civic IQ",
        "topic": "Education",
        "why_prefix": "Why this matters",
        "titles_a": [
            "Civic brief: {headline}",
            "Schemes & science, short",
            "Curiosity card",
        ],
        "titles_b": [
            "Mind Fuel · civic IQ",
            "One useful fact today",
            "Learn, don’t doomscroll",
        ],
        "body": "{why} — {summary}",
    },
    "breaking": {
        "label": "Breaking",
        "topic": "breaking",
        "why_prefix": "Breaking",
        "titles_a": [
            "Breaking: {headline}",
            "Just in: {headline}",
        ],
        "titles_b": [
            "EyeNewz alert: {headline}",
            "Flash: {headline}",
        ],
        "body": "{summary}",
    },
}


def list_lane_templates() -> list[dict[str, Any]]:
    return [
        {
            "id": lane_id,
            "label": meta["label"],
            "topic": meta["topic"],
            "whyPrefix": meta["why_prefix"],
            "sampleTitlesA": meta["titles_a"][:2],
            "sampleTitlesB": meta["titles_b"][:2],
        }
        for lane_id, meta in LANE_DEFINITIONS.items()
    ]


def _clip(text: str, limit: int) -> str:
    cleaned = " ".join((text or "").split())
    if len(cleaned) <= limit:
        return cleaned
    return cleaned[: max(0, limit - 1)].rstrip() + "…"


def render_lane_push(
    lane: str,
    *,
    headline: str,
    summary: str = "",
    why_it_matters: str = "",
    variant: str | None = None,
) -> dict[str, str]:
    """Return title, body, topic, lane, and variant (a|b) for a Mind Fuel push."""
    meta = LANE_DEFINITIONS.get((lane or "").strip().lower())
    if meta is None:
        meta = LANE_DEFINITIONS["breaking"]
        lane = "breaking"

    chosen = (variant or "").strip().lower()
    if chosen not in {"a", "b"}:
        chosen = random.choice(["a", "b"])

    titles = meta["titles_a"] if chosen == "a" else meta["titles_b"]
    template = random.choice(titles)
    short_headline = _clip(headline, 72)
    title = template.format(headline=short_headline)
    title = _clip(title, 80)

    why = _clip(why_it_matters or meta["why_prefix"], 60)
    summary_short = _clip(summary or headline, 100)
    body = meta["body"].format(why=why, summary=summary_short, headline=short_headline)
    body = _clip(body, 140)

    return {
        "title": title,
        "body": body,
        "topic": meta["topic"],
        "lane": lane,
        "variant": chosen,
    }
