"""Optional AI enrichment via Gemini (preferred) or NVIDIA NIM — summaries, tags, explain."""

import json
import logging
import os
import re
import time
from typing import Optional

import httpx

from models import ArticleRow, quiz_options_to_json, tags_to_json, takeaways_to_json

logger = logging.getLogger("trusted_news.ai")

GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "").strip()
GEMINI_AI_MODEL = os.getenv("GEMINI_AI_MODEL", "gemini-flash-latest").strip()
NVIDIA_API_KEY = os.getenv("NVIDIA_API_KEY", "").strip()
NVIDIA_AI_MODEL = os.getenv("NVIDIA_AI_MODEL", "z-ai/glm-5.2").strip()
NVIDIA_API_BASE = os.getenv(
    "NVIDIA_API_BASE", "https://integrate.api.nvidia.com/v1"
).rstrip("/")
AI_ENRICHMENT_ENABLED = os.getenv("AI_ENRICHMENT_ENABLED", "true").lower() in {
    "1",
    "true",
    "yes",
}
AI_DAILY_BUDGET = max(10, int(os.getenv("AI_DAILY_BUDGET", "500")))

_daily_usage = {"day": "", "count": 0}


def _ai_enabled() -> bool:
    return AI_ENRICHMENT_ENABLED and bool(GEMINI_API_KEY or NVIDIA_API_KEY)


def _within_budget() -> bool:
    today = time.strftime("%Y-%m-%d", time.gmtime())
    if _daily_usage["day"] != today:
        _daily_usage["day"] = today
        _daily_usage["count"] = 0
    return _daily_usage["count"] < AI_DAILY_BUDGET


def _record_ai_call() -> None:
    today = time.strftime("%Y-%m-%d", time.gmtime())
    if _daily_usage["day"] != today:
        _daily_usage["day"] = today
        _daily_usage["count"] = 0
    _daily_usage["count"] += 1


def _extract_json_object(text: str) -> dict:
    match = re.search(r"\{.*\}", text, re.DOTALL)
    if not match:
        return {}
    return json.loads(match.group(0))


def _gemini_json(client: httpx.Client, prompt: str) -> dict:
    response = client.post(
        f"https://generativelanguage.googleapis.com/v1beta/models/"
        f"{GEMINI_AI_MODEL}:generateContent",
        params={"key": GEMINI_API_KEY},
        json={"contents": [{"parts": [{"text": prompt}]}]},
        timeout=45.0,
    )
    if response.status_code >= 400:
        raise httpx.HTTPStatusError(
            f"Gemini HTTP {response.status_code}",
            request=response.request,
            response=response,
        )
    response.raise_for_status()
    _record_ai_call()
    payload = response.json()
    text = (
        payload.get("candidates", [{}])[0]
        .get("content", {})
        .get("parts", [{}])[0]
        .get("text", "")
    )
    return _extract_json_object(text)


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
    _record_ai_call()
    payload = response.json()
    text = payload.get("choices", [{}])[0].get("message", {}).get("content", "")
    return _extract_json_object(text)


def _ai_json(client: httpx.Client, prompt: str) -> dict:
    """Prefer Gemini when configured; otherwise NVIDIA NIM."""
    if not _within_budget():
        return {}
    if GEMINI_API_KEY:
        try:
            data = _gemini_json(client, prompt)
            if data:
                return data
        except Exception as exc:
            logger.warning("Gemini enrichment failed, trying NVIDIA: %s", exc)
    if NVIDIA_API_KEY:
        return _nim_json(client, prompt)
    return {}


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
        "You are a news editor for exam and civic learners. Return JSON only with keys: "
        "summary (max 70 words), category, location, tags (array of strings), "
        "why_it_matters (one sentence), takeaways (array of exactly 3 short bullets), "
        "quiz_prompt (one factual question), quiz_options (array of exactly 4 short answers), "
        "quiz_answer_index (0-3 integer for the correct option), confidence (0-1).\n"
        f"Headline: {article.headline}\n"
        f"URL: {article.original_url}\n"
        f"Existing summary: {article.summary[:300]}"
    )
    try:
        data = _ai_json(client, prompt)
        if not data:
            return None, None, [], 0.0
        from summarize import to_sixty_words

        summary_raw = str(data.get("summary") or "").strip() or None
        summary = to_sixty_words(summary_raw) if summary_raw else None
        why = str(data.get("why_it_matters") or "").strip() or None
        tags = [str(t) for t in (data.get("tags") or [])][:8]
        confidence = float(data.get("confidence") or 0.75)
        _apply_metadata_fields(article, data, tags)
        _apply_explain_fields(article, data)
        return summary, why, tags, confidence
    except Exception as exc:
        logger.warning("AI enrichment failed for %s: %s", article.id, exc)
        return None, None, [], 0.0


def enrich_licensed_article(client: httpx.Client, article: ArticleRow) -> float:
    """Full AI enrichment for LicensedSummary: category, tags, explain mode, importance."""
    if not _ai_enabled() or article.license != "LicensedSummary":
        return 0.0
    prompt = (
        "You are a news editor for exam and civic learners. Return JSON only with keys: "
        "category, location, tags (array of strings), why_it_matters (one sentence), "
        "takeaways (array of exactly 3 short bullets), "
        "quiz_prompt (one factual question), quiz_options (array of exactly 4 short answers), "
        "quiz_answer_index (0-3 integer for the correct option), "
        "importance_hint (0-100 integer), confidence (0-1). Do NOT rewrite the summary.\n"
        f"Headline: {article.headline}\n"
        f"Summary: {article.summary[:300]}"
    )
    try:
        data = _ai_json(client, prompt)
        if not data:
            return 0.0
        tags = [str(t) for t in (data.get("tags") or [])][:8]
        _apply_metadata_fields(article, data, tags)
        why = str(data.get("why_it_matters") or "").strip()
        if why:
            article.why_it_matters = why
        _apply_explain_fields(article, data)
        hint = data.get("importance_hint")
        if hint is not None:
            article.importance_score = max(0.0, min(1.0, float(hint) / 100.0))
        confidence = float(data.get("confidence") or 0.8)
        if confidence < 0.6:
            return confidence
        return confidence
    except Exception as exc:
        logger.warning("AI licensed enrichment failed for %s: %s", article.id, exc)
        return 0.0


def enrich_article_tags_only(client: httpx.Client, article: ArticleRow) -> float:
    """Add category/location/tags for licensed articles without rewriting summary."""
    if not _ai_enabled() or article.license != "LicensedSummary":
        return 0.0
    prompt = (
        "You are a news editor for exam and civic learners. Return JSON only with keys: "
        "category, location, tags (array of strings), why_it_matters (one sentence), "
        "takeaways (array of exactly 3 short bullets), "
        "quiz_prompt (one factual question), quiz_options (array of exactly 4 short answers), "
        "quiz_answer_index (0-3 integer for the correct option), "
        "confidence (0-1). Do NOT rewrite the summary.\n"
        f"Headline: {article.headline}\n"
        f"Summary: {article.summary[:300]}"
    )
    try:
        data = _ai_json(client, prompt)
        if not data:
            return 0.0
        tags = [str(t) for t in (data.get("tags") or [])][:8]
        _apply_metadata_fields(article, data, tags)
        why = str(data.get("why_it_matters") or "").strip()
        if why:
            article.why_it_matters = why
        _apply_explain_fields(article, data)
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


def _apply_explain_fields(article: ArticleRow, data: dict) -> None:
    takeaways = [
        str(item).strip() for item in (data.get("takeaways") or []) if str(item).strip()
    ][:3]
    if takeaways:
        article.takeaways = takeaways_to_json(takeaways)

    quiz_prompt = str(data.get("quiz_prompt") or "").strip()
    quiz_options = [
        str(item).strip()
        for item in (data.get("quiz_options") or [])
        if str(item).strip()
    ][:4]
    answer_raw = data.get("quiz_answer_index")
    answer_index: Optional[int] = None
    if answer_raw is not None and quiz_options:
        try:
            answer_index = int(answer_raw)
        except (TypeError, ValueError):
            answer_index = None
        if answer_index is not None and not (0 <= answer_index < len(quiz_options)):
            answer_index = None

    if quiz_prompt and quiz_options and answer_index is not None:
        article.quiz_prompt = quiz_prompt
        article.quiz_options = quiz_options_to_json(quiz_options)
        article.quiz_answer_index = answer_index
