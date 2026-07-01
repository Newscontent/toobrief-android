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


# Official publisher RSS feeds — headline + excerpt + link to source only.
FEED_SOURCES: list[FeedSource] = [
    FeedSource(
        url="https://android-developers.googleblog.com/feeds/posts/default",
        publisher_id="android-developers",
        publisher_name="Android Developers Blog",
        publisher_home_url="https://android-developers.googleblog.com/",
        category="Android",
    ),
    FeedSource(
        url="https://developer.apple.com/news/rss/news.rss",
        publisher_id="apple-developer",
        publisher_name="Apple Developer News",
        publisher_home_url="https://developer.apple.com/news/",
        category="Apple",
    ),
    FeedSource(
        url="https://devblogs.microsoft.com/feed/",
        publisher_id="microsoft-devblogs",
        publisher_name="Microsoft DevBlogs",
        publisher_home_url="https://devblogs.microsoft.com/",
        category="Microsoft",
    ),
    FeedSource(
        url="https://blog.google/technology/ai/rss/",
        publisher_id="google-ai-blog",
        publisher_name="Google AI Blog",
        publisher_home_url="https://blog.google/technology/ai/",
        category="ArtificialIntelligence",
    ),
    FeedSource(
        url="https://opensource.googleblog.com/feeds/posts/default",
        publisher_id="google-opensource",
        publisher_name="Google Open Source",
        publisher_home_url="https://opensource.googleblog.com/",
        category="OpenSource",
    ),
    FeedSource(
        url="https://github.blog/feed/",
        publisher_id="github-blog",
        publisher_name="GitHub Blog",
        publisher_home_url="https://github.blog/",
        category="Cybersecurity",
    ),
    FeedSource(
        url="https://blog.jetbrains.com/kotlin/feed/",
        publisher_id="jetbrains-kotlin",
        publisher_name="Kotlin Blog",
        publisher_home_url="https://blog.jetbrains.com/kotlin/",
        category="Programming",
    ),
    FeedSource(
        url="https://stackoverflow.blog/feed/",
        publisher_id="stackoverflow-blog",
        publisher_name="Stack Overflow Blog",
        publisher_home_url="https://stackoverflow.blog/",
        category="DeveloperTools",
    ),
    FeedSource(
        url="https://aws.amazon.com/blogs/aws/feed/",
        publisher_id="aws-blog",
        publisher_name="AWS News Blog",
        publisher_home_url="https://aws.amazon.com/blogs/aws/",
        category="Cloud",
    ),
    FeedSource(
        url="https://blog.cloudflare.com/rss/",
        publisher_id="cloudflare-blog",
        publisher_name="Cloudflare Blog",
        publisher_home_url="https://blog.cloudflare.com/",
        category="Cloud",
    ),
    FeedSource(
        url="https://blogs.nvidia.com/feed/",
        publisher_id="nvidia-blog",
        publisher_name="NVIDIA Blog",
        publisher_home_url="https://blogs.nvidia.com/",
        category="Nvidia",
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
        url="https://openai.com/blog/rss.xml",
        publisher_id="openai-blog",
        publisher_name="OpenAI Blog",
        publisher_home_url="https://openai.com/blog/",
        category="OpenAI",
        license="MetadataOnly",
    ),
    # Anthropic has no official RSS — community mirror of anthropic.com/news (link-out only).
    FeedSource(
        url="https://raw.githubusercontent.com/Olshansk/rss-feeds/main/feeds/feed_anthropic_news.xml",
        publisher_id="anthropic-news",
        publisher_name="Anthropic News",
        publisher_home_url="https://www.anthropic.com/news",
        category="Anthropic",
        license="MetadataOnly",
    ),
    FeedSource(
        url="https://www.technologyreview.com/topic/artificial-intelligence/feed/",
        publisher_id="mit-tech-review-ai",
        publisher_name="MIT Technology Review",
        publisher_home_url="https://www.technologyreview.com/topic/artificial-intelligence/",
        category="ArtificialIntelligence",
    ),
]


def _article_id(url: str) -> str:
    return hashlib.sha256(url.encode("utf-8")).hexdigest()[:32]


def _normalize_headline(headline: str) -> str:
    return re.sub(r"\W+", " ", headline.lower()).strip()[:120]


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


def _entry_to_article(source: FeedSource, entry) -> Optional[ArticleRow]:
    link = getattr(entry, "link", None)
    title = getattr(entry, "title", None)
    if not link or not title:
        return None

    raw_summary = (
        getattr(entry, "summary", None)
        or getattr(entry, "description", None)
        or ""
    )
    summary = _to_sixty_words(_strip_html(raw_summary))
    if source.license == "MetadataOnly":
        summary = (
            summary
            if summary
            else "Headline and link only. Read the full story at the original publisher."
        )

    return ArticleRow(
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


def ingest_all_feeds(session: Session) -> int:
    client = httpx.Client(timeout=30.0, follow_redirects=True)
    inserted = 0
    deduped: dict[str, ArticleRow] = {}
    try:
        for source in FEED_SOURCES:
            try:
                response = client.get(source.url)
                response.raise_for_status()
                parsed = feedparser.parse(response.content)
            except Exception:
                continue

            for entry in parsed.entries[:30]:
                article = _entry_to_article(source, entry)
                if article is None:
                    continue
                headline_key = _normalize_headline(article.headline)
                existing = deduped.get(headline_key)
                if existing is None or article.published_at_epoch_millis > existing.published_at_epoch_millis:
                    deduped[headline_key] = article

        for article in deduped.values():
            existing = session.get(ArticleRow, article.id)
            if existing is None:
                session.add(article)
                inserted += 1
            else:
                existing.headline = article.headline
                existing.summary = article.summary
                existing.published_at_epoch_millis = article.published_at_epoch_millis
                existing.image_url = article.image_url
                existing.category = article.category
                existing.license = article.license

        session.commit()
        _prune_stale_articles(session)
    finally:
        client.close()
    return inserted


def _prune_stale_articles(session: Session, days: int = 45) -> None:
    cutoff_ms = int((time.time() - days * 24 * 60 * 60) * 1000)
    session.query(ArticleRow).filter(ArticleRow.published_at_epoch_millis < cutoff_ms).delete()
    session.commit()
