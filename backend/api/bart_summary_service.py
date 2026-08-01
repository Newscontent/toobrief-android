"""BART-large-CNN summarization via Hugging Face Inference (extract → summarize → discard)."""

from __future__ import annotations

import json
import logging
import os
import re
import time
from dataclasses import dataclass
from typing import Optional

import httpx

from extraction import ExtractedArticle, extract_article_text, truncate_lead_biased
from summarize import (
    BART_FEED_WORD_MAX,
    BART_FEED_WORD_MIN,
    clamp_summary_words,
    count_words,
    faithfulness_score,
    first_sentence,
    needs_bart_summary,
)

logger = logging.getLogger("trusted_news.bart")

HF_API_TOKEN = os.getenv("HF_API_TOKEN", "").strip()
HF_BART_ENDPOINT_URL = os.getenv("HF_BART_ENDPOINT_URL", "").strip().rstrip("/")
HF_BART_MODEL = os.getenv("HF_BART_MODEL", "facebook/bart-large-cnn").strip()
BART_SUMMARY_ENABLED = os.getenv("BART_SUMMARY_ENABLED", "false").lower() in {
    "1",
    "true",
    "yes",
}
BART_SHADOW_MODE = os.getenv("BART_SHADOW_MODE", "true").lower() in {
    "1",
    "true",
    "yes",
}
BART_SUMMARIZE_ALL = os.getenv("BART_SUMMARIZE_ALL", "false").lower() in {
    "1",
    "true",
    "yes",
}
BART_DAILY_BUDGET = max(10, int(os.getenv("BART_DAILY_BUDGET", "800")))
BART_TIMEOUT_SECONDS = float(os.getenv("BART_TIMEOUT_SECONDS", "30"))
BART_FAITHFULNESS_MIN = float(os.getenv("BART_FAITHFULNESS_MIN", "0.35"))
BART_MAX_LENGTH = max(60, int(os.getenv("BART_MAX_LENGTH", "120")))
BART_MIN_LENGTH = max(20, int(os.getenv("BART_MIN_LENGTH", "40")))

_DEFAULT_INFERENCE_URL = (
    f"https://router.huggingface.co/hf-inference/models/{HF_BART_MODEL}"
)

_daily_usage = {"day": "", "count": 0, "success": 0, "fallback": 0}


@dataclass(frozen=True)
class LumenBrief:
    summary: str
    lede: str
    why_it_matters: Optional[str]
    takeaways: list[str]
    faithfulness: float
    origin: str = "bart"
    source_word_count: int = 0


@dataclass(frozen=True)
class BartMetrics:
    day: str
    count: int
    success: int
    fallback: int
    budget: int


def bart_enabled() -> bool:
    return BART_SUMMARY_ENABLED and bool(HF_API_TOKEN)


def bart_shadow_mode() -> bool:
    return BART_SHADOW_MODE


def bart_summarize_all() -> bool:
    return BART_SUMMARIZE_ALL


def should_attempt_bart(existing_summary: str, license: str) -> bool:
    """ClearTake: when BART_SUMMARIZE_ALL, attempt every article."""
    if BART_SUMMARIZE_ALL:
        return True
    return needs_bart_summary(existing_summary, license)

def _within_budget() -> bool:
    today = time.strftime("%Y-%m-%d", time.gmtime())
    if _daily_usage["day"] != today:
        _daily_usage["day"] = today
        _daily_usage["count"] = 0
        _daily_usage["success"] = 0
        _daily_usage["fallback"] = 0
    return _daily_usage["count"] < BART_DAILY_BUDGET


def _record_call(*, success: bool) -> None:
    today = time.strftime("%Y-%m-%d", time.gmtime())
    if _daily_usage["day"] != today:
        _daily_usage["day"] = today
        _daily_usage["count"] = 0
        _daily_usage["success"] = 0
        _daily_usage["fallback"] = 0
    _daily_usage["count"] += 1
    if success:
        _daily_usage["success"] += 1
    else:
        _daily_usage["fallback"] += 1


def bart_metrics() -> BartMetrics:
    _within_budget()
    return BartMetrics(
        day=_daily_usage["day"],
        count=int(_daily_usage["count"]),
        success=int(_daily_usage["success"]),
        fallback=int(_daily_usage["fallback"]),
        budget=BART_DAILY_BUDGET,
    )


def _endpoint_url() -> str:
    if HF_BART_ENDPOINT_URL:
        return HF_BART_ENDPOINT_URL
    return _DEFAULT_INFERENCE_URL


def _parse_summary_payload(payload: object) -> str:
    if isinstance(payload, list) and payload:
        first = payload[0]
        if isinstance(first, dict):
            return str(
                first.get("summary_text")
                or first.get("generated_text")
                or first.get("translation_text")
                or ""
            ).strip()
        return str(first).strip()
    if isinstance(payload, dict):
        if "summary_text" in payload:
            return str(payload["summary_text"]).strip()
        if "generated_text" in payload:
            return str(payload["generated_text"]).strip()
        if "error" in payload:
            raise RuntimeError(str(payload["error"]))
    return ""


def call_bart_summarize(client: httpx.Client, article_text: str) -> str:
    """Call HF BART summarization endpoint. Does not persist input text."""
    inputs = truncate_lead_biased(article_text)
    response = client.post(
        _endpoint_url(),
        headers={
            "Authorization": f"Bearer {HF_API_TOKEN}",
            "Content-Type": "application/json",
        },
        json={
            "inputs": inputs,
            "parameters": {
                "max_length": BART_MAX_LENGTH,
                "min_length": BART_MIN_LENGTH,
                "do_sample": False,
            },
            "options": {"wait_for_model": True},
        },
        timeout=BART_TIMEOUT_SECONDS,
    )
    if response.status_code == 503:
        # Model loading — one short retry.
        time.sleep(2.0)
        response = client.post(
            _endpoint_url(),
            headers={
                "Authorization": f"Bearer {HF_API_TOKEN}",
                "Content-Type": "application/json",
            },
            json={
                "inputs": inputs,
                "parameters": {
                    "max_length": BART_MAX_LENGTH,
                    "min_length": BART_MIN_LENGTH,
                    "do_sample": False,
                },
                "options": {"wait_for_model": True},
            },
            timeout=BART_TIMEOUT_SECONDS,
        )
    if response.status_code >= 400:
        raise httpx.HTTPStatusError(
            f"HF BART HTTP {response.status_code}: {response.text[:200]}",
            request=response.request,
            response=response,
        )
    payload = response.json()
    summary = _parse_summary_payload(payload)
    if not summary:
        raise RuntimeError(f"Empty BART response: {payload!r}"[:300])
    return summary


def _heuristic_why(summary: str, headline: str) -> str:
    base = first_sentence(summary) or headline
    return clamp_summary_words(
        f"Why it matters: {base}",
        limit=40,
    )


def _heuristic_takeaways(summary: str) -> list[str]:
    sentences = [
        s.strip()
        for s in re.split(r"(?<=[.!?])\s+", summary)
        if s.strip() and len(s.split()) >= 5
    ]
    out: list[str] = []
    for sentence in sentences[:3]:
        out.append(clamp_summary_words(sentence, limit=28))
    if not out and summary:
        out.append(clamp_summary_words(summary, limit=28))
    return out


def build_lumen_brief(
    raw_summary: str,
    source_text: str,
    *,
    headline: str,
    why_it_matters: Optional[str] = None,
    takeaways: Optional[list[str]] = None,
) -> Optional[LumenBrief]:
    cleaned = clamp_summary_words(
        raw_summary,
        limit=BART_FEED_WORD_MAX,
        prefer_min=BART_FEED_WORD_MIN,
    )
    words = count_words(cleaned)
    if words < max(20, BART_FEED_WORD_MIN // 2):
        return None
    score = faithfulness_score(cleaned, source_text)
    if score < BART_FAITHFULNESS_MIN:
        logger.info(
            "BART faithfulness %.2f < %.2f — rejecting",
            score,
            BART_FAITHFULNESS_MIN,
        )
        return None
    lede = first_sentence(cleaned) or clamp_summary_words(headline, limit=24)
    why = (why_it_matters or "").strip() or _heuristic_why(cleaned, headline)
    tips = takeaways if takeaways else _heuristic_takeaways(cleaned)
    return LumenBrief(
        summary=cleaned,
        lede=lede,
        why_it_matters=why,
        takeaways=tips,
        faithfulness=score,
        origin="bart",
        source_word_count=count_words(source_text),
    )


def lumen_brief_to_json(brief: LumenBrief) -> str:
    return json.dumps(
        {
            "summary": brief.summary,
            "lede": brief.lede,
            "why_it_matters": brief.why_it_matters,
            "takeaways": brief.takeaways,
            "faithfulness": round(brief.faithfulness, 3),
            "origin": brief.origin,
            "source_word_count": brief.source_word_count,
        },
        ensure_ascii=False,
    )


def summarize_url_with_bart(
    client: httpx.Client,
    *,
    url: str,
    headline: str,
    license: str = "LicensedSummary",
    existing_summary: str = "",
) -> Optional[LumenBrief]:
    """
    Extract article text, run BART, build Lumen Brief, discard extraction.

    Returns None on any failure (caller keeps RSS/OG/Gemini fallback).
    """
    if not bart_enabled():
        return None
    if not _within_budget():
        logger.info("BART daily budget exhausted")
        return None
    if not (url or "").strip():
        return None
    if not should_attempt_bart(existing_summary, license):
        return None

    extracted: Optional[ExtractedArticle] = None
    try:
        extracted = extract_article_text(client, url)
        if extracted is None:
            _record_call(success=False)
            return None
        raw = call_bart_summarize(client, extracted.text)
        brief = build_lumen_brief(raw, extracted.text, headline=headline)
        if brief is None:
            _record_call(success=False)
            return None
        _record_call(success=True)
        return brief
    except Exception as exc:
        logger.warning("BART summarize failed for %s: %s", url, exc)
        _record_call(success=False)
        return None
    finally:
        # Explicitly drop reference to full text (extract-and-discard).
        extracted = None


def apply_lumen_brief_to_article(article, brief: LumenBrief, *, shadow: bool) -> None:
    """Write brief fields onto ArticleRow. Shadow mode only fills brief_pack."""
    from models import takeaways_to_json

    pack = lumen_brief_to_json(brief)
    if hasattr(article, "brief_pack"):
        article.brief_pack = pack
    if hasattr(article, "summary_origin"):
        article.summary_origin = "bart_shadow" if shadow else "bart"
    if shadow:
        return
    article.summary = brief.summary
    if brief.why_it_matters and not (article.why_it_matters or "").strip():
        article.why_it_matters = brief.why_it_matters
    if brief.takeaways and not (article.takeaways or "").strip():
        article.takeaways = takeaways_to_json(brief.takeaways)
    if hasattr(article, "lede"):
        article.lede = brief.lede


def maybe_enrich_article_with_bart(client: httpx.Client, article) -> bool:
    """
    Attempt ClearTake (BART) brief for articles.
    Returns True when a brief was produced (served or shadow-stored).
    """
    if not bart_enabled():
        return False
    license = article.license or "LicensedSummary"
    summary = article.summary or ""
    origin = (getattr(article, "summary_origin", None) or "")
    if origin == "bart" and not bart_shadow_mode():
        return False
    # Promote prior shadow ClearTake packs into served summary without re-calling HF.
    if (
        not bart_shadow_mode()
        and origin == "bart_shadow"
        and (getattr(article, "brief_pack", None) or "").strip()
    ):
        try:
            pack = json.loads(article.brief_pack)
            brief = LumenBrief(
                summary=str(pack.get("summary") or "").strip(),
                lede=str(pack.get("lede") or "").strip(),
                why_it_matters=(pack.get("why_it_matters") or None),
                takeaways=list(pack.get("takeaways") or []),
                faithfulness=float(pack.get("faithfulness") or 0.0),
                origin="bart",
                source_word_count=int(pack.get("source_word_count") or 0),
            )
            if brief.summary:
                apply_lumen_brief_to_article(article, brief, shadow=False)
                return True
        except Exception:
            logger.info("Could not promote shadow brief_pack for %s", getattr(article, "id", ""))
    if not should_attempt_bart(summary, license):
        return False
    brief = summarize_url_with_bart(
        client,
        url=article.original_url,
        headline=article.headline or "",
        license=license,
        existing_summary=summary,
    )
    if brief is None:
        return False
    apply_lumen_brief_to_article(article, brief, shadow=bart_shadow_mode())
    return True
