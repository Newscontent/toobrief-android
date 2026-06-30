from sqlalchemy import BigInteger, Column, String, Text, create_engine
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


def create_session_factory(database_url: str):
    engine = create_engine(database_url, pool_pre_ping=True)
    Base.metadata.create_all(engine)
    return sessionmaker(bind=engine, autoflush=False, autocommit=False)
