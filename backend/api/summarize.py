import html
import re
from typing import Optional

import httpx

OG_USER_AGENT = "EyeNewzBot/1.0 (+https://eyenewz.com)"
MIN_SUMMARY_WORDS = 12
HN_METADATA_RE = re.compile(
    r"(Article URL:|Comments URL:|Points:\s*\d+|#\s*Comments:)",
    re.IGNORECASE,
)
OG_DESCRIPTION_RE = re.compile(
    r'<meta[^>]+(?:property=["\']og:description["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+property=["\']og:description["\'])',
    re.IGNORECASE,
)
TWITTER_DESCRIPTION_RE = re.compile(
    r'<meta[^>]+(?:name=["\']twitter:description["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+name=["\']twitter:description["\'])',
    re.IGNORECASE,
)
META_DESCRIPTION_RE = re.compile(
    r'<meta[^>]+(?:name=["\']description["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+name=["\']description["\'])',
    re.IGNORECASE,
)


FEED_SUMMARY_WORD_LIMIT = 100


def clean_news_text(value: str) -> str:
    without_tags = re.sub(r"<[^>]+>", " ", value or "")
    decoded = html.unescape(without_tags)
    return " ".join(decoded.split())


def to_sixty_words(text: str) -> str:
    words = (text or "").split()
    if len(words) <= FEED_SUMMARY_WORD_LIMIT:
        return " ".join(words).strip()
    return " ".join(words[:FEED_SUMMARY_WORD_LIMIT]).strip() + "…"


def is_short_summary(text: str, license: str = "LicensedSummary") -> bool:
    if is_weak_summary(text, license):
        return True
    return len((text or "").split()) < FEED_SUMMARY_WORD_LIMIT


def _merge_summary_candidates(
    candidates: list[str],
    headline: str,
    limit: int = FEED_SUMMARY_WORD_LIMIT,
) -> str:
    seen: set[str] = set()
    words: list[str] = []

    def add_phrase(phrase: str) -> None:
        normalized = " ".join((phrase or "").split()).strip()
        if not normalized:
            return
        key = normalized.lower()
        if key in seen:
            return
        for existing in seen:
            if key in existing or existing in key:
                return
        seen.add(key)
        for token in normalized.split():
            if len(words) >= limit:
                return
            words.append(token)

    for candidate in candidates:
        add_phrase(candidate)
    if len(words) < limit:
        add_phrase(headline)
    return " ".join(words)


def is_weak_summary(text: str, license: str) -> bool:
    if license == "MetadataOnly":
        return True
    cleaned = (text or "").strip()
    if not cleaned:
        return True
    if cleaned.lower().startswith("headline and link only"):
        return True
    if HN_METADATA_RE.search(cleaned):
        return True
    words = cleaned.split()
    if len(words) < MIN_SUMMARY_WORDS:
        return True
    url_like = sum(1 for word in words if word.startswith("http") or "://" in word)
    if url_like >= 2 or (words and url_like / len(words) > 0.2):
        return True
    return False


def _first_regex_group(match: re.Match[str]) -> str:
    return next(group for group in match.groups() if group)


def fetch_og_description(client: httpx.Client, page_url: str) -> Optional[str]:
    try:
        response = client.get(
            page_url,
            headers={
                "User-Agent": OG_USER_AGENT,
                "Accept": "text/html,application/xhtml+xml",
            },
            timeout=12.0,
        )
        response.raise_for_status()
        html = response.text[:200_000]
    except Exception:
        return None

    for pattern in (OG_DESCRIPTION_RE, TWITTER_DESCRIPTION_RE, META_DESCRIPTION_RE):
        match = pattern.search(html)
        if match:
            description = clean_news_text(_first_regex_group(match))
            if len(description) >= 40:
                return description
    return None


def enrich_licensed_summary(
    client: httpx.Client,
    headline: str,
    article_url: str,
    current_summary: str,
    *,
    allow_page_fetch: bool = True,
) -> str:
    if not is_short_summary(current_summary, "LicensedSummary"):
        return to_sixty_words(current_summary)

    candidates: list[str] = []
    if current_summary.strip():
        candidates.append(current_summary.strip())

    if allow_page_fetch:
        og_description = fetch_og_description(client, article_url)
        if og_description:
            candidates.append(og_description)

    merged = _merge_summary_candidates(candidates, headline)
    if merged and not is_weak_summary(merged, "LicensedSummary"):
        return to_sixty_words(merged)

    for candidate in candidates:
        trimmed = to_sixty_words(candidate)
        if not is_weak_summary(trimmed, "LicensedSummary"):
            return trimmed

    if candidates:
        return to_sixty_words(candidates[-1])
    return ""
