"""Redis-backed cache for resized article hero image bytes."""

from __future__ import annotations

import logging
import os
from typing import Optional

logger = logging.getLogger("trusted_news.image_cache")

REDIS_URL = os.getenv("REDIS_URL", "redis://redis:6379/0")
IMAGE_CACHE_TTL_SECONDS = max(300, int(os.getenv("IMAGE_CACHE_TTL_SECONDS", "86400")))
IMAGE_CACHE_ENABLED = os.getenv("IMAGE_CACHE_ENABLED", "true").lower() in {
    "1",
    "true",
    "yes",
}

_client = None
_client_failed = False


def _get_client():
    global _client, _client_failed
    if _client_failed or not IMAGE_CACHE_ENABLED:
        return None
    if _client is not None:
        return _client
    try:
        import redis

        # Binary client — image bytes must not be decoded as UTF-8.
        _client = redis.from_url(REDIS_URL, decode_responses=False, socket_timeout=2)
        _client.ping()
        return _client
    except Exception as exc:
        logger.warning("Redis image cache unavailable: %s", exc)
        _client_failed = True
        return None


def image_cache_key(article_id: str, width: int, fmt: str = "webp") -> str:
    suffix = (fmt or "webp").strip().lower() or "webp"
    return f"article_image:{article_id}:{width}:{suffix}"


def get_cached_image(
    article_id: str, width: int, fmt: str = "webp"
) -> Optional[bytes]:
    client = _get_client()
    if client is None:
        return None
    try:
        raw = client.get(image_cache_key(article_id, width, fmt))
        if not raw:
            # Legacy key without format (always webp historically).
            if (fmt or "webp").lower() == "webp":
                raw = client.get(f"article_image:{article_id}:{width}")
            if not raw:
                return None
        return bytes(raw)
    except Exception:
        return None


def set_cached_image(
    article_id: str, width: int, body: bytes, fmt: str = "webp"
) -> None:
    if not body:
        return
    client = _get_client()
    if client is None:
        return
    try:
        client.setex(
            image_cache_key(article_id, width, fmt),
            IMAGE_CACHE_TTL_SECONDS,
            body,
        )
    except Exception:
        pass


def invalidate_article_image(article_id: str) -> None:
    client = _get_client()
    if client is None:
        return
    try:
        for key in client.scan_iter(f"article_image:{article_id}:*"):
            client.delete(key)
    except Exception:
        pass
