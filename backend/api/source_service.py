"""Source registry: RSS feeds and API providers with trust scores and keys."""

import os
import time
from typing import Optional

from sqlalchemy.orm import Session

from models import SourceRow


def _env_api_key(env_key: str) -> str:
    return os.getenv(env_key, "").strip()


def sync_sources_from_config(session: Session) -> None:
    """Upsert RSS feeds and API providers into sources table."""
    from ingest import API_PROVIDERS, active_feed_sources

    now = int(time.time() * 1000)

    for feed in active_feed_sources():
        source_id = f"rss:{feed.publisher_id}"
        row = session.get(SourceRow, source_id)
        if row is None:
            row = SourceRow(
                id=source_id,
                name=feed.publisher_name,
                source_type="rss",
                provider_name="rss",
                feed_url=feed.url,
                trust_score=0.75,
                enabled=True,
                created_at_epoch_millis=now,
            )
            session.add(row)
        else:
            row.name = feed.publisher_name
            row.feed_url = feed.url
        row.updated_at_epoch_millis = now
        row.category_hint = feed.category
        row.license_mode = feed.license
        row.language = feed.language
        row.region = feed.region

    for provider_name, provider in API_PROVIDERS.items():
        source_id = f"api:{provider_name}"
        api_key = _env_api_key(provider.env_key) if provider.env_key else ""
        key_ready = True if not provider.requires_key else bool(api_key)
        row = session.get(SourceRow, source_id)
        if row is None:
            row = SourceRow(
                id=source_id,
                name=provider.label,
                source_type="api",
                provider_name=provider_name,
                env_key=provider.env_key or None,
                trust_score=0.7,
                enabled=key_ready,
                created_at_epoch_millis=now,
            )
            session.add(row)
        else:
            row.name = provider.label
            row.env_key = provider.env_key or None
            if provider.requires_key and not api_key:
                row.enabled = False
        row.api_key = api_key or None
        row.updated_at_epoch_millis = now

    session.commit()


def get_enabled_rss_feeds(session: Session) -> list:
    """Return active FEED_SOURCES entries that are enabled in the sources table."""
    from ingest import active_feed_sources

    feeds = active_feed_sources()
    enabled_ids: set[str] = set()
    rows = (
        session.query(SourceRow.id)
        .filter(SourceRow.source_type == "rss")
        .filter(SourceRow.enabled.is_(True))
        .all()
    )
    enabled_ids = {row.id for row in rows}
    if not enabled_ids:
        return list(feeds)
    return [feed for feed in feeds if f"rss:{feed.publisher_id}" in enabled_ids]


def is_api_provider_enabled(session: Session, provider_name: str) -> bool:
    source_id = f"api:{provider_name}"
    row = session.get(SourceRow, source_id)
    if row is None:
        return False
    return bool(row.enabled)


def set_provider_enabled(session: Session, provider_name: str, enabled: bool) -> dict:
    """Enable/disable all sources for a provider; clear error_count on enable."""
    name = (provider_name or "").strip().lower()
    if not name:
        raise ValueError("provider_name required")

    if name == "rss":
        rows = (
            session.query(SourceRow)
            .filter(
                (SourceRow.provider_name == "rss") | (SourceRow.source_type == "rss")
            )
            .all()
        )
    else:
        rows = (
            session.query(SourceRow)
            .filter(
                (SourceRow.provider_name == name) | (SourceRow.id == f"api:{name}")
            )
            .all()
        )

    if not rows:
        return {"provider": name, "updated": 0, "enabled": enabled, "found": False}

    for row in rows:
        row.enabled = enabled
        if enabled:
            row.error_count = 0
    session.commit()
    return {
        "provider": name,
        "updated": len(rows),
        "enabled": enabled,
        "found": True,
    }


def get_api_key(session: Session, provider_name: str) -> Optional[str]:
    """Resolve API key from sources table, falling back to environment."""
    from ingest import API_PROVIDERS

    source_id = f"api:{provider_name}"
    row = session.get(SourceRow, source_id)
    if row and row.api_key:
        return row.api_key.strip()
    provider = API_PROVIDERS.get(provider_name)
    if provider is None:
        return None
    return _env_api_key(provider.env_key) or None


def record_source_error(session: Session, source_id: str) -> None:
    row = session.get(SourceRow, source_id)
    if row is None:
        return
    row.error_count = (row.error_count or 0) + 1
    row.last_error_at_epoch_millis = int(time.time() * 1000)
    if row.error_count >= 10:
        row.enabled = False
    session.commit()


def record_source_success(session: Session, source_id: str, articles: int) -> None:
    row = session.get(SourceRow, source_id)
    if row is None:
        return
    row.error_count = 0
    row.last_success_at_epoch_millis = int(time.time() * 1000)
    row.total_articles_fetched = (row.total_articles_fetched or 0) + articles
    session.commit()
