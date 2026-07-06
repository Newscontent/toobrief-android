"""Optional AI enrichment via NVIDIA NIM — only for MetadataOnly / licensed-safe sources."""

import json
import logging
import os
import re
from typing import Optional

import httpx

from models import ArticleRow, tags_to_json

logger = logging.getLogger("trusted_news.ai")

NVIDIA_API_KEY = os.getenv("NVIDIA_API_KEY", "").strip()
NVIDIA_AI_MODEL = os.getenv("NVIDIA_AI_MODEL", "z-ai/glm-5.2").strip()
NVIDIA_API_BASE = os.getenv(
    "NVIDIA_API_BASE", "https://integrate.api.nvidia.com/v1"
).rstrip("/")


def _ai_enabled() -> bool:
    return bool(NVIDIA_API_KEY)


def _nim_json(client: httpx.Client, prompt: str) -> dict:
    response = client.post(
        f"{NVIDIA_API_BASE}/chat/completions",
        headers={
            "Authorization": f"Bearer {NVIDIA_API_KEY}",
            "Content-Type": "application/json",
        },
        json={
            "model": NVIDIA_AI_MODEL,
            "messages": [{"role": "user", "content": prompt}],
            "temperature": 0.2,
            "max_tokens": 1024,
        },
        timeout=45.0,
    )
    response.raise_for_status()
    payload = response.json()
    text = (
        payload.get("choices", [{}])[0]
        .get("message", {})
        .get("content", "")
    )
    match = re.search(r"\{.*\}", text, re.DOTALL)
    if not match:
        return {}
    return json.loads(match.group(0))


def enrich_article_metadata(
    client: httpx.Client, article: ArticleRow
) -> tuple[Optional[str], Optional[str], list[str], float]:
    """
    Full enrichment for MetadataOnly articles (summary + metadata).
    Returns (summary, why_it_matters, tags, confidence).
    """
    if not _ai_enabled() or article.license != "MetadataOnly":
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
        data = _nim_json(client, prompt)
        if not data:
            return None, None, [], 0.0
        summary = str(data.get("summary") or "").strip() or None
        why = str(data.get("why_it_matters") or "").strip() or None
        tags = [str(t) for t in (data.get("tags") or [])][:8]
        confidence = float(data.get("confidence") or 0.75)
        _apply_metadata_fields(article, data, tags)
        return summary, why, tags, confidence
    except Exception as exc:
        logger.warning("AI enrichment failed for %s: %s", article.id, exc)
        return None, None, [], 0.0


def enrich_article_tags_only(client: httpx.Client, article: ArticleRow) -> float:
    """Add category/location/tags for licensed articles without rewriting summary."""
    if not _ai_enabled() or article.license != "LicensedSummary":
        return 0.0
    prompt = (
        "You are a news editor. Return JSON only with keys: "
        "category, location, tags (array of strings), why_it_matters (one sentence), "
        "confidence (0-1). Do NOT rewrite the summary.\n"
        f"Headline: {article.headline}\n"
        f"Summary: {article.summary[:300]}"
    )
    try:
        data = _nim_json(client, prompt)
        if not data:
            return 0.0
        tags = [str(t) for t in (data.get("tags") or [])][:8]
        _apply_metadata_fields(article, data, tags)
        why = str(data.get("why_it_matters") or "").strip()
        if why:
            article.why_it_matters = why
        return float(data.get("confidence") or 0.8)
    except Exception as exc:
        logger.warning("AI tag enrichment failed for %s: %s", article.id, exc)
        return 0.0


def _apply_metadata_fields(article: ArticleRow, data: dict, tags: list[str]) -> None:
    category = str(data.get("category") or "").strip()
    location = str(data.get("location") or "").strip()
    if category:
        article.category = category.replace(" ", "")
    if location:
        article.location = location
    if tags:
        article.tags = tags_to_json(tags)
