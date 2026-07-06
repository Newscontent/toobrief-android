"""Optional AI enrichment — only for MetadataOnly / licensed-safe sources."""

import json
import logging
import os
import re
from typing import Optional

import httpx

from models import ArticleRow, tags_to_json

logger = logging.getLogger("trusted_news.ai")

GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "").strip()
GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-2.0-flash")


def _can_enrich(article: ArticleRow) -> bool:
    if not GEMINI_API_KEY:
        return False
    # Licensed publisher text stays as-is; enrich metadata for metadata-only items.
    return article.license == "MetadataOnly"


def enrich_article_metadata(
    client: httpx.Client, article: ArticleRow
) -> tuple[Optional[str], Optional[str], list[str], float]:
    """
    Returns (summary, why_it_matters, tags, confidence).
    Empty when AI is disabled or not applicable.
    """
    if not _can_enrich(article):
        return None, None, [], 0.0

    prompt = (
        "You are a news editor. Return JSON only with keys: "
        "summary (max 60 words), category, location, tags (array of strings), "
        "why_it_matters (one sentence), confidence (0-1).\n"
        f"Headline: {article.headline}\n"
        f"URL: {article.original_url}\n"
        f"Existing summary: {article.summary[:300]}"
    )
    try:
        response = client.post(
            f"https://generativelanguage.googleapis.com/v1beta/models/"
            f"{GEMINI_MODEL}:generateContent",
            params={"key": GEMINI_API_KEY},
            json={"contents": [{"parts": [{"text": prompt}]}]},
            timeout=30.0,
        )
        response.raise_for_status()
        payload = response.json()
        text = (
            payload.get("candidates", [{}])[0]
            .get("content", {})
            .get("parts", [{}])[0]
            .get("text", "")
        )
        match = re.search(r"\{.*\}", text, re.DOTALL)
        if not match:
            return None, None, [], 0.0
        data = json.loads(match.group(0))
        summary = str(data.get("summary") or "").strip() or None
        why = str(data.get("why_it_matters") or "").strip() or None
        tags = [str(t) for t in (data.get("tags") or [])][:8]
        confidence = float(data.get("confidence") or 0.75)
        category = str(data.get("category") or "").strip()
        location = str(data.get("location") or "").strip()
        if category:
            article.category = category.replace(" ", "")
        if location:
            article.location = location
        if tags:
            article.tags = tags_to_json(tags)
        return summary, why, tags, confidence
    except Exception as exc:
        logger.warning("AI enrichment failed for %s: %s", article.id, exc)
        return None, None, [], 0.0
