import hashlib
import re
import time
from dataclasses import dataclass
from typing import Optional
from urllib.parse import urljoin

import feedparser
import httpx
from sqlalchemy import desc
from sqlalchemy.orm import Session

from models import ArticleRow
from summarize import enrich_licensed_summary, is_weak_summary, to_sixty_words

WORD_RE = re.compile(r"\w+")
OG_FETCH_BUDGET = 60
OG_BACKFILL_LIMIT = 120
SUMMARY_ENRICH_BUDGET = 40
SUMMARY_BACKFILL_LIMIT = 60
OG_USER_AGENT = "TrustedNewsBot/1.0 (+https://cubicalrants.cloud)"
IMG_SRC_RE = re.compile(r"""<img[^>]+src=["']([^"']+)["']""", re.IGNORECASE)
OG_IMAGE_RE = re.compile(
    r'<meta[^>]+(?:property=["\']og:image(?::secure_url)?["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+property=["\']og:image(?::secure_url)?["\'])',
    re.IGNORECASE,
)
TWITTER_IMAGE_RE = re.compile(
    r'<meta[^>]+(?:name=["\']twitter:image["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+name=["\']twitter:image["\'])',
    re.IGNORECASE,
)


@dataclass(frozen=True)
class FeedSource:
    url: str
    publisher_id: str
    publisher_name: str
    publisher_home_url: str
    category: str
    license: str = "LicensedSummary"
    language: str = "en"
    region: str = "global"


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
    FeedSource(
        url="https://www.theverge.com/rss/index.xml",
        publisher_id="the-verge",
        publisher_name="The Verge",
        publisher_home_url="https://www.theverge.com/",
        category="Technology",
    ),
    FeedSource(
        url="https://www.wired.com/feed/rss",
        publisher_id="wired",
        publisher_name="Wired",
        publisher_home_url="https://www.wired.com/",
        category="Technology",
    ),
    FeedSource(
        url="https://feeds.bbci.co.uk/news/technology/rss.xml",
        publisher_id="bbc-technology",
        publisher_name="BBC Technology",
        publisher_home_url="https://www.bbc.com/news/technology",
        category="Technology",
    ),
    FeedSource(
        url="https://www.engadget.com/rss.xml",
        publisher_id="engadget",
        publisher_name="Engadget",
        publisher_home_url="https://www.engadget.com/",
        category="Technology",
    ),
    FeedSource(
        url="https://9to5google.com/feed/",
        publisher_id="9to5google",
        publisher_name="9to5Google",
        publisher_home_url="https://9to5google.com/",
        category="Google",
    ),
    FeedSource(
        url="https://9to5mac.com/feed/",
        publisher_id="9to5mac",
        publisher_name="9to5Mac",
        publisher_home_url="https://9to5mac.com/",
        category="Apple",
    ),
    FeedSource(
        url="https://ai.meta.com/blog/rss/",
        publisher_id="meta-ai-blog",
        publisher_name="Meta AI Blog",
        publisher_home_url="https://ai.meta.com/blog/",
        category="Meta",
    ),
    FeedSource(
        url="https://huggingface.co/blog/feed.xml",
        publisher_id="huggingface-blog",
        publisher_name="Hugging Face Blog",
        publisher_home_url="https://huggingface.co/blog",
        category="MachineLearning",
    ),
    FeedSource(
        url="https://deepmind.google/blog/rss.xml",
        publisher_id="google-deepmind",
        publisher_name="Google DeepMind",
        publisher_home_url="https://deepmind.google/",
        category="ArtificialIntelligence",
    ),
    FeedSource(
        url="https://www.aboutamazon.com/news/feed",
        publisher_id="amazon-news",
        publisher_name="Amazon News",
        publisher_home_url="https://www.aboutamazon.com/news/",
        category="Business",
    ),
    FeedSource(
        url="https://news.samsung.com/global/feed",
        publisher_id="samsung-news",
        publisher_name="Samsung Newsroom",
        publisher_home_url="https://news.samsung.com/global/",
        category="Technology",
    ),
    FeedSource(
        url="https://techcrunch.com/category/layoffs/feed/",
        publisher_id="techcrunch-layoffs",
        publisher_name="TechCrunch Layoffs",
        publisher_home_url="https://techcrunch.com/category/layoffs/",
        category="Layoffs",
    ),
    FeedSource(
        url="https://remoteok.com/remote-jobs.rss",
        publisher_id="remoteok",
        publisher_name="Remote OK",
        publisher_home_url="https://remoteok.com/",
        category="RemoteWork",
        license="MetadataOnly",
    ),
    FeedSource(
        url="https://a16z.com/feed/",
        publisher_id="a16z",
        publisher_name="a16z",
        publisher_home_url="https://a16z.com/",
        category="Startups",
    ),
    FeedSource(
        url="https://www.ycombinator.com/blog/rss/",
        publisher_id="yc-blog",
        publisher_name="Y Combinator",
        publisher_home_url="https://www.ycombinator.com/blog/",
        category="Startups",
    ),
    FeedSource(
        url="https://indianexpress.com/section/entertainment/bollywood/feed/",
        publisher_id="indianexpress-bollywood",
        publisher_name="Indian Express Bollywood",
        publisher_home_url="https://indianexpress.com/section/entertainment/bollywood/",
        category="Bollywood",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.thehindu.com/entertainment/movies/feeder/default.rss",
        publisher_id="the-hindu-cinema",
        publisher_name="The Hindu Cinema",
        publisher_home_url="https://www.thehindu.com/entertainment/movies/",
        category="Bollywood",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://variety.com/feed/",
        publisher_id="variety",
        publisher_name="Variety",
        publisher_home_url="https://variety.com/",
        category="Entertainment",
    ),
    FeedSource(
        url="https://www.hollywoodreporter.com/feed/",
        publisher_id="hollywood-reporter",
        publisher_name="The Hollywood Reporter",
        publisher_home_url="https://www.hollywoodreporter.com/",
        category="Entertainment",
    ),
    FeedSource(
        url="https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml",
        publisher_id="bbc-entertainment",
        publisher_name="BBC Entertainment & Arts",
        publisher_home_url="https://www.bbc.com/news/entertainment_and_arts",
        category="Entertainment",
    ),
    FeedSource(
        url="https://feeds.bbci.co.uk/sport/rss.xml",
        publisher_id="bbc-sport",
        publisher_name="BBC Sport",
        publisher_home_url="https://www.bbc.com/sport",
        category="Sports",
    ),
    FeedSource(
        url="https://www.espn.com/espn/rss/news",
        publisher_id="espn-top",
        publisher_name="ESPN Top Headlines",
        publisher_home_url="https://www.espn.com/",
        category="Sports",
    ),
    FeedSource(
        url="https://www.thehindu.com/sport/feeder/default.rss",
        publisher_id="the-hindu-sport",
        publisher_name="The Hindu Sport",
        publisher_home_url="https://www.thehindu.com/sport/",
        category="Sports",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.livemint.com/rss/markets",
        publisher_id="mint-markets",
        publisher_name="Mint Markets",
        publisher_home_url="https://www.livemint.com/market",
        category="Finance",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.moneycontrol.com/rss/latestnews.xml",
        publisher_id="moneycontrol",
        publisher_name="Moneycontrol",
        publisher_home_url="https://www.moneycontrol.com/",
        category="Finance",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.thehindu.com/news/national/feeder/default.rss",
        publisher_id="the-hindu-national",
        publisher_name="The Hindu National",
        publisher_home_url="https://www.thehindu.com/news/national/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://indianexpress.com/section/india/feed/",
        publisher_id="indianexpress-india",
        publisher_name="Indian Express India",
        publisher_home_url="https://indianexpress.com/section/india/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.downtoearth.org.in/rss/agriculture",
        publisher_id="down-to-earth-agri",
        publisher_name="Down To Earth Agriculture",
        publisher_home_url="https://www.downtoearth.org.in/agriculture",
        category="Agriculture",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.mygov.in/rss/",
        publisher_id="mygov",
        publisher_name="MyGov India",
        publisher_home_url="https://www.mygov.in/",
        category="GovernmentSchemes",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://feeds.bbci.co.uk/news/science_and_environment/rss.xml",
        publisher_id="bbc-science",
        publisher_name="BBC Science & Environment",
        publisher_home_url="https://www.bbc.com/news/science_and_environment",
        category="Science",
    ),
    FeedSource(
        url="https://www.nasa.gov/rss/dyn/breaking_news.rss",
        publisher_id="nasa-breaking",
        publisher_name="NASA Breaking News",
        publisher_home_url="https://www.nasa.gov/",
        category="Space",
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
    return to_sixty_words(text)


def _strip_html(value: str) -> str:
    return re.sub(r"<[^>]+>", " ", value or "").strip()


def _published_ms(entry) -> int:
    if hasattr(entry, "published_parsed") and entry.published_parsed:
        return int(time.mktime(entry.published_parsed) * 1000)
    return int(time.time() * 1000)


def _normalize_image_url(url: str, base_url: Optional[str] = None) -> Optional[str]:
    if not url or url.startswith("data:"):
        return None
    cleaned = url.strip()
    if base_url and cleaned.startswith("/"):
        cleaned = urljoin(base_url, cleaned)
    if cleaned.startswith("http://"):
        cleaned = "https://" + cleaned[7:]
    if not cleaned.startswith("https://"):
        return None
    return cleaned


def _first_img_in_html(html: str, base_url: Optional[str]) -> Optional[str]:
    match = IMG_SRC_RE.search(html or "")
    if not match:
        return None
    return _normalize_image_url(match.group(1), base_url)


def _image_url(entry) -> Optional[str]:
    base_url = getattr(entry, "link", None)
    if getattr(entry, "media_thumbnail", None):
        for thumb in entry.media_thumbnail:
            url = _normalize_image_url(thumb.get("url", ""), base_url)
            if url:
                return url
    if getattr(entry, "media_content", None):
        for media in entry.media_content:
            url = _normalize_image_url(media.get("url", ""), base_url)
            if url and media.get("medium") != "audio":
                return url
    if getattr(entry, "enclosures", None):
        for enclosure in entry.enclosures:
            enc_type = enclosure.get("type", "")
            if enc_type.startswith("image"):
                url = _normalize_image_url(enclosure.get("href", ""), base_url)
                if url:
                    return url
    if getattr(entry, "links", None):
        for link in entry.links:
            link_type = link.get("type", "")
            if link_type.startswith("image"):
                url = _normalize_image_url(link.get("href", ""), base_url)
                if url:
                    return url
    html_parts: list[str] = []
    if getattr(entry, "content", None):
        for part in entry.content:
            html_parts.append(part.get("value", ""))
    html_parts.extend(
        [
            getattr(entry, "summary", None) or "",
            getattr(entry, "description", None) or "",
        ]
    )
    for html in html_parts:
        url = _first_img_in_html(html, base_url)
        if url:
            return url
    return None


def _fetch_og_image(client: httpx.Client, page_url: str) -> Optional[str]:
    try:
        response = client.get(
            page_url,
            headers={"User-Agent": OG_USER_AGENT, "Accept": "text/html,application/xhtml+xml"},
            timeout=12.0,
        )
        response.raise_for_status()
        html = response.text[:200_000]
    except Exception:
        return None

    for pattern in (OG_IMAGE_RE, TWITTER_IMAGE_RE):
        match = pattern.search(html)
        if match:
            raw = next(group for group in match.groups() if group)
            url = _normalize_image_url(raw, page_url)
            if url:
                return url

    # WordPress / JSON-LD fallbacks
    for pattern in (
        re.compile(r'"og:image"\s*:\s*"([^"]+)"', re.IGNORECASE),
        re.compile(r'"image"\s*:\s*"([^"]+)"', re.IGNORECASE),
        re.compile(r'"url"\s*:\s*"(https://[^"]+\.(?:jpg|jpeg|png|webp)[^"]*)"', re.IGNORECASE),
    ):
        match = pattern.search(html)
        if match:
            url = _normalize_image_url(match.group(1), page_url)
            if url:
                return url
    return None


def resolve_article_image_url(
    session: Session,
    client: httpx.Client,
    article: ArticleRow,
) -> Optional[str]:
    if article.image_url:
        return article.image_url
    if article.license == "MetadataOnly":
        return None
    og_url = _fetch_og_image(client, article.original_url)
    if og_url:
        article.image_url = og_url
        session.commit()
    return og_url


def backfill_missing_images(
    session: Session,
    client: Optional[httpx.Client] = None,
    limit: int = OG_BACKFILL_LIMIT,
) -> int:
    own_client = client is None
    http = client or httpx.Client(timeout=30.0, follow_redirects=True)
    updated = 0
    try:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.image_url.is_(None))
            .filter(ArticleRow.license == "LicensedSummary")
            .order_by(desc(ArticleRow.published_at_epoch_millis))
            .limit(limit)
            .all()
        )
        for row in rows:
            og_url = _fetch_og_image(http, row.original_url)
            if og_url:
                row.image_url = og_url
                updated += 1
        if updated:
            session.commit()
    finally:
        if own_client:
            http.close()
    return updated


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
        summary = ""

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
        language=source.language,
        region=source.region,
    )


def backfill_weak_summaries(
    session: Session,
    client: Optional[httpx.Client] = None,
    limit: int = SUMMARY_BACKFILL_LIMIT,
) -> int:
    own_client = client is None
    http = client or httpx.Client(timeout=30.0, follow_redirects=True)
    updated = 0
    try:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.license == "LicensedSummary")
            .order_by(desc(ArticleRow.published_at_epoch_millis))
            .limit(limit * 3)
            .all()
        )
        for row in rows:
            if updated >= limit:
                break
            if not is_weak_summary(row.summary, row.license):
                continue
            enriched = enrich_licensed_summary(
                http,
                row.headline,
                row.original_url,
                row.summary,
            )
            if enriched and enriched != row.summary:
                row.summary = enriched
                row.reading_time_minutes = _reading_time_minutes(enriched or row.headline)
                updated += 1
        if updated:
            session.commit()
    finally:
        if own_client:
            http.close()
    return updated


def ingest_all_feeds(session: Session) -> int:
    import logging

    from ingest_status import INGEST_STATUS

    logger = logging.getLogger("trusted_news.ingest")
    client = httpx.Client(timeout=30.0, follow_redirects=True)
    inserted = 0
    feeds_ok = 0
    feeds_failed = 0
    deduped: dict[str, ArticleRow] = {}
    og_fetches_remaining = OG_FETCH_BUDGET
    summary_enrich_remaining = SUMMARY_ENRICH_BUDGET
    try:
        for source in FEED_SOURCES:
            try:
                response = client.get(source.url)
                response.raise_for_status()
                parsed = feedparser.parse(response.content)
                feeds_ok += 1
            except Exception as exc:
                feeds_failed += 1
                logger.warning("Feed failed %s (%s): %s", source.publisher_name, source.url, exc)
                continue

            for entry in parsed.entries[:30]:
                article = _entry_to_article(source, entry)
                if article is None:
                    continue
                if (
                    not article.image_url
                    and source.license == "LicensedSummary"
                    and og_fetches_remaining > 0
                ):
                    og_url = _fetch_og_image(client, article.original_url)
                    og_fetches_remaining -= 1
                    if og_url:
                        article.image_url = og_url
                if (
                    source.license == "LicensedSummary"
                    and summary_enrich_remaining > 0
                    and is_weak_summary(article.summary, article.license)
                ):
                    enriched_summary = enrich_licensed_summary(
                        client,
                        article.headline,
                        article.original_url,
                        article.summary,
                    )
                    summary_enrich_remaining -= 1
                    if enriched_summary:
                        article.summary = enriched_summary
                        article.reading_time_minutes = _reading_time_minutes(
                            enriched_summary or article.headline
                        )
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
                if article.license == "MetadataOnly":
                    existing.summary = ""
                else:
                    existing.summary = article.summary
                existing.published_at_epoch_millis = article.published_at_epoch_millis
                if article.image_url:
                    existing.image_url = article.image_url
                elif (
                    existing.image_url is None
                    and article.license == "LicensedSummary"
                    and og_fetches_remaining > 0
                ):
                    og_url = _fetch_og_image(client, article.original_url)
                    og_fetches_remaining -= 1
                    if og_url:
                        existing.image_url = og_url
                existing.category = article.category
                existing.license = article.license

        session.commit()
        backfill_missing_images(session, client)
        backfill_weak_summaries(session, client)
        _prune_stale_articles(session)
        INGEST_STATUS.last_success_epoch_ms = int(time.time() * 1000)
        INGEST_STATUS.last_inserted = inserted
        INGEST_STATUS.last_feeds_ok = feeds_ok
        INGEST_STATUS.last_feeds_failed = feeds_failed
        INGEST_STATUS.last_error = None
        logger.info(
            "Ingest complete: inserted=%s feeds_ok=%s feeds_failed=%s articles=%s",
            inserted,
            feeds_ok,
            feeds_failed,
            len(deduped),
        )
    except Exception as exc:
        INGEST_STATUS.last_error = str(exc)
        INGEST_STATUS.last_feeds_ok = feeds_ok
        INGEST_STATUS.last_feeds_failed = feeds_failed
        logger.exception("Ingest failed")
        raise
    finally:
        client.close()
    return inserted


def _prune_stale_articles(session: Session, days: int = 45) -> None:
    cutoff_ms = int((time.time() - days * 24 * 60 * 60) * 1000)
    session.query(ArticleRow).filter(ArticleRow.published_at_epoch_millis < cutoff_ms).delete()
    session.commit()
