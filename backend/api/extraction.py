"""In-memory article text extraction. Full HTML/body is never persisted."""

from __future__ import annotations

import logging
import os
import re
from dataclasses import dataclass
from typing import Optional

import httpx

from robots_policy import EYENEWZ_BOT_UA, may_fetch_page

logger = logging.getLogger("trusted_news.extraction")

EXTRACT_MAX_BYTES = max(50_000, int(os.getenv("EXTRACT_MAX_BYTES", "300000")))
EXTRACT_TIMEOUT_SECONDS = float(os.getenv("EXTRACT_TIMEOUT_SECONDS", "15"))
# BART-large encoder max is 1024 tokens; stay well under to avoid HF 400s.
EXTRACT_MAX_WORDS = max(200, int(os.getenv("EXTRACT_MAX_WORDS", "450")))
EXTRACT_MAX_CHARS = max(1000, int(os.getenv("EXTRACT_MAX_CHARS", "2800")))

_WHITESPACE_RE = re.compile(r"\s+")


@dataclass(frozen=True)
class ExtractedArticle:
    """Transient extraction result — discard after summarization."""

    text: str
    word_count: int
    title: Optional[str] = None


def _normalize_text(value: str) -> str:
    return _WHITESPACE_RE.sub(" ", (value or "").strip())


def truncate_lead_biased(
    text: str,
    max_words: int = EXTRACT_MAX_WORDS,
    max_chars: int = EXTRACT_MAX_CHARS,
) -> str:
    normalized = _normalize_text(text)
    if len(normalized) > max_chars:
        normalized = normalized[:max_chars].rsplit(" ", 1)[0]
    words = normalized.split()
    if len(words) <= max_words:
        return " ".join(words)
    return " ".join(words[:max_words])


def extract_article_text(client: httpx.Client, page_url: str) -> Optional[ExtractedArticle]:
    """
    Fetch and extract main article text in memory.

    Respects robots.txt. Never writes HTML or body to the database — callers
    must discard the returned text after summarization.
    """
    url = (page_url or "").strip()
    if not url.startswith(("http://", "https://")):
        return None
    if not may_fetch_page(client, url):
        logger.info("robots disallow extract: %s", url)
        return None

    try:
        response = client.get(
            url,
            headers={
                "User-Agent": EYENEWZ_BOT_UA,
                "Accept": "text/html,application/xhtml+xml",
            },
            timeout=EXTRACT_TIMEOUT_SECONDS,
            follow_redirects=True,
        )
        response.raise_for_status()
    except Exception as exc:
        logger.info("extract fetch failed for %s: %s", url, exc)
        return None

    raw = response.content[:EXTRACT_MAX_BYTES]
    try:
        html = raw.decode(response.encoding or "utf-8", errors="replace")
    except Exception:
        html = raw.decode("utf-8", errors="replace")

    text = ""
    title: Optional[str] = None
    try:
        import trafilatura

        text = trafilatura.extract(
            html,
            include_comments=False,
            include_tables=False,
            favor_recall=False,
            url=url,
        ) or ""
        metadata = trafilatura.extract_metadata(html)
        if metadata is not None:
            title = getattr(metadata, "title", None) or None
    except Exception as exc:
        logger.warning("trafilatura failed for %s: %s", url, exc)
        text = ""

    if not text or len(text.split()) < 80:
        # Fallback: strip tags lightly when trafilatura yields too little.
        stripped = re.sub(r"(?is)<script[^>]*>.*?</script>", " ", html)
        stripped = re.sub(r"(?is)<style[^>]*>.*?</style>", " ", stripped)
        stripped = re.sub(r"<[^>]+>", " ", stripped)
        text = _normalize_text(stripped)

    text = truncate_lead_biased(_normalize_text(text))
    words = text.split()
    if len(words) < 60:
        logger.info("extract too short (%s words) for %s", len(words), url)
        return None

    return ExtractedArticle(text=text, word_count=len(words), title=title)
