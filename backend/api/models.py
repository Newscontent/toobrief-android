import json
import time

from sqlalchemy import (
    BigInteger,
    Boolean,
    Column,
    Float,
    Index,
    Integer,
    String,
    Text,
    create_engine,
    inspect,
    text,
)
from sqlalchemy.orm import declarative_base, sessionmaker

Base = declarative_base()


class ArticleRow(Base):
    __tablename__ = "articles"

    id = Column(String, primary_key=True)
    headline = Column(String, nullable=False)
    summary = Column(Text, nullable=False)
    original_url = Column(String, nullable=False)
    publisher_id = Column(String, nullable=False)
    publisher_name = Column(String, nullable=False)
    publisher_home_url = Column(String, nullable=False)
    published_at_epoch_millis = Column(BigInteger, nullable=False)
    category = Column(String, nullable=False)
    reading_time_minutes = Column(BigInteger, nullable=False, default=2)
    image_url = Column(String, nullable=True)
    license = Column(String, nullable=False, default="LicensedSummary")
    language = Column(String, nullable=False, default="en")
    region = Column(String, nullable=False, default="global")
    cluster_id = Column(String, nullable=True)
    publish_status = Column(String, nullable=False, default="published")
    rank_score = Column(Float, nullable=False, default=0.0)
    location = Column(String, nullable=True)
    tags = Column(Text, nullable=True)
    why_it_matters = Column(Text, nullable=True)
    ai_confidence = Column(Float, nullable=True)
    editor_boost = Column(Float, nullable=False, default=0.0)
    source_id = Column(String, nullable=True)
    canonical_url = Column(String, nullable=True)

    __table_args__ = (
        Index("ix_articles_published_at", "published_at_epoch_millis"),
        Index("ix_articles_category", "category"),
        Index("ix_articles_language_region", "language", "region"),
        Index("ix_articles_publish_status", "publish_status"),
        Index("ix_articles_rank_score", "rank_score"),
        Index("ix_articles_cluster_id", "cluster_id"),
    )


class SourceRow(Base):
    __tablename__ = "sources"

    id = Column(String, primary_key=True)
    name = Column(String, nullable=False)
    source_type = Column(String, nullable=False)  # rss | api
    provider_name = Column(String, nullable=False)
    feed_url = Column(String, nullable=True)
    env_key = Column(String, nullable=True)
    api_key = Column(Text, nullable=True)
    trust_score = Column(Float, nullable=False, default=0.7)
    enabled = Column(Boolean, nullable=False, default=True)
    error_count = Column(Integer, nullable=False, default=0)
    total_articles_fetched = Column(Integer, nullable=False, default=0)
    category_hint = Column(String, nullable=True)
    license_mode = Column(String, nullable=True)
    language = Column(String, nullable=True)
    region = Column(String, nullable=True)
    last_success_at_epoch_millis = Column(BigInteger, nullable=True)
    last_error_at_epoch_millis = Column(BigInteger, nullable=True)
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (Index("ix_sources_provider", "provider_name"),)


class ApiUsageRow(Base):
    __tablename__ = "api_usage"

    id = Column(Integer, primary_key=True, autoincrement=True)
    source_id = Column(String, nullable=False)
    provider = Column(String, nullable=False)
    requests_count = Column(Integer, nullable=False, default=1)
    articles_fetched = Column(Integer, nullable=False, default=0)
    success = Column(Boolean, nullable=False, default=True)
    error_message = Column(Text, nullable=True)
    latency_ms = Column(Integer, nullable=True)
    recorded_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (
        Index("ix_api_usage_provider_time", "provider", "recorded_at_epoch_millis"),
    )


class RawArticleRow(Base):
    __tablename__ = "raw_articles"

    id = Column(String, primary_key=True)
    source_id = Column(String, nullable=False)
    provider = Column(String, nullable=False)
    headline = Column(String, nullable=False)
    summary = Column(Text, nullable=False)
    original_url = Column(String, nullable=False)
    canonical_url = Column(String, nullable=False)
    publisher_id = Column(String, nullable=False)
    publisher_name = Column(String, nullable=False)
    publisher_home_url = Column(String, nullable=False)
    published_at_epoch_millis = Column(BigInteger, nullable=False)
    category = Column(String, nullable=False)
    image_url = Column(String, nullable=True)
    license = Column(String, nullable=False, default="LicensedSummary")
    language = Column(String, nullable=False, default="en")
    region = Column(String, nullable=False, default="global")
    payload_json = Column(Text, nullable=True)
    processed = Column(Boolean, nullable=False, default=False)
    fetched_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (
        Index("ix_raw_articles_processed", "processed"),
        Index("ix_raw_articles_fetched_at", "fetched_at_epoch_millis"),
    )


class ArticleClusterRow(Base):
    __tablename__ = "article_clusters"

    id = Column(String, primary_key=True)
    canonical_headline = Column(String, nullable=False)
    source_count = Column(Integer, nullable=False, default=1)
    trending_score = Column(Float, nullable=False, default=0.0)
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)


class UserEventRow(Base):
    __tablename__ = "user_events"

    id = Column(Integer, primary_key=True, autoincrement=True)
    device_id = Column(String, nullable=False, default="anonymous")
    article_id = Column(String, nullable=False)
    event_type = Column(String, nullable=False)
    metadata_json = Column(Text, nullable=True)
    recorded_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (
        Index("ix_user_events_article", "article_id"),
        Index("ix_user_events_type_time", "event_type", "recorded_at_epoch_millis"),
    )


class AdminActionRow(Base):
    __tablename__ = "admin_actions"

    id = Column(Integer, primary_key=True, autoincrement=True)
    article_id = Column(String, nullable=False)
    action = Column(String, nullable=False)
    actor = Column(String, nullable=False, default="system")
    note = Column(Text, nullable=True)
    recorded_at_epoch_millis = Column(BigInteger, nullable=False)


class NotificationRow(Base):
    __tablename__ = "notifications"

    id = Column(Integer, primary_key=True, autoincrement=True)
    title = Column(String, nullable=False)
    body = Column(Text, nullable=False)
    article_id = Column(String, nullable=True)
    sent = Column(Boolean, nullable=False, default=False)
    created_at_epoch_millis = Column(BigInteger, nullable=False)


class DeviceTokenRow(Base):
    __tablename__ = "device_tokens"

    id = Column(Integer, primary_key=True, autoincrement=True)
    device_id = Column(String, nullable=False)
    fcm_token = Column(String, nullable=False)
    platform = Column(String, nullable=False, default="android")
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (
        Index("ix_device_tokens_device_id", "device_id", unique=True),
    )


def create_session_factory(database_url: str):
    engine = create_engine(database_url, pool_pre_ping=True)
    Base.metadata.create_all(engine)
    _ensure_article_metadata_columns(engine)
    _ensure_indexes(engine)
    _ensure_search_vector(engine)
    return sessionmaker(bind=engine, autoflush=False, autocommit=False)


def _ensure_article_metadata_columns(engine) -> None:
    additions = {
        "language": "VARCHAR NOT NULL DEFAULT 'en'",
        "region": "VARCHAR NOT NULL DEFAULT 'global'",
        "cluster_id": "VARCHAR",
        "publish_status": "VARCHAR NOT NULL DEFAULT 'published'",
        "rank_score": "DOUBLE PRECISION NOT NULL DEFAULT 0",
        "location": "VARCHAR",
        "tags": "TEXT",
        "why_it_matters": "TEXT",
        "ai_confidence": "DOUBLE PRECISION",
        "editor_boost": "DOUBLE PRECISION NOT NULL DEFAULT 0",
        "source_id": "VARCHAR",
        "canonical_url": "VARCHAR",
    }
    inspector = inspect(engine)
    if "articles" not in inspector.get_table_names():
        return
    existing = {column["name"] for column in inspector.get_columns("articles")}
    with engine.begin() as connection:
        for name, ddl in additions.items():
            if name not in existing:
                connection.execute(
                    text(f"ALTER TABLE articles ADD COLUMN {name} {ddl}")
                )


def _ensure_indexes(engine) -> None:
    inspector = inspect(engine)
    if "articles" not in inspector.get_table_names():
        return
    existing = {index["name"] for index in inspector.get_indexes("articles")}
    statements = {
        "ix_articles_published_at": (
            "CREATE INDEX IF NOT EXISTS ix_articles_published_at "
            "ON articles (published_at_epoch_millis)"
        ),
        "ix_articles_category": (
            "CREATE INDEX IF NOT EXISTS ix_articles_category ON articles (category)"
        ),
        "ix_articles_language_region": (
            "CREATE INDEX IF NOT EXISTS ix_articles_language_region "
            "ON articles (language, region)"
        ),
        "ix_articles_publish_status": (
            "CREATE INDEX IF NOT EXISTS ix_articles_publish_status "
            "ON articles (publish_status)"
        ),
        "ix_articles_rank_score": (
            "CREATE INDEX IF NOT EXISTS ix_articles_rank_score "
            "ON articles (rank_score)"
        ),
        "ix_articles_cluster_id": (
            "CREATE INDEX IF NOT EXISTS ix_articles_cluster_id "
            "ON articles (cluster_id)"
        ),
    }
    with engine.begin() as connection:
        for name, statement in statements.items():
            if name not in existing:
                connection.execute(text(statement))


def _ensure_search_vector(engine) -> None:
    inspector = inspect(engine)
    if "articles" not in inspector.get_table_names():
        return
    existing = {column["name"] for column in inspector.get_columns("articles")}
    with engine.begin() as connection:
        if "search_vector" not in existing:
            connection.execute(
                text(
                    "ALTER TABLE articles ADD COLUMN search_vector tsvector"
                )
            )
            connection.execute(
                text(
                    """
                    UPDATE articles SET search_vector =
                      to_tsvector('english',
                        coalesce(headline, '') || ' ' ||
                        coalesce(summary, '') || ' ' ||
                        coalesce(publisher_name, ''))
                    """
                )
            )
            connection.execute(
                text(
                    "CREATE INDEX IF NOT EXISTS ix_articles_search_vector "
                    "ON articles USING gin (search_vector)"
                )
            )


def tags_to_json(tags: list[str]) -> str:
    return json.dumps(tags)


def tags_from_json(raw: str | None) -> list[str]:
    if not raw:
        return []
    try:
        value = json.loads(raw)
        return [str(item) for item in value] if isinstance(value, list) else []
    except json.JSONDecodeError:
        return []


def now_ms() -> int:
    return int(time.time() * 1000)
