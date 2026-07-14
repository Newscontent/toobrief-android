import json
import logging
import os
from dataclasses import asdict, dataclass, field

logger = logging.getLogger("trusted_news.ingest_status")

REDIS_URL = os.getenv("REDIS_URL", "redis://redis:6379/0")
INGEST_STATUS_KEY = "trusted_news:ingest_status"


@dataclass
class IngestStatus:
    last_success_epoch_ms: int = 0
    last_inserted: int = 0
    last_feeds_ok: int = 0
    last_feeds_failed: int = 0
    last_error: str | None = None
    fetched: int = 0
    duplicates_removed: int = 0
    raw_staged: int = 0
    published: int = 0
    pending_review: int = 0
    provider_fetch_counts: dict[str, int] = field(default_factory=dict)


INGEST_STATUS = IngestStatus()

_redis_client = None
_redis_failed = False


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
        logger.warning("Ingest status Redis unavailable: %s", exc)
        _redis_failed = True
        return None


def record_ingest_result(
    *,
    inserted: int,
    feeds_ok: int,
    feeds_failed: int,
    error: str | None = None,
    success_epoch_ms: int,
    fetched: int = 0,
    duplicates_removed: int = 0,
    raw_staged: int = 0,
    published: int = 0,
    pending_review: int = 0,
    provider_fetch_counts: dict[str, int] | None = None,
) -> None:
    INGEST_STATUS.last_success_epoch_ms = success_epoch_ms
    INGEST_STATUS.last_inserted = inserted
    INGEST_STATUS.last_feeds_ok = feeds_ok
    INGEST_STATUS.last_feeds_failed = feeds_failed
    INGEST_STATUS.last_error = error
    INGEST_STATUS.fetched = fetched
    INGEST_STATUS.duplicates_removed = duplicates_removed
    INGEST_STATUS.raw_staged = raw_staged
    INGEST_STATUS.published = published
    INGEST_STATUS.pending_review = pending_review
    INGEST_STATUS.provider_fetch_counts = provider_fetch_counts or {}

    client = _redis()
    if client is None:
        return
    try:
        client.set(INGEST_STATUS_KEY, json.dumps(asdict(INGEST_STATUS)))
    except Exception:
        pass


def load_ingest_status() -> IngestStatus:
    client = _redis()
    if client is None:
        return INGEST_STATUS
    try:
        raw = client.get(INGEST_STATUS_KEY)
        if not raw:
            return INGEST_STATUS
        data = json.loads(raw)
        if "provider_fetch_counts" not in data:
            data["provider_fetch_counts"] = {}
        return IngestStatus(**data)
    except Exception:
        return INGEST_STATUS
