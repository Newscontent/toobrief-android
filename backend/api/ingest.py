import hashlib
import re
import time
from dataclasses import dataclass
from typing import Optional

import feedparser
import httpx
from sqlalchemy.orm import Session

from models import ArticleRow

WORD_RE = re.compile(r"\w+")


@dataclass(frozen=True)
class FeedSource:
    url: str
    publisher_id: str
    publisher_name: str
    publisher_home_url: str
    category: str
    license: str = "LicensedSummary"


FEED_SOURCES: list[FeedSource] = [
    FeedSource(
        url="https://android-developers.googleblog.com/feeds/posts/default",
        publisher_id="android-developers",
        publisher_name="Android Developers Blog",
        publisher_home_url="https://android-developers.googleblog.com/",
        category="Android",
    ),
    FeedSource(
        url="https://github.blog/feed/",
        publisher_id="github-blog",
        publisher_name="GitHub Blog",
        publisher_home_url="https://github.blog/",
        category="Cybersecurity",
    ),
    FeedSource(
        url="https://blogs.nvidia.com/feed/",
        publisher_id="nvidia-blog",
        publisher_name="NVIDIA Blog",
        publisher_home_url="https://blogs.nvidia.com/",
        category="Robotics",
    ),
    FeedSource(
        url="https://feeds.arstechnica.com/arstechnica/technology-lab",
        publisher_id="arstechnica",
        publisher_name="Ars Technica",
        publisher_home_url="https://arstechnica.com/",
        category="Technology",
    ),
    FeedSource(
        url="https://techcrunch.com/feed/",
        publisher_id="techcrunch",
        publisher_name="TechCrunch",
        publisher_home_url="https://techcrunch.com/",
        category="Startups",
    ),
    FeedSource(
        url="https://hnrss.org/frontpage",
        publisher_id="hackernews",
        publisher_name="Hacker News",
        publisher_home_url="https://news.ycombinator.com/",
        category="Programming",
        license="MetadataOnly",
    ),
    FeedSource(
        url="https://blog.cloudflare.com/rss/",
        publisher_id="cloudflare-blog",
        publisher_name="Cloudflare Blog",
        publisher_home_url="https://blog.cloudflare.com/",
        category="Cloud",
    ),
    FeedSource(
        url="https://opensource.googleblog.com/feeds/posts/default",
        publisher_id="google-opensource",
        publisher_name="Google Open Source",
        publisher_home_url="https://opensource.googleblog.com/",
        category="OpenSource",
    ),
]


def _article_id(url: str) -> str:
    return hashlib.sha256(url.encode("utf-8")).hexdigest()[:32]


def _reading_time_minutes(text: str) -> int:
    words = len(WORD_RE.findall(text))
    return max(1, min(10, round(words / 200) or 1))


def _to_sixty_words(text: str) -> str:
    words = text.split()
    if len(words) <= 60:
        return text.strip()
    return " ".join(words[:60]).strip() + "…"


def _strip_html(value: str) -> str:
    return re.sub(r"<[^>]+>", " ", value or "").strip()


def _published_ms(entry) -> int:
    if hasattr(entry, "published_parsed") and entry.published_parsed:
        return int(time.mktime(entry.published_parsed) * 1000)
    return int(time.time() * 1000)


def _image_url(entry) -> Optional[str]:
    if getattr(entry, "media_content", None):
        for media in entry.media_content:
            url = media.get("url")
            if url:
                return url
    if getattr(entry, "links", None):
        for link in entry.links:
            if link.get("type", "").startswith("image"):
                return link.get("href")
    return None


def ingest_all_feeds(session: Session) -> int:
    client = httpx.Client(timeout=30.0, follow_redirects=True)
    inserted = 0
    try:
        for source in FEED_SOURCES:
            try:
                response = client.get(source.url)
                response.raise_for_status()
                parsed = feedparser.parse(response.content)
            except Exception:
                continue

            for entry in parsed.entries[:40]:
                link = getattr(entry, "link", None)
                title = getattr(entry, "title", None)
                if not link or not title:
                    continue

                raw_summary = (
                    getattr(entry, "summary", None)
                    or getattr(entry, "description", None)
                    or ""
                )
                summary = _to_sixty_words(_strip_html(raw_summary))
                if source.license == "MetadataOnly" and not summary:
                    summary = "Summary available at the original publisher. Tap to read the full story at the source."

                article = ArticleRow(
                    id=_article_id(link),
                    headline=title.strip(),
                    summary=summary,
                    original_url=link,
                    publisher_id=source.publisher_id,
                    publisher_name=source.publisher_name,
                    publisher_home_url=source.publisher_home_url,
                    published_at_epoch_millis=_published_ms(entry),
                    category=source.category,
                    reading_time_minutes=_reading_time_minutes(summary or title),
                    image_url=_image_url(entry),
                    license=source.license,
                )

                existing = session.get(ArticleRow, article.id)
                if existing is None:
                    session.add(article)
                    inserted += 1
                else:
                    existing.headline = article.headline
                    existing.summary = article.summary
                    existing.published_at_epoch_millis = article.published_at_epoch_millis
                    existing.image_url = article.image_url

        session.commit()
    finally:
        client.close()
    return inserted
