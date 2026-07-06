from sqlalchemy import (
    BigInteger,
    Column,
    Index,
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
    video_url = Column(String, nullable=True)
    license = Column(String, nullable=False, default="LicensedSummary")
    language = Column(String, nullable=False, default="en")
    region = Column(String, nullable=False, default="global")

    __table_args__ = (
        Index("ix_articles_published_at", "published_at_epoch_millis"),
        Index("ix_articles_category", "category"),
        Index("ix_articles_language_region", "language", "region"),
    )


def create_session_factory(database_url: str):
    engine = create_engine(database_url, pool_pre_ping=True)
    Base.metadata.create_all(engine)
    _ensure_article_metadata_columns(engine)
    _ensure_indexes(engine)
    return sessionmaker(bind=engine, autoflush=False, autocommit=False)


def _ensure_article_metadata_columns(engine) -> None:
    existing = {column["name"] for column in inspect(engine).get_columns("articles")}
    with engine.begin() as connection:
        if "language" not in existing:
            connection.execute(
                text(
                    "ALTER TABLE articles ADD COLUMN language VARCHAR NOT NULL DEFAULT 'en'"
                )
            )
        if "region" not in existing:
            connection.execute(
                text(
                    "ALTER TABLE articles ADD COLUMN region VARCHAR NOT NULL DEFAULT 'global'"
                )
            )
        if "video_url" not in existing:
            connection.execute(
                text("ALTER TABLE articles ADD COLUMN video_url VARCHAR NULL")
            )


def _ensure_indexes(engine) -> None:
    existing = {index["name"] for index in inspect(engine).get_indexes("articles")}
    with engine.begin() as connection:
        if "ix_articles_published_at" not in existing:
            connection.execute(
                text(
                    "CREATE INDEX IF NOT EXISTS ix_articles_published_at ON articles (published_at_epoch_millis)"
                )
            )
        if "ix_articles_category" not in existing:
            connection.execute(
                text(
                    "CREATE INDEX IF NOT EXISTS ix_articles_category ON articles (category)"
                )
            )
        if "ix_articles_language_region" not in existing:
            connection.execute(
                text(
                    "CREATE INDEX IF NOT EXISTS ix_articles_language_region ON articles (language, region)"
                )
            )
