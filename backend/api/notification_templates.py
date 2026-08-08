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

# TOI-style tray limits: short punchy title + one complete subtitle line.
TOI_TITLE_LIMIT = 42
TOI_BODY_LIMIT = 110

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


def format_toi_push_copy(
    headline: str,
    summary: str = "",
    why: str = "",
    *,
    title_limit: int = TOI_TITLE_LIMIT,
    body_limit: int = TOI_BODY_LIMIT,
) -> dict[str, str]:
    """Build a short title + readable body for Android BigPicture tray UI."""
    cleaned_headline = " ".join((headline or "").split())
    title = _clip(_hook_from_headline(cleaned_headline), title_limit)

    why_clean = " ".join((why or "").split())
    summary_clean = " ".join((summary or "").split())

    body_source = why_clean or summary_clean
    if not body_source:
        # Use remainder after hook, or full headline as fallback.
        hook = _hook_from_headline(cleaned_headline)
        remainder = cleaned_headline
        if hook and cleaned_headline.startswith(hook) and len(cleaned_headline) > len(hook):
            remainder = cleaned_headline[len(hook) :].lstrip(" :|-–—")
        body_source = remainder or cleaned_headline

    # Avoid duplicating the title in the body when summary equals headline.
    if body_source == cleaned_headline and title and not title.endswith("…"):
        if cleaned_headline.startswith(title.rstrip("…")):
            rest = cleaned_headline[len(title.rstrip("…")) :].lstrip(" :|-–—")
            if rest:
                body_source = rest

    body = _clip(body_source, body_limit)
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
) -> dict[str, str]:
    """Return title, body, topic, lane, and variant (a|b) for a Mind Fuel push."""
    meta = LANE_DEFINITIONS.get((lane or "").strip().lower())
    if meta is None:
        meta = LANE_DEFINITIONS["breaking"]
        lane = "breaking"

    chosen = (variant or "").strip().lower()
    if chosen not in {"a", "b"}:
        chosen = random.choice(["a", "b"])

    # Base TOI copy from headline/summary (short title, fitting body).
    toi = format_toi_push_copy(
        headline,
        summary=summary,
        why=why_it_matters,
    )

    titles = meta["titles_a"] if chosen == "a" else meta["titles_b"]
    template = random.choice(titles)
    # Templates that don't embed {headline} keep their fixed short phrase;
    # those that do get the already-short TOI hook.
    if "{headline}" in template:
        title = template.format(headline=toi["title"])
        title = _clip(title, TOI_TITLE_LIMIT)
    else:
        title = _clip(template, TOI_TITLE_LIMIT)

    why = _clip(why_it_matters or meta["why_prefix"], 60)
    summary_short = toi["body"] or _clip(summary or headline, TOI_BODY_LIMIT)
    body = meta["body"].format(
        why=why,
        summary=summary_short,
        headline=toi["title"],
    )
    body = _clip(body, TOI_BODY_LIMIT)

    return {
        "title": title,
        "body": body,
        "topic": meta["topic"],
        "lane": lane,
        "variant": chosen,
    }
