"""URL canonicalization and headline similarity for deduplication."""

import re
from difflib import SequenceMatcher
from urllib.parse import parse_qs, urlencode, urlparse, urlunparse

_TRACKING_PARAMS = {
    "utm_source",
    "utm_medium",
    "utm_campaign",
    "utm_term",
    "utm_content",
    "utm_id",
    "fbclid",
    "gclid",
    "mc_cid",
    "mc_eid",
    "ref",
    "ref_src",
}


def canonicalize_url(url: str) -> str:
    """Normalize URLs so the same story from tracking links shares one id."""
    parsed = urlparse((url or "").strip())
    if not parsed.scheme or not parsed.netloc:
        return (url or "").strip()

    netloc = parsed.netloc.lower()
    if netloc.startswith("www."):
        netloc = netloc[4:]

    path = parsed.path.rstrip("/") or "/"
    params = parse_qs(parsed.query, keep_blank_values=False)
    filtered = {
        key: value
        for key, value in params.items()
        if key.lower() not in _TRACKING_PARAMS
    }
    query = urlencode(filtered, doseq=True)
    return urlunparse((parsed.scheme.lower(), netloc, path, "", query, ""))


def normalize_headline(headline: str) -> str:
    return re.sub(r"\W+", " ", (headline or "").lower()).strip()[:120]


def headline_similarity(left: str, right: str) -> float:
    a = normalize_headline(left)
    b = normalize_headline(right)
    if not a or not b:
        return 0.0
    if a == b:
        return 1.0
    return SequenceMatcher(None, a, b).ratio()


def is_duplicate_headline(
    headline: str,
    existing_headlines: list[str],
    threshold: float = 0.88,
) -> bool:
    for existing in existing_headlines:
        if headline_similarity(headline, existing) >= threshold:
            return True
    return False
