from dataclasses import dataclass


@dataclass
class IngestStatus:
    last_success_epoch_ms: int = 0
    last_inserted: int = 0
    last_feeds_ok: int = 0
    last_feeds_failed: int = 0
    last_error: str | None = None


INGEST_STATUS = IngestStatus()
