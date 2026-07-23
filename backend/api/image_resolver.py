"""Fetch hero images and videos from article pages when RSS/API omit media."""

from __future__ import annotations

import html as html_module
import json
import re
from dataclasses import dataclass, field
from typing import Any, Optional
from urllib.parse import urljoin

import httpx

BROWSER_USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
)
# Fallback when publishers block Chrome UA (still better than custom bots).
BROWSER_USER_AGENT_ALT = (
    "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)"
)
IMAGE_FETCH_USER_AGENTS = (BROWSER_USER_AGENT, BROWSER_USER_AGENT_ALT)
OG_IMAGE_RE = re.compile(
    r'<meta[^>]+(?:property=["\']og:image(?::secure_url)?["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+property=["\']og:image(?::secure_url)?["\'])',
    re.IGNORECASE,
)
TWITTER_IMAGE_RE = re.compile(
    r'<meta[^>]+(?:name=["\']twitter:image(?::src)?["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+name=["\']twitter:image(?::src)?["\'])',
    re.IGNORECASE,
)
OG_VIDEO_RE = re.compile(
    r'<meta[^>]+(?:property=["\']og:video(?::secure_url)?["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+property=["\']og:video(?::secure_url)?["\'])',
    re.IGNORECASE,
)
IMG_SRC_RE = re.compile(r"""<img[^>]+src=["']([^"']+)["']""", re.IGNORECASE)
YOUTUBE_RE = re.compile(
    r"(?:youtube\.com/(?:watch\?v=|embed/|shorts/)|youtu\.be/)([A-Za-z0-9_-]{6,})",
    re.IGNORECASE,
)
SKIP_IMG_HINTS = (
    "logo",
    "icon",
    "avatar",
    "pixel",
    "spacer",
    "badge",
    "sprite",
    "1x1",
    "tracking",
    "analytics",
    "doubleclick",
    "scorecardresearch",
    "googletagmanager",
    "google-analytics",
    "facebook.com/tr",
    "fbcdn.net/safe_image",
    "chartbeat",
    "outbrain",
    "taboola",
    "adsystem",
    "adsafeprotected",
    "/ads/",
    "beacon",
)

# Site-wide / brand defaults that look like a hero but aren't story photos.
GENERIC_IMAGE_HINTS = (
    "/theme/images/og-image",
    "/og-image.png",
    "/og-image.jpg",
    "/default-og",
    "/default_og",
    "/default-share",
    "/share-default",
    "/brand-logo",
    "/publisher-logo",
    "/site-logo",
    "placeholder",
    "no-image",
    "noimage",
    "default_image",
    "default-image",
    "fallback-image",
    "apple-touch-icon",
    "favicon",
)


def is_generic_publisher_image_url(url: str) -> bool:
    """True for publisher default OG/logos that should not be used as story heroes."""
    if not url:
        return True
    lowered = url.strip().lower()
    if any(hint in lowered for hint in SKIP_IMG_HINTS):
        return True
    if any(hint in lowered for hint in GENERIC_IMAGE_HINTS):
        return True
    path = lowered.split("?", 1)[0]
    if path.endswith(
        (
            "/og.png",
            "/og.jpg",
            "/og.webp",
            "/social.png",
            "/social.jpg",
            ".svg",
            ".gif",
        )
    ):
        return True
    if any(
        token in lowered
        for token in (
            "account-page",
            "arrow.svg",
            "/theme/images/",
            "/assets/icons/",
            "/static/icons/",
        )
    ):
        return True
    return False


@dataclass
class PageMedia:
    image_urls: list[str] = field(default_factory=list)
    video_url: Optional[str] = None
    poster_url: Optional[str] = None


def normalize_image_url(url: str, base_url: Optional[str] = None) -> Optional[str]:
    if not url or url.startswith("data:"):
        return None
    cleaned = html_module.unescape(url.strip())
    if base_url and cleaned.startswith("/"):
        cleaned = urljoin(base_url, cleaned)
    if cleaned.startswith("http://"):
        cleaned = "https://" + cleaned[7:]
    if not cleaned.startswith("https://"):
        return None
    upgraded = upgrade_image_url(cleaned)
    if is_generic_publisher_image_url(upgraded):
        return None
    return upgraded


def upgrade_image_url(url: str) -> str:
    upgraded = url.strip()
    upgraded = re.sub(
        r"-\d+x\d+(?=\.(?:jpg|jpeg|png|webp)(?:\?|$))",
        "",
        upgraded,
        flags=re.IGNORECASE,
    )
    upgraded = re.sub(r"/thumbs?/", "/", upgraded, flags=re.IGNORECASE)
    upgraded = re.sub(r"/thumbnail/", "/", upgraded, flags=re.IGNORECASE)
    upgraded = re.sub(r"/resize/\d+x\d+/", "/", upgraded, flags=re.IGNORECASE)

    # Publisher CDN URL repairs (RSS often omits /thumb/ which returns 404).
    timesnow = re.match(
        r"^(https://(?:images\.timesnownews\.com|static\.tnn\.in))/msid-([^/]+)/(.+)$",
        upgraded,
        flags=re.IGNORECASE,
    )
    if timesnow:
        upgraded = f"{timesnow.group(1)}/thumb/msid-{timesnow.group(2)}/{timesnow.group(3)}"

    etimg = re.match(
        r"^(https://img\.etimg\.com)/msid-([^/]+)/(.+)$",
        upgraded,
        flags=re.IGNORECASE,
    )
    if etimg:
        upgraded = f"{etimg.group(1)}/thumb/msid-{etimg.group(2)}/{etimg.group(3)}"

    et_photo = re.match(
        r"^(https://img\.etimg\.com)/photo/(?:msid-)?(\d+)(?:\.cms)?$",
        upgraded,
        flags=re.IGNORECASE,
    )
    if et_photo:
        upgraded = f"{et_photo.group(1)}/photo/{et_photo.group(2)}.cms"

    return upgraded


def fetch_page_html(client: httpx.Client, page_url: str) -> Optional[str]:
    try:
        response = client.get(
            page_url,
            headers={
                "User-Agent": BROWSER_USER_AGENT,
                "Accept": "text/html,application/xhtml+xml,*/*;q=0.8",
                "Accept-Language": "en-US,en;q=0.9",
            },
            timeout=15.0,
        )
        response.raise_for_status()
        return response.text[:300_000]
    except Exception:
        return None


def fetch_page_media(client: httpx.Client, page_url: str) -> PageMedia:
    html_text = fetch_page_html(client, page_url)
    if not html_text:
        return PageMedia()

    image_urls: list[str] = []
    seen: set[str] = set()

    def add_image(url: Optional[str]) -> None:
        normalized = normalize_image_url(url or "", page_url)
        if not normalized or normalized in seen:
            return
        # Extra guard for body <img> paths that slip past normalize.
        lowered = normalized.lower()
        if any(hint in lowered for hint in SKIP_IMG_HINTS):
            return
        if is_generic_publisher_image_url(normalized):
            return
        seen.add(normalized)
        image_urls.append(normalized)

    for pattern in (OG_IMAGE_RE, TWITTER_IMAGE_RE):
        for match in pattern.finditer(html_text):
            raw = next(group for group in match.groups() if group)
            add_image(raw)

    for url in _json_ld_image_urls(html_text, page_url):
        add_image(url)

    for pattern in (
        re.compile(r'"og:image"\s*:\s*"([^"]+)"', re.IGNORECASE),
        re.compile(
            r'"url"\s*:\s*"(https://[^"]+\.(?:jpg|jpeg|png|webp)[^"]*)"',
            re.IGNORECASE,
        ),
    ):
        for match in pattern.finditer(html_text):
            add_image(match.group(1))

    for url in _article_body_image_urls(html_text, page_url):
        add_image(url)

    video_url, poster_url = _extract_video(html_text, page_url)
    if poster_url:
        image_urls.insert(0, poster_url)

    return PageMedia(
        image_urls=image_urls,
        video_url=video_url,
        poster_url=poster_url,
    )


def fetch_best_image(client: httpx.Client, page_url: str) -> Optional[str]:
    media = fetch_page_media(client, page_url)
    return media.image_urls[0] if media.image_urls else None


def _json_ld_image_urls(html_text: str, page_url: str) -> list[str]:
    urls: list[str] = []
    for block in re.finditer(
        r'<script[^>]*type=["\']application/ld\+json["\'][^>]*>(.*?)</script>',
        html_text,
        re.IGNORECASE | re.DOTALL,
    ):
        try:
            payload = json.loads(block.group(1))
        except json.JSONDecodeError:
            continue
        for item in _walk_json_nodes(payload):
            if not isinstance(item, dict):
                continue
            item_type = str(item.get("@type") or "").lower()
            if item_type and not any(
                token in item_type
                for token in (
                    "article",
                    "newsarticle",
                    "blogposting",
                    "webpage",
                    "imageobject",
                )
            ):
                continue
            for key in ("image", "thumbnailUrl", "contentUrl"):
                urls.extend(_image_values(item.get(key), page_url))
    return urls


def _walk_json_nodes(node: Any):
    if isinstance(node, list):
        for item in node:
            yield from _walk_json_nodes(item)
    elif isinstance(node, dict):
        yield node
        for value in node.values():
            yield from _walk_json_nodes(value)


def _image_values(value: Any, page_url: str) -> list[str]:
    if isinstance(value, str):
        normalized = normalize_image_url(value, page_url)
        return [normalized] if normalized else []
    if isinstance(value, dict):
        normalized = normalize_image_url(str(value.get("url") or ""), page_url)
        return [normalized] if normalized else []
    if isinstance(value, list):
        urls: list[str] = []
        for entry in value:
            urls.extend(_image_values(entry, page_url))
        return urls
    return []


def _article_body_image_urls(html_text: str, page_url: str) -> list[str]:
    urls: list[str] = []
    for match in IMG_SRC_RE.finditer(html_text):
        normalized = normalize_image_url(match.group(1), page_url)
        if not normalized or is_generic_publisher_image_url(normalized):
            continue
        # Prefer CDN / content hosts over same-origin chrome/UI assets.
        lowered = normalized.lower()
        if any(
            host in lowered
            for host in (
                "thgim.com",
                "etimes",
                "etimg",
                "timesnow",
                "indianexpress",
                "wp.com",
                "cloudfront",
                "akamai",
                "imgsize",
                "msid-",
                "/uploads/",
                "/photo/",
                "/media/",
                "/images/",
                ".jpg",
                ".jpeg",
                ".webp",
            )
        ):
            urls.append(normalized)
        if len(urls) >= 8:
            break
    return urls


def _extract_video(
    html_text: str, page_url: str
) -> tuple[Optional[str], Optional[str]]:
    for pattern in (OG_VIDEO_RE,):
        match = pattern.search(html_text)
        if match:
            raw = next(group for group in match.groups() if group)
            video_url = normalize_image_url(raw, page_url)
            if video_url:
                return video_url, None

    youtube_match = YOUTUBE_RE.search(html_text)
    if youtube_match:
        video_id = youtube_match.group(1)
        return (
            f"https://www.youtube.com/watch?v={video_id}",
            f"https://i.ytimg.com/vi/{video_id}/hqdefault.jpg",
        )

    return None, None
