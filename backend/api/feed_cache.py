"""Redis-backed feed response cache."""

import hashlib
import json
import logging
import os
from typing import Any, Optional

logger = logging.getLogger("trusted_news.feed_cache")

REDIS_URL = os.getenv("REDIS_URL", "redis://redis:6379/0")
FEED_CACHE_TTL_SECONDS = max(30, int(os.getenv("FEED_CACHE_TTL_SECONDS", "30")))
FEED_CACHE_ENABLED = os.getenv("FEED_CACHE_ENABLED", "true").lower() in {
    "1",
    "true",
    "yes",
}

_client = None
_client_failed = False


def _get_client():
    global _client, _client_failed
    if _client_failed or not FEED_CACHE_ENABLED:
        return None
    if _client is not None:
        return _client
    try:
        import redis

        _client = redis.from_url(REDIS_URL, decode_responses=True, socket_timeout=2)
        _client.ping()
        return _client
    except Exception as exc:
        logger.warning("Redis feed cache unavailable: %s", exc)
        _client_failed = True
        return None


def cache_key(prefix: str, **parts: str) -> str:
    raw = "|".join(f"{key}={value}" for key, value in sorted(parts.items()))
    digest = hashlib.sha256(raw.encode("utf-8")).hexdigest()[:16]
    return f"{prefix}:{digest}"


def get_cached(key: str) -> Optional[dict[str, Any]]:
    client = _get_client()
    if client is None:
        return None
    try:
        raw = client.get(key)
        if not raw:
            return None
        return json.loads(raw)
    except Exception:
        return None


def set_cached(key: str, payload: dict[str, Any]) -> None:
    client = _get_client()
    if client is None:
        return
    try:
        client.setex(key, FEED_CACHE_TTL_SECONDS, json.dumps(payload))
    except Exception:
        pass


def invalidate_feed_cache() -> None:
    client = _get_client()
    if client is None:
        return
    try:
        for key in client.scan_iter("feed:*"):
            client.delete(key)
    except Exception:
        pass
