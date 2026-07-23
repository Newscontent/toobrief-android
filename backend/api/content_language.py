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

# Map verbose / provider language labels onto ISO-ish codes used by the app.
_LANGUAGE_ALIASES = {
    "en": "en",
    "eng": "en",
    "english": "en",
    "hi": "hi",
    "hin": "hi",
    "hindi": "hi",
    "te": "te",
    "tel": "te",
    "telugu": "te",
    "es": "es",
    "spa": "es",
    "spanish": "es",
}


def normalize_language_code(value: str | None, fallback: str = "en") -> str:
    """Normalize provider language strings (e.g. 'english') to short codes."""
    raw = (value or "").strip().lower()
    if not raw:
        return fallback
    if raw in _LANGUAGE_ALIASES:
        return _LANGUAGE_ALIASES[raw]
    # "en-IN", "en_US"
    primary = raw.replace("_", "-").split("-", 1)[0]
    return _LANGUAGE_ALIASES.get(primary, primary or fallback)


def detect_content_language(text: str, fallback: str = "en") -> str:
    """Lightweight language hint for RSS/API items wrongly tagged as English."""
    sample = (text or "").strip()
    fallback = normalize_language_code(fallback, "en")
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
