import hashlib
import os
import re
import time
from dataclasses import dataclass
from datetime import datetime, timezone
from email.utils import parsedate_to_datetime
from typing import Optional
from urllib.parse import parse_qs, urlencode, urljoin, urlparse, urlunparse

import feedparser
import httpx
from sqlalchemy import desc
from sqlalchemy.orm import Session

from ingest_status import record_ingest_result
from models import ArticleRow
from api_usage import log_api_usage
from dedup import canonicalize_url, is_duplicate_headline, normalize_headline
from image_resolver import fetch_best_image, fetch_page_media
from video_processor import promote_gif_media
from publish_service import publish_raw_articles, save_raw_article
from source_service import (
    get_api_key,
    get_enabled_rss_feeds,
    is_api_provider_enabled,
    record_source_error,
    record_source_success,
    sync_sources_from_config,
)
from summarize import (
    clean_news_text,
    enrich_licensed_summary,
    is_short_summary,
    to_sixty_words,
)
from content_language import detect_content_language

WORD_RE = re.compile(r"\w+")
OG_FETCH_BUDGET = 120
OG_BACKFILL_LIMIT = 200
SUMMARY_ENRICH_BUDGET = 100
SUMMARY_BACKFILL_LIMIT = 100
OG_USER_AGENT = "EyeNewzBot/1.0 (+https://eyenewz.com)"
# Some publishers (e.g. ANI) reject bare python-httpx UAs; keep bot identity visible.
RSS_USER_AGENT = "Mozilla/5.0 (compatible; EyeNewzBot/1.0; +https://eyenewz.com)"
RSS_FETCH_HEADERS = {
    "User-Agent": RSS_USER_AGENT,
    "Accept": "application/rss+xml, application/xml, text/xml, */*",
}
IMG_SRC_RE = re.compile(r"""<img[^>]+src=["']([^"']+)["']""", re.IGNORECASE)
VIDEO_SRC_RE = re.compile(
    r"""<(?:video|source)[^>]+src=["']([^"']+)["']""", re.IGNORECASE
)
YOUTUBE_RE = re.compile(
    r"(?:youtube\.com/(?:watch\?v=|embed/|shorts/)|youtu\.be/)([A-Za-z0-9_-]{6,})",
    re.IGNORECASE,
)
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


@dataclass(frozen=True)
class ApiProvider:
    name: str
    env_key: str
    label: str


API_PROVIDERS: dict[str, ApiProvider] = {
    "newsdata": ApiProvider("newsdata", "NEWSDATA_API_KEY", "NewsData.io"),
    "gnews": ApiProvider("gnews", "GNEWS_API_KEY", "GNews"),
    "currents": ApiProvider("currents", "CURRENTS_API_KEY", "Currents"),
    "mediastack": ApiProvider("mediastack", "MEDIASTACK_API_KEY", "Mediastack"),
    "newsapi": ApiProvider("newsapi", "NEWSAPI_API_KEY", "NewsAPI.org"),
}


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
        url="https://indianexpress.com/feed/",
        publisher_id="the-indian-express",
        publisher_name="The Indian Express",
        publisher_home_url="https://indianexpress.com/",
        category="WorldNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://indianexpress.com/section/cities/feed/",
        publisher_id="indianexpress-cities",
        publisher_name="Indian Express Cities",
        publisher_home_url="https://indianexpress.com/section/cities/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://indianexpress.com/section/political-pulse/feed/",
        publisher_id="indianexpress-political-pulse",
        publisher_name="Indian Express Political Pulse",
        publisher_home_url="https://indianexpress.com/section/political-pulse/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.freepressjournal.in/stories.rss",
        publisher_id="free-press-journal",
        publisher_name="Free Press Journal",
        publisher_home_url="https://www.freepressjournal.in/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.timesnownews.com/feeds/gns-en-latest.xml",
        publisher_id="times-now",
        publisher_name="Times Now",
        publisher_home_url="https://www.timesnownews.com/",
        category="WorldNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.timesnownews.com/feeds/gns-en-india.xml",
        publisher_id="times-now-india",
        publisher_name="Times Now India",
        publisher_home_url="https://www.timesnownews.com/india",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://aninews.in/rss/feed/category/national.xml",
        publisher_id="ani-national",
        publisher_name="ANI",
        publisher_home_url="https://www.aninews.in/",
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
    # --- Current affairs / exam / education ---
    FeedSource(
        url="https://pib.gov.in/RssMain.aspx?ModId=6&Lang=1&Regid=3",
        publisher_id="pib-india",
        publisher_name="Press Information Bureau",
        publisher_home_url="https://pib.gov.in/",
        category="GovernmentPolicies",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.thehindu.com/news/national/feeder/default.rss",
        publisher_id="hindu-national-ca",
        publisher_name="The Hindu National",
        publisher_home_url="https://www.thehindu.com/news/national/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.thehindu.com/education/feeder/default.rss",
        publisher_id="hindu-education",
        publisher_name="The Hindu Education",
        publisher_home_url="https://www.thehindu.com/education/",
        category="Education",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://indianexpress.com/section/india/feed/",
        publisher_id="indian-express-india-ca",
        publisher_name="Indian Express India",
        publisher_home_url="https://indianexpress.com/section/india/",
        category="WorldNews",
        language="en",
        region="in",
    ),
    # --- Careers / layoffs depth ---
    FeedSource(
        url="https://news.google.com/rss/search?q=layoffs+tech+when:7d&hl=en-IN&gl=IN&ceid=IN:en",
        publisher_id="gnews-layoffs",
        publisher_name="Tech Layoffs Watch",
        publisher_home_url="https://news.google.com/",
        category="Layoffs",
        license="MetadataOnly",
    ),
    FeedSource(
        url="https://news.google.com/rss/search?q=hiring+OR+%22job+openings%22+tech+India+when:7d&hl=en-IN&gl=IN&ceid=IN:en",
        publisher_id="gnews-hiring",
        publisher_name="Tech Hiring Watch",
        publisher_home_url="https://news.google.com/",
        category="Hiring",
        license="MetadataOnly",
    ),
    # --- How-to AI / tools explainers (YouTube channel RSS) ---
    FeedSource(
        url="https://www.youtube.com/feeds/videos.xml?channel_id=UCZHmFgUf5PcYZnX4W9vhN9Q",
        publisher_id="yt-two-minute-papers",
        publisher_name="Two Minute Papers",
        publisher_home_url="https://www.youtube.com/@TwoMinutePapers",
        category="ArtificialIntelligence",
        license="MetadataOnly",
    ),
    FeedSource(
        url="https://www.youtube.com/feeds/videos.xml?channel_id=UCsBjURrPoezykLs9EqgamOA",
        publisher_id="yt-fireship",
        publisher_name="Fireship",
        publisher_home_url="https://www.youtube.com/@Fireship",
        category="DeveloperTools",
        license="MetadataOnly",
    ),
    # --- Curated Reddit discussion briefs (official .rss) ---
    FeedSource(
        url="https://www.reddit.com/r/MachineLearning/top/.rss?t=day",
        publisher_id="reddit-ml",
        publisher_name="Reddit Machine Learning",
        publisher_home_url="https://www.reddit.com/r/MachineLearning/",
        category="MachineLearning",
        license="MetadataOnly",
    ),
    FeedSource(
        url="https://www.reddit.com/r/IndiaSpeaks/hot/.rss",
        publisher_id="reddit-india-speaks",
        publisher_name="Reddit IndiaSpeaks",
        publisher_home_url="https://www.reddit.com/r/IndiaSpeaks/",
        category="DistrictNews",
        license="MetadataOnly",
        region="in",
    ),
]


def _enabled_providers() -> set[str]:
    raw = os.getenv("ENABLED_NEWS_PROVIDERS", "rss")
    providers = {part.strip().lower() for part in raw.split(",") if part.strip()}
    return providers or {"rss"}


def _provider_target_articles() -> int:
    return max(10, min(500, int(os.getenv("NEWS_PROVIDER_TARGET_ARTICLES", "150"))))


def _provider_request_limit() -> int:
    return max(1, min(20, int(os.getenv("NEWS_PROVIDER_REQUEST_LIMIT", "4"))))


def _rss_entries_per_source() -> int:
    return max(5, min(50, int(os.getenv("RSS_ENTRIES_PER_SOURCE", "15"))))


def _country() -> str:
    return os.getenv("NEWS_PROVIDER_COUNTRY", "in").strip().lower() or "in"


def _language() -> str:
    return os.getenv("NEWS_PROVIDER_LANGUAGE", "en").strip().lower() or "en"


def _provider_key(session: Session, provider: ApiProvider) -> Optional[str]:
    return get_api_key(session, provider.name)


def _provider_home_url(url: str) -> str:
    parsed = urlparse(url)
    if not parsed.scheme or not parsed.netloc:
        return ""
    return f"{parsed.scheme}://{parsed.netloc}/"


def _publisher_id(name: str, fallback: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "-", (name or fallback).lower()).strip("-")
    return slug[:60] or fallback


def _parse_epoch_ms(value: Optional[str]) -> int:
    if not value:
        return int(time.time() * 1000)
    try:
        cleaned = value.strip()
        if cleaned.endswith("Z"):
            cleaned = cleaned[:-1] + "+00:00"
        parsed = datetime.fromisoformat(cleaned)
        if parsed.tzinfo is None:
            parsed = parsed.replace(tzinfo=timezone.utc)
        return int(parsed.timestamp() * 1000)
    except Exception:
        try:
            return int(parsedate_to_datetime(value).timestamp() * 1000)
        except Exception:
            return int(time.time() * 1000)


def _category_from_text(value: object) -> str:
    if isinstance(value, list) and value:
        value = value[0]
    normalized = str(value or "").strip().lower()
    mapping = {
        "ai": "ArtificialIntelligence",
        "artificial intelligence": "ArtificialIntelligence",
        "technology": "Technology",
        "tech": "Technology",
        "business": "Business",
        "finance": "Finance",
        "sports": "Sports",
        "entertainment": "Entertainment",
        "science": "Science",
        "health": "Healthcare",
        "healthcare": "Healthcare",
        "education": "Education",
        "politics": "GovernmentPolicies",
        "general": "DistrictNews",
        "world": "WorldNews",
        "nation": "DistrictNews",
        "national": "DistrictNews",
    }
    return mapping.get(normalized, "DistrictNews")


def _api_article(
    *,
    url: str,
    title: str,
    summary: str,
    publisher_name: str,
    provider_name: str,
    published_at: Optional[str],
    category: object = None,
    image_url: Optional[str] = None,
    video_url: Optional[str] = None,
    language: Optional[str] = None,
    region: Optional[str] = None,
    publisher_home_url: Optional[str] = None,
) -> Optional[ArticleRow]:
    if not url or not title:
        return None
    clean_url = url.strip()
    clean_title = _strip_html(title).strip()
    if not clean_url.startswith(("http://", "https://")) or not clean_title:
        return None

    clean_summary = _to_sixty_words(_strip_html(summary or ""))
    declared_language = language or _language()
    resolved_language = detect_content_language(
        f"{clean_title} {clean_summary}",
        declared_language,
    )
    if declared_language == "en" and resolved_language != "en":
        return None
    source_name = (publisher_name or provider_name).strip() or provider_name
    home_url = publisher_home_url or _provider_home_url(clean_url)
    article = ArticleRow(
        id=_article_id(clean_url),
        headline=clean_title,
        summary=clean_summary,
        original_url=clean_url,
        publisher_id=_publisher_id(source_name, provider_name.lower()),
        publisher_name=source_name,
        publisher_home_url=home_url,
        published_at_epoch_millis=_parse_epoch_ms(published_at),
        category=_category_from_text(category),
        reading_time_minutes=_reading_time_minutes(clean_summary or clean_title),
        image_url=_normalize_image_url(image_url or "", clean_url),
        video_url=_normalize_media_url(video_url or "", clean_url),
        license="LicensedSummary",
        language=resolved_language,
        region=region or _country(),
    )
    if video_url:
        article.video_url = video_url
        article.video_mime_type = "video/mp4"
        article.media_type = "video"
        article.poster_url = article.image_url
    promote_gif_media(article)
    return article


def _fetch_newsdata(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    next_page: Optional[str] = None
    for _ in range(request_limit):
        params = {
            "apikey": api_key,
            "language": _language(),
            "country": _country(),
            # NewsData free tier rejects size > 10.
            "size": min(10, max(1, limit)),
        }
        if next_page:
            params["page"] = next_page
        response = client.get("https://newsdata.io/api/1/latest", params=params)
        response.raise_for_status()
        payload = response.json()
        for item in payload.get("results") or []:
            article = _api_article(
                url=item.get("link") or "",
                title=item.get("title") or "",
                summary=item.get("description") or item.get("content") or "",
                publisher_name=item.get("source_name")
                or item.get("source_id")
                or "NewsData.io",
                publisher_home_url=item.get("source_url"),
                provider_name="NewsData.io",
                published_at=item.get("pubDate"),
                category=item.get("category"),
                image_url=item.get("image_url"),
                video_url=item.get("video_url"),
                language=item.get("language") or _language(),
                region=_country(),
            )
            if article:
                articles.append(article)
        next_page = payload.get("nextPage")
        if not next_page or len(articles) >= limit:
            break
    return articles[:limit]


def _fetch_currents(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    page = 1
    for _ in range(request_limit):
        response = client.get(
            "https://api.currentsapi.services/v1/latest-news",
            headers={"Authorization": api_key},
            params={
                "language": _language(),
                "country": _country(),
                # Currents free tier rejects page_size > 20.
                "page_size": min(20, max(1, limit)),
                "page": page,
            },
        )
        response.raise_for_status()
        payload = response.json()
        batch = payload.get("news") or []
        for item in batch:
            article = _api_article(
                url=item.get("url") or "",
                title=item.get("title") or "",
                summary=item.get("description") or "",
                publisher_name=item.get("author") or "Currents",
                provider_name="Currents",
                published_at=item.get("published"),
                category=item.get("category"),
                image_url=item.get("image"),
                language=_language(),
                region=_country(),
            )
            if article:
                articles.append(article)
        if not batch or len(articles) >= limit:
            break
        page += 1
    return articles[:limit]


def _fetch_gnews(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    # Free tier rate-limits pagination hard; fetch a single page only.
    _ = request_limit
    response = client.get(
        "https://gnews.io/api/v4/top-headlines",
        params={
            "apikey": api_key,
            "lang": _language(),
            "country": _country(),
            "max": min(10, max(1, limit)),
            "page": 1,
        },
    )
    response.raise_for_status()
    payload = response.json()
    for item in payload.get("articles") or []:
        source = item.get("source") or {}
        article = _api_article(
            url=item.get("url") or "",
            title=item.get("title") or "",
            summary=item.get("description") or item.get("content") or "",
            publisher_name=source.get("name") or "GNews",
            publisher_home_url=source.get("url"),
            provider_name="GNews",
            published_at=item.get("publishedAt"),
            category="DistrictNews",
            image_url=item.get("image"),
            language=_language(),
            region=_country(),
        )
        if article:
            articles.append(article)
    return articles[:limit]


def _fetch_mediastack(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    offset = 0
    page_size = min(100, limit)
    for _ in range(request_limit):
        response = client.get(
            "https://api.mediastack.com/v1/news",
            params={
                "access_key": api_key,
                "languages": _language(),
                "countries": _country(),
                "limit": page_size,
                "offset": offset,
            },
        )
        response.raise_for_status()
        payload = response.json()
        batch = payload.get("data") or []
        for item in batch:
            article = _api_article(
                url=item.get("url") or "",
                title=item.get("title") or "",
                summary=item.get("description") or "",
                publisher_name=item.get("source") or "Mediastack",
                provider_name="Mediastack",
                published_at=item.get("published_at"),
                category=item.get("category"),
                image_url=item.get("image"),
                language=item.get("language") or _language(),
                region=item.get("country") or _country(),
            )
            if article:
                articles.append(article)
        if not batch or len(articles) >= limit:
            break
        offset += page_size
    return articles[:limit]


def _fetch_newsapi(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    page = 1
    for _ in range(request_limit):
        response = client.get(
            "https://newsapi.org/v2/top-headlines",
            params={
                "apiKey": api_key,
                "country": _country(),
                "pageSize": min(100, limit),
                "page": page,
            },
        )
        response.raise_for_status()
        payload = response.json()
        batch = payload.get("articles") or []
        for item in batch:
            source = item.get("source") or {}
            article = _api_article(
                url=item.get("url") or "",
                title=item.get("title") or "",
                summary=item.get("description") or item.get("content") or "",
                publisher_name=source.get("name") or "NewsAPI.org",
                provider_name="NewsAPI.org",
                published_at=item.get("publishedAt"),
                category="DistrictNews",
                image_url=item.get("urlToImage"),
                language=_language(),
                region=_country(),
            )
            if article:
                articles.append(article)
        if not batch or len(articles) >= limit:
            break
        page += 1
    return articles[:limit]


PROVIDER_FETCHERS = {
    "newsdata": _fetch_newsdata,
    "currents": _fetch_currents,
    "gnews": _fetch_gnews,
    "mediastack": _fetch_mediastack,
    "newsapi": _fetch_newsapi,
}


def _article_id(url: str) -> str:
    return hashlib.sha256(canonicalize_url(url).encode("utf-8")).hexdigest()[:32]


def _normalize_headline(headline: str) -> str:
    return normalize_headline(headline)


def _reading_time_minutes(text: str) -> int:
    words = len(WORD_RE.findall(text))
    return max(1, min(10, round(words / 200) or 1))


def _to_sixty_words(text: str) -> str:
    return to_sixty_words(text)


def _strip_html(value: str) -> str:
    return clean_news_text(value)


def _published_ms(entry) -> int:
    if hasattr(entry, "published_parsed") and entry.published_parsed:
        return int(time.mktime(entry.published_parsed) * 1000)
    return int(time.time() * 1000)


def _upgrade_image_url(url: str) -> str:
    """Prefer full-size hero images over common thumbnail/resized CDN variants."""
    from image_resolver import upgrade_image_url as shared_upgrade

    upgraded = shared_upgrade(url)

    parsed = urlparse(upgraded)
    if not parsed.query:
        return upgraded

    params = parse_qs(parsed.query, keep_blank_values=True)
    for key in list(params.keys()):
        lowered = key.lower()
        if lowered not in {"w", "width", "h", "height", "resize", "size", "fit"}:
            continue
        raw_value = params[key][0] if params[key] else ""
        digits = re.sub(r"[^0-9]", "", raw_value.split(",")[0] or "")
        if not digits or int(digits) <= 720:
            del params[key]
    query = urlencode(params, doseq=True)
    return urlunparse(parsed._replace(query=query))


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
    return _upgrade_image_url(cleaned)


def _first_img_in_html(html: str, base_url: Optional[str]) -> Optional[str]:
    match = IMG_SRC_RE.search(html or "")
    if not match:
        return None
    return _normalize_image_url(match.group(1), base_url)


def _normalize_media_url(url: str, base_url: Optional[str] = None) -> Optional[str]:
    return _normalize_image_url(url, base_url)


def _is_direct_video_url(url: str) -> bool:
    lowered = url.lower().split("?", 1)[0]
    return (
        lowered.endswith((".mp4", ".webm", ".mov", ".m3u8")) or ".m3u8" in url.lower()
    )


def _youtube_watch_url(html: str) -> Optional[str]:
    match = YOUTUBE_RE.search(html or "")
    if not match:
        return None
    return f"https://www.youtube.com/watch?v={match.group(1)}"


def _video_url(entry) -> tuple[Optional[str], Optional[str]]:
    """Extract video URL and mime type from RSS entry."""
    base_url = getattr(entry, "link", None)
    if getattr(entry, "media_content", None):
        for media in entry.media_content:
            media_type = str(media.get("type") or media.get("medium") or "")
            if media_type.startswith("video/") or media.get("medium") == "video":
                url = _normalize_image_url(media.get("url", ""), base_url)
                if url:
                    return url, media_type if "/" in media_type else "video/mp4"
    if getattr(entry, "enclosures", None):
        for enclosure in entry.enclosures:
            enc_type = enclosure.get("type", "")
            if enc_type.startswith("video"):
                url = _normalize_image_url(enclosure.get("href", ""), base_url)
                if url:
                    return url, enc_type or "video/mp4"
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
        match = VIDEO_SRC_RE.search(html)
        if match:
            url = _normalize_media_url(match.group(1), base_url)
            if url and _is_direct_video_url(url):
                return url, "video/mp4"
        youtube = _youtube_watch_url(html)
        if youtube:
            return youtube, "video/youtube"
    return None, None


def _apply_media_fields(article: ArticleRow, entry) -> None:
    video_url, video_mime = _video_url(entry)
    if video_url:
        article.video_url = video_url
        article.video_mime_type = video_mime
        article.media_type = "video"
        if not article.poster_url:
            article.poster_url = article.image_url or article.thumbnail_url


def _image_url(entry) -> Optional[str]:
    base_url = getattr(entry, "link", None)
    if getattr(entry, "media_content", None):
        best_url: Optional[str] = None
        best_pixels = 0
        for media in entry.media_content:
            if media.get("medium") == "audio":
                continue
            url = _normalize_image_url(media.get("url", ""), base_url)
            if not url:
                continue
            width = int(media.get("width") or 0)
            height = int(media.get("height") or 0)
            pixels = width * height
            if pixels > best_pixels:
                best_pixels = pixels
                best_url = url
            elif best_url is None:
                best_url = url
        if best_url:
            return best_url
    if getattr(entry, "media_thumbnail", None):
        for thumb in entry.media_thumbnail:
            url = _normalize_image_url(thumb.get("url", ""), base_url)
            if url:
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
    return fetch_best_image(client, page_url)


def _image_url_fetchable(
    client: httpx.Client,
    url: str,
    *,
    referer: Optional[str] = None,
    min_bytes: int = 8000,
) -> bool:
    """True when the URL returns a real image payload (not a tracker/logo)."""
    from image_resolver import IMAGE_FETCH_USER_AGENTS, is_generic_publisher_image_url

    if not url or is_generic_publisher_image_url(url):
        return False
    for user_agent in IMAGE_FETCH_USER_AGENTS:
        try:
            response = client.get(
                url,
                headers={
                    "User-Agent": user_agent,
                    "Accept": "image/avif,image/webp,image/apng,image/*,*/*;q=0.8",
                    "Referer": referer or "https://www.google.com/",
                    "Accept-Language": "en-US,en;q=0.9",
                },
                timeout=12.0,
            )
            if response.status_code in (401, 403):
                continue
            response.raise_for_status()
            content_type = (response.headers.get("content-type") or "").lower()
            if not content_type.startswith("image/"):
                return False
            if "icon" in content_type:
                return False
            if len(response.content) < min_bytes:
                return False
            return True
        except Exception:
            continue
    return False


def resolve_article_image_url(
    session: Session,
    client: httpx.Client,
    article: ArticleRow,
) -> Optional[str]:
    from image_resolver import fetch_page_media, is_generic_publisher_image_url

    current = (article.image_url or "").strip() or None
    if current and not is_generic_publisher_image_url(current):
        upgraded = _upgrade_image_url(current)
        if upgraded != article.image_url:
            article.image_url = upgraded
            current = upgraded
            session.commit()
        # Only trust the URL if it is actually fetchable (IE CDN etc.).
        if _image_url_fetchable(
            client, current, referer=article.original_url
        ):
            return article.image_url
        # Stored URL looks real but is blocked/dead — fall through to page scrape.

    # Clear generic publisher defaults so we can replace with a real story photo.
    if current and is_generic_publisher_image_url(current):
        article.image_url = None
        if article.thumbnail_url and is_generic_publisher_image_url(article.thumbnail_url):
            article.thumbnail_url = None
        if article.poster_url and is_generic_publisher_image_url(article.poster_url):
            article.poster_url = None
        session.commit()

    if article.license == "MetadataOnly":
        return None

    media = fetch_page_media(client, article.original_url)
    changed = False
    if media.video_url and not article.video_url:
        article.video_url = media.video_url
        article.media_type = "video"
        changed = True
    chosen_image: Optional[str] = None
    for candidate in media.image_urls:
        if _image_url_fetchable(client, candidate, referer=article.original_url):
            chosen_image = candidate
            break
    if chosen_image:
        article.image_url = chosen_image
        if not article.thumbnail_url or is_generic_publisher_image_url(
            article.thumbnail_url or ""
        ):
            article.thumbnail_url = chosen_image
        if not article.poster_url or is_generic_publisher_image_url(
            article.poster_url or ""
        ):
            article.poster_url = media.poster_url or chosen_image
        changed = True
    elif media.image_urls and not article.image_url:
        # Keep best-effort URL even if validation failed (offline CDN edge cases).
        article.image_url = media.image_urls[0]
        if not article.thumbnail_url:
            article.thumbnail_url = media.image_urls[0]
        if not article.poster_url:
            article.poster_url = media.poster_url or media.image_urls[0]
        changed = True
    if changed:
        session.commit()
        return article.image_url
    return article.image_url if article.image_url else None


def backfill_missing_images(
    session: Session,
    client: Optional[httpx.Client] = None,
    limit: int = OG_BACKFILL_LIMIT,
) -> int:
    from image_resolver import is_generic_publisher_image_url

    own_client = client is None
    http = client or httpx.Client(timeout=30.0, follow_redirects=True)
    updated = 0
    try:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.license == "LicensedSummary")
            .order_by(desc(ArticleRow.published_at_epoch_millis))
            .limit(max(limit * 3, limit))
            .all()
        )
        for row in rows:
            if updated >= limit:
                break
            needs = not row.image_url or is_generic_publisher_image_url(row.image_url)
            if not needs:
                continue
            before = row.image_url
            resolved = resolve_article_image_url(session, http, row)
            if resolved and resolved != before:
                updated += 1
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
        getattr(entry, "summary", None) or getattr(entry, "description", None) or ""
    )
    summary = _to_sixty_words(_strip_html(raw_summary))
    if source.license == "MetadataOnly":
        summary = ""

    headline = title.strip()
    resolved_language = detect_content_language(
        f"{headline} {summary}",
        source.language,
    )
    # English-configured feeds occasionally include ES/other locales (NASA, etc.).
    if source.language == "en" and resolved_language != "en":
        return None

    article = ArticleRow(
        id=_article_id(link),
        headline=headline,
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
        language=resolved_language,
        region=source.region,
    )
    _apply_media_fields(article, entry)
    promote_gif_media(article)
    if article.image_url and not article.thumbnail_url:
        article.thumbnail_url = article.image_url
    return article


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
            if not is_short_summary(row.summary, row.license):
                continue
            enriched = enrich_licensed_summary(
                http,
                row.headline,
                row.original_url,
                row.summary,
            )
            if enriched and enriched != row.summary:
                row.summary = enriched
                row.reading_time_minutes = _reading_time_minutes(
                    enriched or row.headline
                )
                updated += 1
        if updated:
            session.commit()
    finally:
        if own_client:
            http.close()
    return updated


def ingest_all_feeds(session: Session) -> int:
    import logging

    logger = logging.getLogger("trusted_news.ingest")
    sync_sources_from_config(session)
    client = httpx.Client(
        timeout=30.0,
        follow_redirects=True,
        headers=RSS_FETCH_HEADERS,
    )
    published = 0
    feeds_ok = 0
    feeds_failed = 0
    deduped: dict[str, ArticleRow] = {}
    og_fetches_remaining = OG_FETCH_BUDGET
    summary_enrich_remaining = SUMMARY_ENRICH_BUDGET
    articles_fetched = 0
    duplicates_removed = 0
    provider_fetch_counts: dict[str, int] = {}
    try:
        enabled = _enabled_providers()
        provider_target = _provider_target_articles()
        provider_request_limit = _provider_request_limit()
        rss_entry_limit = _rss_entries_per_source()
        api_provider_names = sorted(enabled - {"rss"})
        configured_api_providers = [
            name
            for name in api_provider_names
            if API_PROVIDERS.get(name) and _provider_key(session, API_PROVIDERS[name])
        ]
        per_api_article_limit = max(
            20,
            provider_target // max(len(configured_api_providers), 1),
        )
        logger.info(
            "Enabled news providers: %s target_articles=%s request_limit=%s "
            "rss_entries=%s api_providers=%s per_api_limit=%s",
            ",".join(sorted(enabled)),
            provider_target,
            provider_request_limit,
            rss_entry_limit,
            ",".join(configured_api_providers) or "none",
            per_api_article_limit,
        )

        def collect_article(article: ArticleRow, *, source_id: str) -> None:
            nonlocal og_fetches_remaining, summary_enrich_remaining
            nonlocal articles_fetched, duplicates_removed
            article.source_id = source_id
            articles_fetched += 1
            provider = (
                "rss" if source_id.startswith("rss:") else source_id.split(":", 1)[1]
            )
            provider_fetch_counts[provider] = provider_fetch_counts.get(provider, 0) + 1
            if is_duplicate_headline(
                article.headline, [row.headline for row in deduped.values()]
            ):
                duplicates_removed += 1
                return
            if article.license == "LicensedSummary" and og_fetches_remaining > 0:
                needs_image = not article.image_url
                if article.image_url and not _image_url_fetchable(
                    client,
                    article.image_url,
                    referer=article.original_url,
                ):
                    needs_image = True
                if needs_image:
                    media = fetch_page_media(client, article.original_url)
                    og_fetches_remaining -= 1
                    if media.video_url:
                        article.video_url = media.video_url
                        article.media_type = "video"
                    chosen = None
                    for candidate in media.image_urls:
                        if _image_url_fetchable(
                            client, candidate, referer=article.original_url
                        ):
                            chosen = candidate
                            break
                    if chosen:
                        article.image_url = chosen
                        if not article.thumbnail_url:
                            article.thumbnail_url = chosen
                        if not article.poster_url:
                            article.poster_url = media.poster_url or chosen
                    elif media.image_urls and not article.image_url:
                        article.image_url = media.image_urls[0]
                        if not article.thumbnail_url:
                            article.thumbnail_url = media.image_urls[0]
                        if not article.poster_url:
                            article.poster_url = media.poster_url or media.image_urls[0]
            if (
                article.license == "LicensedSummary"
                and summary_enrich_remaining > 0
                and is_short_summary(article.summary, article.license)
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
            if existing is not None:
                duplicates_removed += 1
            promote_gif_media(article)
            if (
                existing is None
                or article.published_at_epoch_millis
                > existing.published_at_epoch_millis
            ):
                deduped[headline_key] = article

        if "rss" in enabled:
            for source in get_enabled_rss_feeds(session):
                source_id = f"rss:{source.publisher_id}"
                started = time.time()
                try:
                    response = client.get(source.url, headers=RSS_FETCH_HEADERS)
                    response.raise_for_status()
                    parsed = feedparser.parse(response.content)
                    feeds_ok += 1
                    entry_count = 0
                    for entry in parsed.entries[:rss_entry_limit]:
                        article = _entry_to_article(source, entry)
                        if article is not None:
                            collect_article(article, source_id=source_id)
                            entry_count += 1
                    latency = int((time.time() - started) * 1000)
                    log_api_usage(
                        session,
                        source_id=source_id,
                        provider="rss",
                        articles_fetched=entry_count,
                        latency_ms=latency,
                    )
                    record_source_success(session, source_id, entry_count)
                except Exception as exc:
                    feeds_failed += 1
                    latency = int((time.time() - started) * 1000)
                    log_api_usage(
                        session,
                        source_id=source_id,
                        provider="rss",
                        success=False,
                        error_message=str(exc),
                        latency_ms=latency,
                    )
                    record_source_error(session, source_id)
                    logger.warning(
                        "Feed failed %s (%s): %s",
                        source.publisher_name,
                        source.url,
                        exc,
                    )
                    continue

        for provider_name in sorted(enabled - {"rss"}):
            if not is_api_provider_enabled(session, provider_name):
                logger.info("Skipping disabled API provider: %s", provider_name)
                continue
            provider = API_PROVIDERS.get(provider_name)
            fetcher = PROVIDER_FETCHERS.get(provider_name)
            source_id = f"api:{provider_name}"
            if provider is None or fetcher is None:
                feeds_failed += 1
                logger.warning("Unknown news provider configured: %s", provider_name)
                continue
            api_key = _provider_key(session, provider)
            if not api_key:
                feeds_failed += 1
                logger.warning(
                    "News provider %s enabled but %s is missing",
                    provider.label,
                    provider.env_key,
                )
                continue
            started = time.time()
            try:
                provider_articles = fetcher(
                    client, api_key, per_api_article_limit, provider_request_limit
                )
                for article in provider_articles:
                    collect_article(article, source_id=source_id)
                latency = int((time.time() - started) * 1000)
                log_api_usage(
                    session,
                    source_id=source_id,
                    provider=provider_name,
                    articles_fetched=len(provider_articles),
                    latency_ms=latency,
                )
                record_source_success(session, source_id, len(provider_articles))
                feeds_ok += 1
                logger.info(
                    "Provider %s returned %s articles",
                    provider.label,
                    len(provider_articles),
                )
            except Exception as exc:
                feeds_failed += 1
                latency = int((time.time() - started) * 1000)
                log_api_usage(
                    session,
                    source_id=source_id,
                    provider=provider_name,
                    success=False,
                    error_message=str(exc),
                    latency_ms=latency,
                )
                record_source_error(session, source_id)
                logger.warning("Provider %s failed: %s", provider.label, exc)

        for article in deduped.values():
            source_id = article.source_id or f"rss:{article.publisher_id}"
            provider = (
                "rss" if source_id.startswith("rss:") else source_id.split(":", 1)[1]
            )
            save_raw_article(
                session,
                article,
                source_id=source_id,
                provider=provider,
            )
        session.commit()
        publish_result = publish_raw_articles(session, client)
        published = (
            publish_result.get("published", 0)
            if isinstance(publish_result, dict)
            else publish_result
        )
        pending_review = (
            publish_result.get("pending_review", 0)
            if isinstance(publish_result, dict)
            else 0
        )
        backfill_missing_images(session, client)
        backfill_weak_summaries(session, client)
        _prune_stale_articles(session)
        record_ingest_result(
            inserted=published,
            feeds_ok=feeds_ok,
            feeds_failed=feeds_failed,
            error=None,
            success_epoch_ms=int(time.time() * 1000),
            fetched=articles_fetched,
            duplicates_removed=duplicates_removed,
            raw_staged=len(deduped),
            published=published,
            pending_review=pending_review,
            provider_fetch_counts=provider_fetch_counts,
        )
        logger.info(
            "Ingest complete: published=%s raw_staged=%s fetched=%s dup_removed=%s "
            "feeds_ok=%s feeds_failed=%s",
            published,
            len(deduped),
            articles_fetched,
            duplicates_removed,
            feeds_ok,
            feeds_failed,
        )
    except Exception as exc:
        record_ingest_result(
            inserted=0,
            feeds_ok=feeds_ok,
            feeds_failed=feeds_failed,
            error=str(exc),
            success_epoch_ms=int(time.time() * 1000),
            fetched=articles_fetched,
            duplicates_removed=duplicates_removed,
            raw_staged=len(deduped),
            provider_fetch_counts=provider_fetch_counts,
        )
        logger.exception("Ingest failed")
        raise
    finally:
        client.close()
    return published


def _prune_stale_articles(session: Session, days: int = 45) -> None:
    cutoff_ms = int((time.time() - days * 24 * 60 * 60) * 1000)
    session.query(ArticleRow).filter(
        ArticleRow.published_at_epoch_millis < cutoff_ms
    ).delete()
    session.commit()
