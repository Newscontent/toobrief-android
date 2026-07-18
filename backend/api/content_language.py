"""Lightweight content-language hints for feed gating."""

from __future__ import annotations

import re

_SPANISH_HINT_RE = re.compile(
    r"\b("
    r"el|la|los|las|del|una|unos|unas|por|para|como|más|esta|este|estos|"
    r"está|están|invita|comunicación|lanzamiento|telescopio|medios|"
    r"acreditación|plazo|misión|ya|está|abierto|noticias"
    r")\b"
    r"|[áéíóúñ¿¡]",
    re.IGNORECASE,
)
_NON_LATIN_RE = re.compile(
    r"[\u0900-\u097F\u0980-\u09FF\u0A00-\u0A7F\u0A80-\u0AFF"
    r"\u0B00-\u0B7F\u0B80-\u0BFF\u0C00-\u0C7F\u0C80-\u0CFF"
    r"\u0D00-\u0D7F\u0600-\u06FF]"
)


def detect_content_language(text: str, fallback: str = "en") -> str:
    """Lightweight language hint for RSS/API items wrongly tagged as English."""
    sample = (text or "").strip()
    if not sample:
        return fallback
    lowered = sample.lower()
    if "read this release in english" in lowered:
        return "es"
    if _NON_LATIN_RE.search(sample):
        # Script-based Indian languages / Urdu — keep as non-English bucket.
        return "hi" if fallback == "en" else fallback
    spanish_hits = len(_SPANISH_HINT_RE.findall(sample))
    latin_words = re.findall(r"[A-Za-zÁÉÍÓÚÑáéíóúñ]{3,}", sample)
    if (
        latin_words
        and spanish_hits >= 3
        and spanish_hits >= max(2, len(latin_words) // 4)
    ):
        return "es"
    return fallback
