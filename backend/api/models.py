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
    hosted_image_url = Column(String, nullable=True)
    license = Column(String, nullable=False, default="LicensedSummary")
    language = Column(String, nullable=False, default="en")
    region = Column(String, nullable=False, default="global")
    cluster_id = Column(String, nullable=True)
    publish_status = Column(String, nullable=False, default="published")
    rank_score = Column(Float, nullable=False, default=0.0)
    location = Column(String, nullable=True)
    tags = Column(Text, nullable=True)
    why_it_matters = Column(Text, nullable=True)
    takeaways = Column(Text, nullable=True)
    quiz_prompt = Column(Text, nullable=True)
    quiz_options = Column(Text, nullable=True)
    quiz_answer_index = Column(Integer, nullable=True)
    ai_confidence = Column(Float, nullable=True)
    editor_boost = Column(Float, nullable=False, default=0.0)
    source_id = Column(String, nullable=True)
    canonical_url = Column(String, nullable=True)
    importance_score = Column(Float, nullable=True)
    rank_components = Column(Text, nullable=True)
    media_type = Column(String, nullable=False, default="image")
    video_url = Column(String, nullable=True)
    source_video_url = Column(String, nullable=True)
    hosted_video_url = Column(String, nullable=True)
    video_mime_type = Column(String, nullable=True)
    video_duration_ms = Column(Integer, nullable=True)
    poster_url = Column(String, nullable=True)
    thumbnail_url = Column(String, nullable=True)
    image_aspect_ratio = Column(Float, nullable=True)
    # Editorial CMS (additive; pipeline rows keep origin='pipeline')
    origin = Column(String, nullable=False, default="pipeline")
    image_rights = Column(String, nullable=True)
    authored_by = Column(String, nullable=True)
    editorial_draft_id = Column(String, nullable=True)
    source_name = Column(String, nullable=True)

    __table_args__ = (
        Index("ix_articles_published_at", "published_at_epoch_millis"),
        Index("ix_articles_category", "category"),
        Index("ix_articles_language_region", "language", "region"),
        Index("ix_articles_publish_status", "publish_status"),
        Index("ix_articles_rank_score", "rank_score"),
        Index("ix_articles_cluster_id", "cluster_id"),
        Index("ix_articles_origin", "origin"),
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
    staff_user_id = Column(String, nullable=True)


class StaffUserRow(Base):
    """Multi-user dashboard identity (owner/admin/editor/reviewer/analyst/developer)."""

    __tablename__ = "staff_users"

    id = Column(String, primary_key=True)
    email = Column(String, nullable=False, unique=True)
    username = Column(String, nullable=False, unique=True)
    display_name = Column(String, nullable=False)
    password_hash = Column(String, nullable=False)
    role = Column(String, nullable=False, default="editor")
    status = Column(String, nullable=False, default="active")
    invited_by = Column(String, nullable=True)
    policy_acknowledged_at_epoch_millis = Column(BigInteger, nullable=True)
    last_login_at_epoch_millis = Column(BigInteger, nullable=True)
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (
        Index("ix_staff_users_role", "role"),
        Index("ix_staff_users_status", "status"),
    )


class StaffInviteRow(Base):
    __tablename__ = "staff_invites"

    id = Column(String, primary_key=True)
    email = Column(String, nullable=False)
    role = Column(String, nullable=False, default="editor")
    token_hash = Column(String, nullable=False, unique=True)
    invited_by = Column(String, nullable=False)
    status = Column(String, nullable=False, default="pending")
    expires_at_epoch_millis = Column(BigInteger, nullable=False)
    accepted_at_epoch_millis = Column(BigInteger, nullable=True)
    created_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (Index("ix_staff_invites_email", "email"),)


class EditorialDraftRow(Base):
    """EyeNewz editorial draft kept out of articles until published."""

    __tablename__ = "editorial_drafts"

    id = Column(String, primary_key=True)
    headline = Column(String, nullable=False, default="")
    summary = Column(Text, nullable=False, default="")
    category = Column(String, nullable=False, default="general")
    tags = Column(Text, nullable=True)
    source_url = Column(String, nullable=False, default="")
    source_name = Column(String, nullable=False, default="")
    image_url = Column(String, nullable=True)
    image_rights = Column(String, nullable=False, default="uploaded")
    status = Column(String, nullable=False, default="draft")
    review_note = Column(Text, nullable=True)
    scheduled_at_epoch_millis = Column(BigInteger, nullable=True)
    published_article_id = Column(String, nullable=True)
    authored_by = Column(String, nullable=False)
    reviewed_by = Column(String, nullable=True)
    language = Column(String, nullable=False, default="en")
    region = Column(String, nullable=False, default="in")
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)
    submitted_at_epoch_millis = Column(BigInteger, nullable=True)
    published_at_epoch_millis = Column(BigInteger, nullable=True)

    __table_args__ = (
        Index("ix_editorial_drafts_status", "status"),
        Index("ix_editorial_drafts_authored_by", "authored_by"),
        Index("ix_editorial_drafts_scheduled", "scheduled_at_epoch_millis"),
    )


class NotificationRow(Base):
    __tablename__ = "notifications"

    id = Column(Integer, primary_key=True, autoincrement=True)
    title = Column(String, nullable=False)
    body = Column(Text, nullable=False)
    article_id = Column(String, nullable=True)
    image_url = Column(String, nullable=True)
    sent = Column(Boolean, nullable=False, default=False)
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    topic = Column(String, nullable=False, default="breaking")
    lane = Column(String, nullable=False, default="")
    variant = Column(String, nullable=False, default="")
    open_count = Column(Integer, nullable=False, default=0)


class PostcardRow(Base):
    """In-feed share postcard creatives (EyeNewz interstitial)."""

    __tablename__ = "postcards"

    id = Column(String, primary_key=True)
    title = Column(String, nullable=False)
    image_url = Column(String, nullable=False)
    share_text = Column(Text, nullable=False, default="")
    cta_label = Column(String, nullable=False, default="Share App")
    enabled = Column(Boolean, nullable=False, default=False)
    sort_order = Column(Integer, nullable=False, default=0)
    insert_every_n = Column(Integer, nullable=False, default=8)
    starts_at_epoch_millis = Column(BigInteger, nullable=True)
    ends_at_epoch_millis = Column(BigInteger, nullable=True)
    view_count = Column(Integer, nullable=False, default=0)
    share_count = Column(Integer, nullable=False, default=0)
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (Index("ix_postcards_enabled_sort", "enabled", "sort_order"),)


class UserProfileRow(Base):
    __tablename__ = "user_profiles"

    device_id = Column(String, primary_key=True)
    favorite_topics = Column(Text, nullable=True)
    hidden_categories = Column(Text, nullable=True)
    blocked_publisher_ids = Column(Text, nullable=True)
    blocked_keywords = Column(Text, nullable=True)
    language = Column(String, nullable=False, default="en")
    region = Column(String, nullable=False, default="global")
    city = Column(String, nullable=True)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)


class FeedImpressionRow(Base):
    __tablename__ = "feed_impressions"

    id = Column(Integer, primary_key=True, autoincrement=True)
    device_id = Column(String, nullable=False)
    article_id = Column(String, nullable=False)
    position = Column(Integer, nullable=False, default=0)
    event_type = Column(String, nullable=False)
    dwell_ms = Column(Integer, nullable=True)
    ranking_variant = Column(String, nullable=True)
    recorded_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (
        Index(
            "ix_feed_impressions_device_time", "device_id", "recorded_at_epoch_millis"
        ),
    )


class DeviceTokenRow(Base):
    __tablename__ = "device_tokens"

    id = Column(Integer, primary_key=True, autoincrement=True)
    device_id = Column(String, nullable=False)
    fcm_token = Column(String, nullable=False)
    platform = Column(String, nullable=False, default="android")
    created_at_epoch_millis = Column(BigInteger, nullable=True)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (Index("ix_device_tokens_device_id", "device_id", unique=True),)


class AppSettingRow(Base):
    """Key/value JSON settings for admin-configurable product loops."""

    __tablename__ = "app_settings"

    key = Column(String, primary_key=True)
    value_json = Column(Text, nullable=False, default="{}")
    updated_at_epoch_millis = Column(BigInteger, nullable=False)


class AiModelRow(Base):
    """Editorial LLM / ModelWatch cards for tech.eyenewz.com."""

    __tablename__ = "ai_models"

    id = Column(String, primary_key=True)
    slug = Column(String, nullable=False, unique=True)
    name = Column(String, nullable=False)
    vendor = Column(String, nullable=False)
    released_at = Column(String, nullable=True)
    status = Column(String, nullable=False, default="ga")
    pricing = Column(String, nullable=False, default="api")
    context_window = Column(String, nullable=True)
    modalities = Column(Text, nullable=True)
    best_for = Column(Text, nullable=True)
    simple_take = Column(Text, nullable=True)
    pro_take = Column(Text, nullable=True)
    website_url = Column(String, nullable=True)
    related_categories = Column(Text, nullable=True)
    published = Column(Boolean, nullable=False, default=True)
    sort_order = Column(Integer, nullable=False, default=0)
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (
        Index("ix_ai_models_published_sort", "published", "sort_order"),
        Index("ix_ai_models_vendor", "vendor"),
    )


class GadgetRow(Base):
    """Phase 2 lite gadget catalog (phones / laptops)."""

    __tablename__ = "gadgets"

    id = Column(String, primary_key=True)
    slug = Column(String, nullable=False, unique=True)
    brand = Column(String, nullable=False)
    name = Column(String, nullable=False)
    category = Column(String, nullable=False, default="phone")
    official_url = Column(String, nullable=True)
    published = Column(Boolean, nullable=False, default=False)
    created_at_epoch_millis = Column(BigInteger, nullable=False)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (Index("ix_gadgets_category_published", "category", "published"),)


class GadgetSpecRow(Base):
    """Key spec fields for a gadget. Editorial only — no scraped dumps."""

    __tablename__ = "gadget_specs"

    id = Column(String, primary_key=True)
    gadget_id = Column(String, nullable=False)
    display = Column(String, nullable=True)
    chip = Column(String, nullable=True)
    ram = Column(String, nullable=True)
    battery = Column(String, nullable=True)
    price_inr = Column(String, nullable=True)
    extra_json = Column(Text, nullable=True)
    updated_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (Index("ix_gadget_specs_gadget_id", "gadget_id"),)


class TechWaitlistRow(Base):
    """iOS waitlist captured from tech.eyenewz.com/get."""

    __tablename__ = "tech_waitlist"

    id = Column(String, primary_key=True)
    email = Column(String, nullable=False, unique=True)
    platform = Column(String, nullable=False, default="ios")
    user_agent = Column(String, nullable=True)
    created_at_epoch_millis = Column(BigInteger, nullable=False)

    __table_args__ = (Index("ix_tech_waitlist_created", "created_at_epoch_millis"),)


def create_session_factory(database_url: str):
    engine = create_engine(database_url, pool_pre_ping=True)
    Base.metadata.create_all(engine)
    _ensure_article_metadata_columns(engine)
    _ensure_editorial_article_columns(engine)
    _ensure_admin_action_columns(engine)
    _ensure_user_profiles_table(engine)
    _ensure_feed_impressions_table(engine)
    _ensure_device_token_columns(engine)
    _ensure_notification_columns(engine)
    _ensure_indexes(engine)
    _ensure_search_vector(engine)
    return sessionmaker(bind=engine, autoflush=False, autocommit=False)


def _ensure_editorial_article_columns(engine) -> None:
    additions = {
        "origin": "VARCHAR NOT NULL DEFAULT 'pipeline'",
        "image_rights": "VARCHAR",
        "authored_by": "VARCHAR",
        "editorial_draft_id": "VARCHAR",
        "source_name": "VARCHAR",
    }
    inspector = inspect(engine)
    if "articles" not in inspector.get_table_names():
        return
    existing = {column["name"] for column in inspector.get_columns("articles")}
    with engine.begin() as connection:
        for name, ddl in additions.items():
            if name not in existing:
                connection.execute(
                    text(
                        f"ALTER TABLE articles ADD COLUMN IF NOT EXISTS {name} {ddl}"
                    )
                )
        connection.execute(
            text(
                "CREATE INDEX IF NOT EXISTS ix_articles_origin ON articles (origin)"
            )
        )


def _ensure_admin_action_columns(engine) -> None:
    inspector = inspect(engine)
    if "admin_actions" not in inspector.get_table_names():
        return
    existing = {column["name"] for column in inspector.get_columns("admin_actions")}
    if "staff_user_id" not in existing:
        with engine.begin() as connection:
            connection.execute(
                text(
                    "ALTER TABLE admin_actions "
                    "ADD COLUMN IF NOT EXISTS staff_user_id VARCHAR"
                )
            )


def _ensure_notification_columns(engine) -> None:
    additions = {
        "topic": "VARCHAR NOT NULL DEFAULT 'breaking'",
        "lane": "VARCHAR NOT NULL DEFAULT ''",
        "variant": "VARCHAR NOT NULL DEFAULT ''",
        "open_count": "INTEGER NOT NULL DEFAULT 0",
        "image_url": "VARCHAR",
    }
    inspector = inspect(engine)
    if "notifications" not in inspector.get_table_names():
        return
    existing = {column["name"] for column in inspector.get_columns("notifications")}
    with engine.begin() as connection:
        for name, ddl in additions.items():
            if name not in existing:
                connection.execute(
                    text(f"ALTER TABLE notifications ADD COLUMN {name} {ddl}")
                )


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
        "takeaways": "TEXT",
        "quiz_prompt": "TEXT",
        "quiz_options": "TEXT",
        "quiz_answer_index": "INTEGER",
        "ai_confidence": "DOUBLE PRECISION",
        "editor_boost": "DOUBLE PRECISION NOT NULL DEFAULT 0",
        "source_id": "VARCHAR",
        "canonical_url": "VARCHAR",
        "importance_score": "DOUBLE PRECISION",
        "rank_components": "TEXT",
        "media_type": "VARCHAR NOT NULL DEFAULT 'image'",
        "video_url": "VARCHAR",
        "source_video_url": "VARCHAR",
        "hosted_video_url": "VARCHAR",
        "hosted_image_url": "VARCHAR",
        "video_mime_type": "VARCHAR",
        "video_duration_ms": "INTEGER",
        "poster_url": "VARCHAR",
        "thumbnail_url": "VARCHAR",
        "image_aspect_ratio": "DOUBLE PRECISION",
    }
    inspector = inspect(engine)
    if "articles" not in inspector.get_table_names():
        return
    existing = {column["name"] for column in inspector.get_columns("articles")}
    with engine.begin() as connection:
        for name, ddl in additions.items():
            if name not in existing:
                # IF NOT EXISTS: concurrent API workers may race on first boot.
                connection.execute(
                    text(
                        f"ALTER TABLE articles ADD COLUMN IF NOT EXISTS {name} {ddl}"
                    )
                )


def _ensure_user_profiles_table(engine) -> None:
    inspector = inspect(engine)
    if "user_profiles" not in inspector.get_table_names():
        with engine.begin() as connection:
            connection.execute(
                text(
                    """
                    CREATE TABLE IF NOT EXISTS user_profiles (
                        device_id VARCHAR PRIMARY KEY,
                        favorite_topics TEXT,
                        hidden_categories TEXT,
                        blocked_publisher_ids TEXT,
                        blocked_keywords TEXT,
                        language VARCHAR NOT NULL DEFAULT 'en',
                        region VARCHAR NOT NULL DEFAULT 'global',
                        city VARCHAR,
                        updated_at_epoch_millis BIGINT NOT NULL
                    )
                    """
                )
            )
        return
    existing = {column["name"] for column in inspector.get_columns("user_profiles")}
    if "city" not in existing:
        with engine.begin() as connection:
            connection.execute(text("ALTER TABLE user_profiles ADD COLUMN city VARCHAR"))


def _ensure_feed_impressions_table(engine) -> None:
    inspector = inspect(engine)
    if "feed_impressions" in inspector.get_table_names():
        return
    with engine.begin() as connection:
        connection.execute(
            text(
                """
                CREATE TABLE IF NOT EXISTS feed_impressions (
                    id SERIAL PRIMARY KEY,
                    device_id VARCHAR NOT NULL,
                    article_id VARCHAR NOT NULL,
                    position INTEGER NOT NULL DEFAULT 0,
                    event_type VARCHAR NOT NULL,
                    dwell_ms INTEGER,
                    ranking_variant VARCHAR,
                    recorded_at_epoch_millis BIGINT NOT NULL
                )
                """
            )
        )
        connection.execute(
            text(
                "CREATE INDEX IF NOT EXISTS ix_feed_impressions_device_time "
                "ON feed_impressions (device_id, recorded_at_epoch_millis)"
            )
        )


def _ensure_device_token_columns(engine) -> None:
    inspector = inspect(engine)
    if "device_tokens" not in inspector.get_table_names():
        return
    existing = {column["name"] for column in inspector.get_columns("device_tokens")}
    with engine.begin() as connection:
        if "created_at_epoch_millis" not in existing:
            connection.execute(
                text(
                    "ALTER TABLE device_tokens "
                    "ADD COLUMN created_at_epoch_millis BIGINT"
                )
            )
            connection.execute(
                text(
                    "UPDATE device_tokens "
                    "SET created_at_epoch_millis = updated_at_epoch_millis "
                    "WHERE created_at_epoch_millis IS NULL"
                )
            )
        connection.execute(
            text(
                "CREATE INDEX IF NOT EXISTS ix_device_tokens_created_at "
                "ON device_tokens (created_at_epoch_millis)"
            )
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
            "CREATE INDEX IF NOT EXISTS ix_articles_rank_score ON articles (rank_score)"
        ),
        "ix_articles_cluster_id": (
            "CREATE INDEX IF NOT EXISTS ix_articles_cluster_id ON articles (cluster_id)"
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
                text("ALTER TABLE articles ADD COLUMN search_vector tsvector")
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


def takeaways_to_json(takeaways: list[str]) -> str:
    return json.dumps(takeaways[:5])


def takeaways_from_json(raw: str | None) -> list[str]:
    return tags_from_json(raw)[:5]


def quiz_options_to_json(options: list[str]) -> str:
    return json.dumps(options[:4])


def quiz_options_from_json(raw: str | None) -> list[str]:
    return tags_from_json(raw)[:4]


def now_ms() -> int:
    return int(time.time() * 1000)
