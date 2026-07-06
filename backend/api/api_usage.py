"""Log per-provider API usage for quota and cost tracking."""

import time
from typing import Optional

from sqlalchemy.orm import Session

from models import ApiUsageRow


def log_api_usage(
    session: Session,
    *,
    source_id: str,
    provider: str,
    requests: int = 1,
    articles_fetched: int = 0,
    success: bool = True,
    error_message: Optional[str] = None,
    latency_ms: Optional[int] = None,
) -> None:
    row = ApiUsageRow(
        source_id=source_id,
        provider=provider,
        requests_count=requests,
        articles_fetched=articles_fetched,
        success=success,
        error_message=(error_message or "")[:500] or None,
        latency_ms=latency_ms,
        recorded_at_epoch_millis=int(time.time() * 1000),
    )
    session.add(row)
