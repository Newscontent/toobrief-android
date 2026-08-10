"""Per-provider rate-limit cooldown so ingest does not re-hit exhausted quotas."""

from __future__ import annotations

import logging
import os
import time
from typing import Optional

logger = logging.getLogger("trusted_news.provider_cooldown")

REDIS_URL = os.getenv("REDIS_URL", "redis://redis:6379/0")
COOLDOWN_KEY_PREFIX = "trusted_news:provider_cooldown:"
DEFAULT_COOLDOWN_SECONDS = max(
    60, min(3600, int(os.getenv("PROVIDER_RATE_LIMIT_COOLDOWN_SECONDS", "900")))
)

_redis_client = None
_redis_failed = False
# Process-local fallback when Redis is unavailable.
_memory_until: dict[str, float] = {}


def _redis():
    global _redis_client, _redis_failed
    if _redis_failed:
        return None
    if _redis_client is not None:
        return _redis_client
    try:
        import redis

        _redis_client = redis.from_url(
            REDIS_URL, decode_responses=True, socket_timeout=2
        )
        _redis_client.ping()
        return _redis_client
    except Exception as exc:
        logger.warning("Provider cooldown Redis unavailable: %s", exc)
        _redis_failed = True
        return None


def _key(provider: str) -> str:
    return f"{COOLDOWN_KEY_PREFIX}{provider.strip().lower()}"


def set_provider_cooldown(provider: str, seconds: Optional[int] = None) -> int:
    """Mark provider as cooling down. Returns TTL applied."""
    ttl = max(30, int(seconds if seconds is not None else DEFAULT_COOLDOWN_SECONDS))
    name = provider.strip().lower()
    if not name:
        return ttl
    _memory_until[name] = time.time() + ttl
    client = _redis()
    if client is not None:
        try:
            client.setex(_key(name), ttl, "1")
        except Exception as exc:
            logger.warning("Failed to persist cooldown for %s: %s", name, exc)
    logger.info("Provider %s cooling down for %ss", name, ttl)
    return ttl


def is_provider_on_cooldown(provider: str) -> bool:
    name = provider.strip().lower()
    if not name:
        return False
    client = _redis()
    if client is not None:
        try:
            return bool(client.exists(_key(name)))
        except Exception:
            pass
    until = _memory_until.get(name)
    if until is None:
        return False
    if time.time() >= until:
        _memory_until.pop(name, None)
        return False
    return True


def clear_provider_cooldown(provider: str) -> None:
    name = provider.strip().lower()
    _memory_until.pop(name, None)
    client = _redis()
    if client is not None:
        try:
            client.delete(_key(name))
        except Exception:
            pass
