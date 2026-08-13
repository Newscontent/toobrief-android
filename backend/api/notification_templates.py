"""Lane-aware push copy templates with A/B title variants (Mind Fuel growth loop)."""

from __future__ import annotations

import re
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
            "Exam signal",
            "Learn this in 60 words",
            "Today’s CA brief: {headline}",
        ],
        "body": "{why} — {summary}",
        "titles_hi_a": [
            "परीक्षा ब्रीफ: {headline}",
            "करंट अफेयर्स सिग्नल",
            "UPSC/SSC · {headline}",
        ],
        "titles_hi_b": [
            "आज का CA ब्रीफ",
            "60 शब्दों में सीखें",
            "Exam signal · {headline}",
        ],
        "why_prefix_hi": "परीक्षा के लिए क्यों ज़रूरी",
        "body_hi": "{why} — {summary}",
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
            "AI signal",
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
            "Civic signal",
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
            "{headline}",
            "Just in: {headline}",
        ],
        "titles_b": [
            "{headline}",
            "Flash: {headline}",
        ],
        "body": "{summary}",
    },
}

# Full headline in title (soft max); short non-descriptive body / CTA.
TOI_TITLE_LIMIT = 100
TOI_BODY_LIMIT = 55
DEFAULT_PUSH_CTA = "Tap to read the brief"

_HOOK_SPLIT = re.compile(r"\s*[:|]\s*|\s+[-–—]\s+")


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
    """Clip at a word boundary when possible (no mid-word ellipsis)."""
    cleaned = " ".join((text or "").split())
    if len(cleaned) <= limit:
        return cleaned
    if limit <= 1:
        return "…"
    budget = limit - 1  # room for …
    window = cleaned[:budget]
    # Prefer last space so we don't cut mid-word.
    cut = window.rfind(" ")
    if cut >= max(8, budget // 3):
        window = window[:cut]
    else:
        window = window.rstrip(".,;:!?-–—")
    return window.rstrip() + "…"


def _hook_from_headline(headline: str) -> str:
    """Prefer the punchy clause before :, |, or dash — else the start of the headline."""
    cleaned = " ".join((headline or "").split())
    if not cleaned:
        return ""
    parts = _HOOK_SPLIT.split(cleaned, maxsplit=1)
    hook = (parts[0] or cleaned).strip()
    # If the hook is tiny (e.g. "Delhi"), keep more of the headline.
    if len(hook) < 12 and len(cleaned) > len(hook):
        return cleaned
    return hook


def _short_push_body(why: str = "", *, body_limit: int = TOI_BODY_LIMIT) -> str:
    """Short why line when it fits; otherwise a non-descriptive CTA (never the summary)."""
    why_clean = " ".join((why or "").split())
    if why_clean and len(why_clean) <= body_limit:
        return why_clean
    if why_clean:
        clipped = _clip(why_clean, body_limit)
        # Prefer CTA over a mid-thought ellipsis why.
        if clipped.endswith("…"):
            return DEFAULT_PUSH_CTA
        return clipped
    return DEFAULT_PUSH_CTA


def format_toi_push_copy(
    headline: str,
    summary: str = "",
    why: str = "",
    *,
    title_limit: int = TOI_TITLE_LIMIT,
    body_limit: int = TOI_BODY_LIMIT,
) -> dict[str, str]:
    """Full headline title + short CTA/why body for Android BigPicture tray UI."""
    cleaned_headline = " ".join((headline or "").split())
    # Prefer the full headline; soft-clip only when over the soft max.
    title = _clip(cleaned_headline, title_limit) if cleaned_headline else ""
    # summary is intentionally unused for body — keep tray non-descriptive.
    _ = summary
    body = _short_push_body(why, body_limit=body_limit)
    if not title and body:
        title = _clip(body, title_limit)
    return {"title": title, "body": body}


def render_lane_push(
    lane: str,
    *,
    headline: str,
    summary: str = "",
    why_it_matters: str = "",
    variant: str | None = None,
    language: str = "en",
) -> dict[str, str]:
    """Return title, body, topic, lane, and variant (a|b) for a Mind Fuel push."""
    meta = LANE_DEFINITIONS.get((lane or "").strip().lower())
    if meta is None:
        meta = LANE_DEFINITIONS["breaking"]
        lane = "breaking"

    chosen = (variant or "").strip().lower()
    if chosen not in {"a", "b"}:
        chosen = random.choice(["a", "b"])

    use_hi = (language or "en").strip().lower().startswith("hi")
    toi = format_toi_push_copy(
        headline,
        summary=summary,
        why=why_it_matters,
    )

    if use_hi and chosen == "a" and meta.get("titles_hi_a"):
        titles = meta["titles_hi_a"]
    elif use_hi and chosen == "b" and meta.get("titles_hi_b"):
        titles = meta["titles_hi_b"]
    else:
        titles = meta["titles_a"] if chosen == "a" else meta["titles_b"]
    template = random.choice(titles)

    # Prefer the full headline so lane prefixes don't eat the title budget.
    # Fixed lane phrases (no {headline}) stay as short brand lines.
    if "{headline}" in template:
        title = toi["title"]
    else:
        title = _clip(template, TOI_TITLE_LIMIT)
    if not title:
        title = toi["title"]

    body = toi["body"]

    return {
        "title": title,
        "body": body,
        "topic": meta["topic"],
        "lane": lane,
        "variant": chosen,
    }
