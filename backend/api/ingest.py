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
from image_resolver import fetch_best_image, fetch_page_media, is_generic_publisher_image_url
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
from content_language import detect_content_language, normalize_language_code
from provider_cooldown import is_provider_on_cooldown, set_provider_cooldown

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


class ProviderRateLimited(Exception):
    """Raised when an upstream news provider returns HTTP 429 / quota exhaustion."""

    def __init__(self, provider: str, retry_after_seconds: int = 900):
        self.provider = provider
        self.retry_after_seconds = retry_after_seconds
        super().__init__(
            f"Provider {provider} rate limited; cooldown {retry_after_seconds}s"
        )


def _parse_retry_after_seconds(response: httpx.Response) -> int:
    header = (response.headers.get("Retry-After") or "").strip()
    if header.isdigit():
        return max(30, min(3600, int(header)))
    return max(
        60, min(3600, int(os.getenv("PROVIDER_RATE_LIMIT_COOLDOWN_SECONDS", "900")))
    )


def _provider_response_ok(response: httpx.Response, provider: str) -> None:
    """Raise ProviderRateLimited on 429 (and set cooldown); else raise_for_status."""
    if response.status_code == 429:
        retry_after = _parse_retry_after_seconds(response)
        set_provider_cooldown(provider, retry_after)
        raise ProviderRateLimited(provider, retry_after)
    # Some providers return 403/402 with quota wording — treat as soft rate limit.
    if response.status_code in (402, 403):
        body = (response.text or "")[:400].lower()
        if any(
            token in body
            for token in (
                "rate limit",
                "too many requests",
                "quota",
                "limit exceeded",
                "usage limit",
            )
        ):
            retry_after = _parse_retry_after_seconds(response)
            set_provider_cooldown(provider, retry_after)
            raise ProviderRateLimited(provider, retry_after)
    response.raise_for_status()


def _looks_like_rate_limit(exc: BaseException) -> bool:
    if isinstance(exc, ProviderRateLimited):
        return True
    text = str(exc).lower()
    return any(
        token in text
        for token in (
            "429",
            "rate limit",
            "too many requests",
            "quota",
            "limit exceeded",
        )
    )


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
    requires_key: bool = True


API_PROVIDERS: dict[str, ApiProvider] = {
    "newsdata": ApiProvider("newsdata", "NEWSDATA_API_KEY", "NewsData.io"),
    "gnews": ApiProvider("gnews", "GNEWS_API_KEY", "GNews"),
    "currents": ApiProvider("currents", "CURRENTS_API_KEY", "Currents"),
    "mediastack": ApiProvider("mediastack", "MEDIASTACK_API_KEY", "Mediastack"),
    "newsapi": ApiProvider("newsapi", "NEWSAPI_API_KEY", "NewsAPI.org"),
    "thenewsapi": ApiProvider("thenewsapi", "THENEWSAPI_API_KEY", "TheNewsAPI"),
    "guardian": ApiProvider("guardian", "GUARDIAN_API_KEY", "The Guardian"),
    "nyt": ApiProvider("nyt", "NYT_API_KEY", "New York Times"),
    "gdelt": ApiProvider("gdelt", "", "GDELT 2.0", requires_key=False),
    "bingnews": ApiProvider("bingnews", "BING_NEWS_API_KEY", "Bing News Search"),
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
    FeedSource(
        url="https://www.androidauthority.com/feed/",
        publisher_id="android-authority",
        publisher_name="Android Authority",
        publisher_home_url="https://www.androidauthority.com/",
        category="Android",
    ),
    FeedSource(
        url="https://www.gsmarena.com/rss-news-reviews.php3",
        publisher_id="gsmarena-news",
        publisher_name="GSMArena",
        publisher_home_url="https://www.gsmarena.com/",
        category="Technology",
        license="MetadataOnly",
    ),
    FeedSource(
        url="https://www.91mobiles.com/hub/feed/",
        publisher_id="91mobiles-news",
        publisher_name="91mobiles",
        publisher_home_url="https://www.91mobiles.com/",
        category="Technology",
        license="MetadataOnly",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.space.com/feeds/all",
        publisher_id="space-com",
        publisher_name="Space.com",
        publisher_home_url="https://www.space.com/",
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
    # --- Free global publisher RSS ---
    FeedSource(
        url="https://feeds.bbci.co.uk/news/world/rss.xml",
        publisher_id="bbc-world",
        publisher_name="BBC World",
        publisher_home_url="https://www.bbc.com/news/world",
        category="WorldNews",
    ),
    FeedSource(
        url="https://feeds.bbci.co.uk/news/rss.xml",
        publisher_id="bbc-top",
        publisher_name="BBC News",
        publisher_home_url="https://www.bbc.com/news",
        category="WorldNews",
    ),
    FeedSource(
        url="http://rss.cnn.com/rss/edition.rss",
        publisher_id="cnn",
        publisher_name="CNN",
        publisher_home_url="https://www.cnn.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://www.aljazeera.com/xml/rss/all.xml",
        publisher_id="al-jazeera",
        publisher_name="Al Jazeera",
        publisher_home_url="https://www.aljazeera.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114",
        publisher_id="cnbc",
        publisher_name="CNBC",
        publisher_home_url="https://www.cnbc.com/",
        category="Finance",
    ),
    FeedSource(
        url="https://abcnews.go.com/abcnews/topstories",
        publisher_id="abc-news",
        publisher_name="ABC News",
        publisher_home_url="https://abcnews.go.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://moxie.foxnews.com/google-publisher/latest.xml",
        publisher_id="fox-news",
        publisher_name="Fox News",
        publisher_home_url="https://www.foxnews.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://www.euronews.com/rss",
        publisher_id="euronews",
        publisher_name="Euronews",
        publisher_home_url="https://www.euronews.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://news.yahoo.com/rss/topstories",
        publisher_id="yahoo-news",
        publisher_name="Yahoo News",
        publisher_home_url="https://news.yahoo.com/",
        category="WorldNews",
    ),
    # MSN discontinued public RSS; Bing News India RSS is the free Microsoft substitute.
    FeedSource(
        url="https://www.bing.com/news/search?q=India&format=rss",
        publisher_id="msn-news",
        publisher_name="MSN News",
        publisher_home_url="https://www.msn.com/",
        category="WorldNews",
        license="MetadataOnly",
        region="in",
    ),
    FeedSource(
        url="https://rss.dw.com/rdf/rss-en-all",
        publisher_id="dw",
        publisher_name="DW",
        publisher_home_url="https://www.dw.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://www.france24.com/en/rss",
        publisher_id="france24",
        publisher_name="France 24",
        publisher_home_url="https://www.france24.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://www.cgtn.com/subscribe/rss/section/world.xml",
        publisher_id="cgtn",
        publisher_name="CGTN",
        publisher_home_url="https://www.cgtn.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://www3.nhk.or.jp/rss/news/cat0.xml",
        publisher_id="nhk-world",
        publisher_name="NHK World",
        publisher_home_url="https://www3.nhk.or.jp/nhkworld/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://sputnikglobe.com/export/rss2/archive/index.xml",
        publisher_id="sputnik",
        publisher_name="Sputnik",
        publisher_home_url="https://sputnikglobe.com/",
        category="WorldNews",
    ),
    FeedSource(
        url="https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en",
        publisher_id="google-news-india",
        publisher_name="Google News India",
        publisher_home_url="https://news.google.com/",
        category="DistrictNews",
        license="MetadataOnly",
        region="in",
    ),
    # --- Free India / regional RSS ---
    FeedSource(
        url="https://timesofindia.indiatimes.com/rssfeedstopstories.cms",
        publisher_id="times-of-india",
        publisher_name="Times of India",
        publisher_home_url="https://timesofindia.indiatimes.com/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://www.hindustantimes.com/feeds/rss/india-news/rssfeed.xml",
        publisher_id="hindustan-times",
        publisher_name="Hindustan Times",
        publisher_home_url="https://www.hindustantimes.com/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
    FeedSource(
        url="https://feeds.feedburner.com/ndtvnews-top-stories",
        publisher_id="ndtv",
        publisher_name="NDTV",
        publisher_home_url="https://www.ndtv.com/",
        category="DistrictNews",
        language="en",
        region="in",
    ),
]

# Hindi Exam / CA feeds — only ingested when HINDI_EXAM_INGEST=1 (see docs/team/13-hindi-exam-lane.md).
HINDI_EXAM_FEED_SOURCES: list[FeedSource] = [
    FeedSource(
        url="https://pib.gov.in/RssMain.aspx?ModId=6&Lang=2&Regid=3",
        publisher_id="pib-india-hi",
        publisher_name="प्रेस इन्फॉर्मेशन ब्यूरो",
        publisher_home_url="https://pib.gov.in/",
        category="GovernmentPolicies",
        language="hi",
        region="in",
    ),
]


def active_feed_sources() -> list[FeedSource]:
    # English-only product: Hindi Exam ingest stays unused even if env is set.
    return FEED_SOURCES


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
    declared_language = normalize_language_code(language or _language())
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
        _provider_response_ok(response, "newsdata")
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
        _provider_response_ok(response, "currents")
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
    _provider_response_ok(response, "gnews")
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
        _provider_response_ok(response, "mediastack")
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

    def _append_batch(batch: list) -> None:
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
                language="en",
                region=_country(),
            )
            if article:
                articles.append(article)

    # Prefer configured country; free-tier often returns empty for "in".
    countries = [_country()]
    if "us" not in countries:
        countries.append("us")
    page_size = min(100, max(1, limit))
    for country in countries:
        page = 1
        for _ in range(request_limit):
            response = client.get(
                "https://newsapi.org/v2/top-headlines",
                params={
                    "apiKey": api_key,
                    "country": country,
                    "pageSize": page_size,
                    "page": page,
                },
            )
            _provider_response_ok(response, "newsapi")
            batch = (response.json().get("articles") or [])
            _append_batch(batch)
            if not batch or len(articles) >= limit:
                break
            page += 1
        if articles:
            return articles[:limit]

    # Last resort: everything search (developer keys support this).
    page = 1
    for _ in range(request_limit):
        response = client.get(
            "https://newsapi.org/v2/everything",
            params={
                "apiKey": api_key,
                "q": "India OR technology",
                "language": "en",
                "sortBy": "publishedAt",
                "pageSize": page_size,
                "page": page,
            },
        )
        _provider_response_ok(response, "newsapi")
        batch = (response.json().get("articles") or [])
        _append_batch(batch)
        if not batch or len(articles) >= limit:
            break
        page += 1
    return articles[:limit]


def _gdelt_seendate_to_iso(value: Optional[str]) -> Optional[str]:
    """Convert GDELT seendate (YYYYMMDDTHHMMSSZ) to ISO-8601."""
    raw = (value or "").strip()
    if len(raw) >= 15 and raw[8] == "T":
        return (
            f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]}T"
            f"{raw[9:11]}:{raw[11:13]}:{raw[13:15]}Z"
        )
    return value


def _fetch_thenewsapi(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    page = 1
    page_size = min(50, max(1, limit))
    for _ in range(request_limit):
        response = client.get(
            "https://api.thenewsapi.com/v1/news/top",
            params={
                "api_token": api_key,
                "locale": _country(),
                "language": "en",
                "limit": page_size,
                "page": page,
            },
        )
        _provider_response_ok(response, "thenewsapi")
        payload = response.json()
        batch = payload.get("data") or []
        for item in batch:
            article = _api_article(
                url=item.get("url") or "",
                title=item.get("title") or "",
                summary=item.get("description") or item.get("snippet") or "",
                publisher_name=item.get("source") or "TheNewsAPI",
                provider_name="TheNewsAPI",
                published_at=item.get("published_at"),
                category=item.get("categories") or "DistrictNews",
                image_url=item.get("image_url"),
                language="en",
                region=_country(),
            )
            if article:
                articles.append(article)
        if not batch or len(articles) >= limit:
            break
        page += 1
    return articles[:limit]


def _fetch_guardian(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    page = 1
    page_size = min(50, max(1, limit))
    for _ in range(request_limit):
        response = client.get(
            "https://content.guardianapis.com/search",
            params={
                "api-key": api_key,
                "page-size": page_size,
                "page": page,
                "show-fields": "trailText,thumbnail,byline",
                "order-by": "newest",
            },
        )
        _provider_response_ok(response, "guardian")
        payload = response.json()
        response_body = payload.get("response") or {}
        batch = response_body.get("results") or []
        for item in batch:
            fields = item.get("fields") or {}
            article = _api_article(
                url=item.get("webUrl") or "",
                title=item.get("webTitle") or "",
                summary=fields.get("trailText") or "",
                publisher_name="The Guardian",
                publisher_home_url="https://www.theguardian.com/",
                provider_name="The Guardian",
                published_at=item.get("webPublicationDate"),
                category=item.get("sectionName") or "WorldNews",
                image_url=fields.get("thumbnail"),
                language="en",
                region="global",
            )
            if article:
                articles.append(article)
        total_pages = int(response_body.get("pages") or 1)
        if not batch or page >= total_pages or len(articles) >= limit:
            break
        page += 1
    return articles[:limit]


def _fetch_nyt(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    _ = request_limit
    articles: list[ArticleRow] = []
    # Free Top Stories API: one section request (home) covers a broad mix.
    response = client.get(
        "https://api.nytimes.com/svc/topstories/v2/home.json",
        params={"api-key": api_key},
    )
    _provider_response_ok(response, "nyt")
    payload = response.json()
    for item in payload.get("results") or []:
        multimedia = item.get("multimedia") or []
        image_url = ""
        if multimedia:
            image_url = multimedia[0].get("url") or ""
        article = _api_article(
            url=item.get("url") or "",
            title=item.get("title") or "",
            summary=item.get("abstract") or "",
            publisher_name="The New York Times",
            publisher_home_url="https://www.nytimes.com/",
            provider_name="New York Times",
            published_at=item.get("published_date"),
            category=item.get("section") or "WorldNews",
            image_url=image_url,
            language="en",
            region="global",
        )
        if article:
            articles.append(article)
        if len(articles) >= limit:
            break
    return articles[:limit]


def _fetch_gdelt(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    _ = api_key
    articles: list[ArticleRow] = []
    # Free DOC 2.0 ArtList — no API key. Cap records per request.
    max_records = min(250, max(20, limit))
    queries = [
        "sourcelang:english sourcecountry:India",
        "sourcelang:english India",
    ]
    last_error: Optional[Exception] = None
    for query in queries[: max(1, request_limit)]:
        response = client.get(
            "https://api.gdeltproject.org/api/v2/doc/doc",
            params={
                "query": query,
                "mode": "ArtList",
                "maxrecords": max_records,
                "format": "json",
                "sort": "DateDesc",
            },
        )
        if response.status_code == 429:
            retry_after = _parse_retry_after_seconds(response)
            set_provider_cooldown("gdelt", retry_after)
            last_error = ProviderRateLimited("gdelt", retry_after)
            continue
        _provider_response_ok(response, "gdelt")
        payload = response.json()
        for item in payload.get("articles") or []:
            domain = (item.get("domain") or "").strip()
            article = _api_article(
                url=item.get("url") or "",
                title=item.get("title") or "",
                summary="",
                publisher_name=domain or "GDELT",
                publisher_home_url=f"https://{domain}/" if domain else None,
                provider_name="GDELT 2.0",
                published_at=_gdelt_seendate_to_iso(item.get("seendate")),
                category="WorldNews",
                image_url=item.get("socialimage"),
                language="en",
                region=_country(),
            )
            if article:
                articles.append(article)
            if len(articles) >= limit:
                return articles[:limit]
    if not articles and last_error is not None:
        raise last_error
    return articles[:limit]


def _fetch_bingnews(
    client: httpx.Client, api_key: str, limit: int, request_limit: int
) -> list[ArticleRow]:
    articles: list[ArticleRow] = []
    # Azure Bing News Search — free/limited tier via subscription key.
    offset = 0
    page_size = min(100, max(1, limit))
    market = "en-IN" if _country() == "in" else "en-US"
    for _ in range(request_limit):
        response = client.get(
            "https://api.bing.microsoft.com/v7.0/news/search",
            headers={"Ocp-Apim-Subscription-Key": api_key},
            params={
                "q": "news",
                "mkt": market,
                "count": page_size,
                "offset": offset,
                "freshness": "Day",
            },
        )
        _provider_response_ok(response, "bingnews")
        payload = response.json()
        batch = payload.get("value") or []
        for item in batch:
            image = item.get("image") or {}
            thumbnail = image.get("thumbnail") or {}
            provider_list = item.get("provider") or []
            publisher = "Bing News"
            if provider_list and isinstance(provider_list[0], dict):
                publisher = provider_list[0].get("name") or publisher
            article = _api_article(
                url=item.get("url") or "",
                title=item.get("name") or "",
                summary=item.get("description") or "",
                publisher_name=publisher,
                provider_name="Bing News Search",
                published_at=item.get("datePublished"),
                category=item.get("category") or "WorldNews",
                image_url=thumbnail.get("contentUrl") or image.get("contentUrl"),
                language="en",
                region=_country(),
            )
            if article:
                articles.append(article)
        if not batch or len(articles) >= limit:
            break
        offset += page_size
    return articles[:limit]


PROVIDER_FETCHERS = {
    "newsdata": _fetch_newsdata,
    "currents": _fetch_currents,
    "gnews": _fetch_gnews,
    "mediastack": _fetch_mediastack,
    "newsapi": _fetch_newsapi,
    "thenewsapi": _fetch_thenewsapi,
    "guardian": _fetch_guardian,
    "nyt": _fetch_nyt,
    "gdelt": _fetch_gdelt,
    "bingnews": _fetch_bingnews,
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


def resolve_article_image_url(
    session: Session,
    client: httpx.Client,
    article: ArticleRow,
) -> Optional[str]:
    from image_resolver import is_generic_publisher_image_url
    from hero_image import (
        apply_hero_to_article,
        resolve_and_apply_hero,
        verify_image_url,
    )

    if article.license == "MetadataOnly":
        return None

    # Flush only — never commit here. publish_raw_articles wraps each row in
    # begin_nested(); committing would close that savepoint and break the
    # remainder of the publish path ("closed transaction inside context manager").
    current = (article.image_url or "").strip() or None
    # Clear generic publisher defaults so we can replace with a real story photo.
    if current and is_generic_publisher_image_url(current):
        article.image_url = None
        if article.thumbnail_url and is_generic_publisher_image_url(article.thumbnail_url):
            article.thumbnail_url = None
        if article.poster_url and is_generic_publisher_image_url(article.poster_url):
            article.poster_url = None
        session.flush()
        current = None

    needs_scrape = not current
    if needs_scrape:
        resolved = resolve_and_apply_hero(client, article)
        if resolved:
            session.flush()
            return article.image_url
        return None

    # Have a non-generic URL: upgrade, verify, optionally mirror — avoid full
    # page scrape unless the stored URL is dead.
    upgraded = _upgrade_image_url(current)
    verified = verify_image_url(client, upgraded, referer=article.original_url)
    if verified and verified.downloadable:
        apply_hero_to_article(article, verified)
        session.flush()
        return article.image_url
    if verified and not verified.downloadable:
        # CDN blocked our server; keep URL for phone hotlink.
        article.image_url = verified.url
        if not article.thumbnail_url:
            article.thumbnail_url = verified.url
        if not article.poster_url:
            article.poster_url = verified.url
        session.flush()
        return article.image_url

    # Stored URL is dead — scrape page for replacements.
    seeds = [upgraded]
    for attr in ("thumbnail_url", "poster_url"):
        value = getattr(article, attr, None)
        if value:
            seeds.append(str(value))
    resolved = resolve_and_apply_hero(client, article, seed_urls=seeds)
    if resolved:
        session.flush()
        return article.image_url

    # Last resort: keep upgraded URL if it still looks non-generic.
    if upgraded and not is_generic_publisher_image_url(upgraded):
        article.image_url = upgraded
        session.flush()
        return article.image_url
    return None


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
        getattr(entry, "summary", None) or getattr(entry, "description", None) or ""
    )
    summary = _to_sixty_words(_strip_html(raw_summary))
    if source.license == "MetadataOnly":
        summary = ""

    headline = title.strip()
    declared_language = normalize_language_code(source.language)
    resolved_language = detect_content_language(
        f"{headline} {summary}",
        declared_language,
    )
    # English-configured feeds occasionally include ES/other locales (NASA, etc.).
    if declared_language == "en" and resolved_language != "en":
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
            if API_PROVIDERS.get(name)
            and (
                not API_PROVIDERS[name].requires_key
                or _provider_key(session, API_PROVIDERS[name])
            )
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
            if (
                (
                    not article.image_url
                    or is_generic_publisher_image_url(article.image_url)
                )
                and article.license == "LicensedSummary"
                and og_fetches_remaining > 0
            ):
                from hero_image import resolve_and_apply_hero

                if article.image_url and is_generic_publisher_image_url(article.image_url):
                    article.image_url = None
                resolve_and_apply_hero(client, article)
                og_fetches_remaining -= 1
                # Video discovery still via page media when resolve only found photos.
                if not article.video_url:
                    media = fetch_page_media(client, article.original_url)
                    if media.video_url:
                        article.video_url = media.video_url
                        article.media_type = "video"
                        if media.poster_url and not article.poster_url:
                            article.poster_url = media.poster_url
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
            if is_provider_on_cooldown(provider_name):
                logger.info(
                    "Skipping API provider %s — rate-limit cooldown active",
                    provider_name,
                )
                continue
            provider = API_PROVIDERS.get(provider_name)
            fetcher = PROVIDER_FETCHERS.get(provider_name)
            source_id = f"api:{provider_name}"
            if provider is None or fetcher is None:
                feeds_failed += 1
                logger.warning("Unknown news provider configured: %s", provider_name)
                continue
            api_key = _provider_key(session, provider) or ""
            if provider.requires_key and not api_key:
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
            except ProviderRateLimited as exc:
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
                # Cooldown already set — do not auto-disable on quota/429.
                logger.warning(
                    "Provider %s rate limited — cooling down %ss: %s",
                    provider.label,
                    exc.retry_after_seconds,
                    exc,
                )
            except Exception as exc:
                feeds_failed += 1
                latency = int((time.time() - started) * 1000)
                if _looks_like_rate_limit(exc):
                    set_provider_cooldown(provider_name)
                    log_api_usage(
                        session,
                        source_id=source_id,
                        provider=provider_name,
                        success=False,
                        error_message=str(exc),
                        latency_ms=latency,
                    )
                    # Soft fail: cooldown only, do not auto-disable on 429/quota.
                    logger.warning(
                        "Provider %s rate-limited (soft): %s",
                        provider.label,
                        exc,
                    )
                else:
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

        # Dedupe by article id so the same URL/hash cannot be inserted twice
        # in one flush (headline-level dedupe can still leave duplicate ids).
        by_article_id: dict[str, ArticleRow] = {}
        for article in deduped.values():
            if article.id:
                by_article_id[article.id] = article
        for article in by_article_id.values():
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
        try:
            session.commit()
        except Exception as exc:
            session.rollback()
            # Last-resort: skip already-staged rows and continue publish.
            if "UniqueViolation" in str(exc) or "unique constraint" in str(exc).lower():
                logger.warning(
                    "Raw article upsert collision during commit; continuing publish: %s",
                    str(exc)[:200],
                )
            else:
                raise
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
