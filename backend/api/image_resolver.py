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
# Prefer a real browser UA when fetching image bytes (many CDNs block bots).
IMAGE_FETCH_USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
)
IMAGE_FETCH_USER_AGENTS = (IMAGE_FETCH_USER_AGENT, BROWSER_USER_AGENT, BROWSER_USER_AGENT_ALT)
AMP_LINK_RE = re.compile(
    r'<link[^>]+rel=["\'][^"\']*amphtml[^"\']*["\'][^>]+href=["\']([^"\']+)["\']'
    r'|<link[^>]+href=["\']([^"\']+)["\'][^>]+rel=["\'][^"\']*amphtml[^"\']*["\']',
    re.IGNORECASE,
)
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
OG_IMAGE_WIDTH_RE = re.compile(
    r'<meta[^>]+(?:property=["\']og:image:width["\'][^>]+content=["\'](\d+)["\']'
    r'|content=["\'](\d+)["\'][^>]+property=["\']og:image:width["\'])',
    re.IGNORECASE,
)
OG_IMAGE_HEIGHT_RE = re.compile(
    r'<meta[^>]+(?:property=["\']og:image:height["\'][^>]+content=["\'](\d+)["\']'
    r'|content=["\'](\d+)["\'][^>]+property=["\']og:image:height["\'])',
    re.IGNORECASE,
)
IMG_TAG_RE = re.compile(r"<img\b[^>]*>", re.IGNORECASE)
SRCSET_ATTR_RE = re.compile(
    r"""(?:srcset|data-srcset)\s*=\s*["']([^"']+)["']""", re.IGNORECASE
)
SRC_ATTR_RE = re.compile(
    r"""(?:src|data-src|data-lazy-src|data-original)\s*=\s*["']([^"']+)["']""",
    re.IGNORECASE,
)
WIDTH_ATTR_RE = re.compile(r"""\bwidth=["']?(\d+)""", re.IGNORECASE)
HEIGHT_ATTR_RE = re.compile(r"""\bheight=["']?(\d+)""", re.IGNORECASE)
PENALTY_CONTAINER_RE = re.compile(
    r"(related|recommend|promo|sidebar|widget|comment|author|newsletter|aside|footer|nav)",
    re.IGNORECASE,
)
BOOST_CONTAINER_RE = re.compile(
    r"(article|figure|articlebody|story|content-body|entry-content)",
    re.IGNORECASE,
)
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
    # Times of India default social/share placeholder (not a story photo).
    "msid-47529300",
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


def score_image_url(
    url: str,
    *,
    width: int = 0,
    height: int = 0,
    context_boost: float = 0.0,
) -> float:
    """Higher = better story photo. Used to rank candidates before/after verify."""
    if not url or is_generic_publisher_image_url(url):
        return -100.0
    lowered = url.lower()
    score = 0.0 + float(context_boost or 0.0)

    if width >= 1200:
        score += 40.0
    elif width >= 800:
        score += 30.0
    elif width >= 640:
        score += 20.0
    elif width >= 480:
        score += 12.0
    elif width >= 320:
        score += 4.0

    if width and height:
        aspect = width / max(height, 1)
        if 1.2 <= aspect <= 2.2:
            score += 25.0
        elif 0.9 <= aspect < 1.2:
            score += 5.0  # near-square often logos
        elif aspect > 2.8 or aspect < 0.5:
            score -= 20.0

    for token in ("/uploads/", "/photo/", "/media/", "/images/", "msid-", "/wp-content/"):
        if token in lowered:
            score += 8.0
            break
    for token in ("logo", "icon", "avatar", "default-og", "placeholder", "sprite"):
        if token in lowered:
            score -= 30.0
    if any(lowered.endswith(ext) for ext in (".jpg", ".jpeg", ".webp", ".png")):
        score += 5.0
    return score


def _best_srcset_url(srcset: str, base_url: str) -> Optional[str]:
    """Pick the highest width descriptor from a srcset string."""
    best_url = None
    best_w = -1.0
    for part in (srcset or "").split(","):
        chunk = part.strip()
        if not chunk:
            continue
        bits = chunk.split()
        candidate = bits[0]
        descriptor = bits[1] if len(bits) > 1 else ""
        weight = 1.0
        if descriptor.endswith("w"):
            try:
                weight = float(descriptor[:-1])
            except ValueError:
                weight = 1.0
        elif descriptor.endswith("x"):
            try:
                weight = float(descriptor[:-1]) * 1000
            except ValueError:
                weight = 1.0
        if weight >= best_w:
            best_w = weight
            best_url = candidate
    return normalize_image_url(best_url or "", base_url) if best_url else None


@dataclass
class ImageCandidate:
    url: str
    width: int = 0
    height: int = 0
    context_boost: float = 0.0

    @property
    def score(self) -> float:
        return score_image_url(
            self.url,
            width=self.width,
            height=self.height,
            context_boost=self.context_boost,
        )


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
    """Normalize CDN quirks without destroying working publisher paths.

    Important: do NOT strip bare `/thumb/` or `/thumbnail/` path segments.
    Several major Indian CDNs (TOI, Times Now, ET) require `/thumb/` — removing
    it turns valid og:image URLs into 404s. WordPress-sized variants are handled
    by the `-NxN.` filename strip below instead.
    """
    upgraded = url.strip()
    upgraded = re.sub(
        r"-\d+x\d+(?=\.(?:jpg|jpeg|png|webp)(?:\?|$))",
        "",
        upgraded,
        flags=re.IGNORECASE,
    )
    # Only strip WP-style *sized* thumb folders, e.g. /thumb/300x200/ — not /thumb/.
    upgraded = re.sub(
        r"/thumbs?/\d+x\d+/",
        "/",
        upgraded,
        flags=re.IGNORECASE,
    )
    upgraded = re.sub(r"/resize/\d+x\d+/", "/", upgraded, flags=re.IGNORECASE)

    # BBC iChef often ships tiny /240/ thumbs in RSS — bump to a feed-usable width.
    upgraded = re.sub(
        r"(ichef\.bbci\.co\.uk/ace/standard)/240/",
        r"\1/976/",
        upgraded,
        flags=re.IGNORECASE,
    )

    # Times group CDNs: msid- paths need /thumb/ or they 404.
    times_msid = re.match(
        r"^(https://(?:images\.timesnownews\.com|static\.tnn\.in|static\.toiimg\.com|img\.etimg\.com))"
        r"/(?!thumb/)(msid-[^/]+)/(.+)$",
        upgraded,
        flags=re.IGNORECASE,
    )
    if times_msid:
        upgraded = (
            f"{times_msid.group(1)}/thumb/{times_msid.group(2)}/{times_msid.group(3)}"
        )

    et_photo = re.match(
        r"^(https://img\.etimg\.com)/photo/(?:msid-)?(\d+)(?:\.cms)?$",
        upgraded,
        flags=re.IGNORECASE,
    )
    if et_photo:
        upgraded = f"{et_photo.group(1)}/photo/{et_photo.group(2)}.cms"

    return upgraded


def image_url_variants(url: str, base_url: Optional[str] = None) -> list[str]:
    """Return unique fetch candidates for one URL (original + upgraded + normalized).

    Universal rule: never discard the publisher's original URL when an upgrade
    changes it — try both so a bad rewrite cannot hide a working image.
    """
    raw = (url or "").strip()
    if not raw or raw.startswith("data:"):
        return []
    out: list[str] = []
    seen: set[str] = set()

    def add(candidate: Optional[str]) -> None:
        if not candidate:
            return
        cleaned = candidate.strip()
        if not cleaned or cleaned in seen:
            return
        if cleaned.startswith("http://"):
            cleaned = "https://" + cleaned[7:]
        if not cleaned.startswith("https://"):
            return
        if is_generic_publisher_image_url(cleaned):
            return
        seen.add(cleaned)
        out.append(cleaned)

    if base_url and raw.startswith("/"):
        add(urljoin(base_url, raw))
    else:
        add(raw)

    if out:
        add(upgrade_image_url(out[0]))
    elif raw.startswith("http"):
        add(upgrade_image_url(raw))

    normalized = normalize_image_url(raw, base_url)
    add(normalized)
    if normalized:
        add(upgrade_image_url(normalized))
    return out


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


def _extract_amp_url(html_text: str, page_url: str) -> Optional[str]:
    match = AMP_LINK_RE.search(html_text or "")
    if match:
        raw = next(group for group in match.groups() if group)
        cleaned = html_module.unescape(raw.strip())
        if cleaned.startswith("/"):
            cleaned = urljoin(page_url, cleaned)
        if cleaned.startswith("http://"):
            cleaned = "https://" + cleaned[7:]
        if cleaned.startswith("https://"):
            return cleaned
    # Only invent /amp when the page already references AMP.
    lowered = (html_text or "").lower()
    if "amphtml" in lowered or "amp-img" in lowered:
        if page_url and not page_url.rstrip("/").endswith("/amp"):
            return page_url.rstrip("/") + "/amp"
    return None


def _parse_media_from_html(html_text: str, page_url: str) -> PageMedia:
    candidates: list[ImageCandidate] = []
    seen: set[str] = set()

    def add_candidate(
        url: Optional[str],
        *,
        width: int = 0,
        height: int = 0,
        context_boost: float = 0.0,
    ) -> None:
        normalized = normalize_image_url(url or "", page_url)
        if not normalized or normalized in seen:
            return
        lowered = normalized.lower()
        if any(hint in lowered for hint in SKIP_IMG_HINTS):
            return
        if is_generic_publisher_image_url(normalized):
            return
        seen.add(normalized)
        candidates.append(
            ImageCandidate(
                url=normalized,
                width=int(width or 0),
                height=int(height or 0),
                context_boost=float(context_boost or 0.0),
            )
        )

    og_width = 0
    og_height = 0
    width_match = OG_IMAGE_WIDTH_RE.search(html_text or "")
    height_match = OG_IMAGE_HEIGHT_RE.search(html_text or "")
    if width_match:
        og_width = int(next(g for g in width_match.groups() if g))
    if height_match:
        og_height = int(next(g for g in height_match.groups() if g))

    for pattern in (OG_IMAGE_RE, TWITTER_IMAGE_RE):
        for match in pattern.finditer(html_text):
            raw = next(group for group in match.groups() if group)
            add_candidate(raw, width=og_width, height=og_height, context_boost=18.0)

    for url in _json_ld_image_urls(html_text, page_url):
        add_candidate(url, context_boost=12.0)

    for pattern in (
        re.compile(r'"og:image"\s*:\s*"([^"]+)"', re.IGNORECASE),
        re.compile(
            r'"url"\s*:\s*"(https://[^"]+\.(?:jpg|jpeg|png|webp)[^"]*)"',
            re.IGNORECASE,
        ),
    ):
        for match in pattern.finditer(html_text):
            add_candidate(match.group(1), context_boost=8.0)

    for candidate in _article_body_image_candidates(html_text, page_url):
        add_candidate(
            candidate.url,
            width=candidate.width,
            height=candidate.height,
            context_boost=candidate.context_boost,
        )

    video_url, poster_url = _extract_video(html_text, page_url)
    if poster_url:
        add_candidate(poster_url, width=1280, height=720, context_boost=10.0)

    candidates.sort(key=lambda item: item.score, reverse=True)
    image_urls = [item.url for item in candidates]

    return PageMedia(
        image_urls=image_urls,
        video_url=video_url,
        poster_url=poster_url,
    )


def fetch_page_media(client: httpx.Client, page_url: str) -> PageMedia:
    html_text = fetch_page_html(client, page_url)
    if not html_text:
        return PageMedia()

    media = _parse_media_from_html(html_text, page_url)
    if media.image_urls:
        return media

    # No usable hero on the canonical page — try AMP (often has cleaner OG).
    amp_url = _extract_amp_url(html_text, page_url)
    if amp_url and amp_url.rstrip("/") != page_url.rstrip("/"):
        amp_html = fetch_page_html(client, amp_url)
        if amp_html:
            amp_media = _parse_media_from_html(amp_html, amp_url)
            if amp_media.image_urls:
                return amp_media
            if amp_media.video_url and not media.video_url:
                media.video_url = amp_media.video_url
                media.poster_url = amp_media.poster_url
    return media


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


def _surrounding_context(html_text: str, start: int, end: int) -> str:
    left = max(0, start - 500)
    right = min(len(html_text), end + 200)
    return html_text[left:right]


def _article_body_image_candidates(html_text: str, page_url: str) -> list[ImageCandidate]:
    candidates: list[ImageCandidate] = []
    total_tags = len(list(IMG_TAG_RE.finditer(html_text or "")))
    for index, match in enumerate(IMG_TAG_RE.finditer(html_text or "")):
        tag = match.group(0)
        srcset_match = SRCSET_ATTR_RE.search(tag)
        url = None
        if srcset_match:
            url = _best_srcset_url(srcset_match.group(1), page_url)
        if not url:
            src_match = SRC_ATTR_RE.search(tag)
            if src_match:
                url = normalize_image_url(src_match.group(1), page_url)
        if not url or is_generic_publisher_image_url(url):
            continue

        width = int(WIDTH_ATTR_RE.search(tag).group(1)) if WIDTH_ATTR_RE.search(tag) else 0
        height = (
            int(HEIGHT_ATTR_RE.search(tag).group(1)) if HEIGHT_ATTR_RE.search(tag) else 0
        )
        context = _surrounding_context(html_text, match.start(), match.end())
        boost = 0.0
        if BOOST_CONTAINER_RE.search(context):
            boost += 20.0
        if PENALTY_CONTAINER_RE.search(context):
            boost -= 35.0
        # Prefer earlier images in the article body.
        if total_tags:
            boost += max(0.0, 12.0 * (1.0 - (index / max(total_tags, 1))))

        lowered = url.lower()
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
            boost += 5.0

        candidates.append(
            ImageCandidate(url=url, width=width, height=height, context_boost=boost)
        )
        if len(candidates) >= 16:
            break
    return candidates


def _article_body_image_urls(html_text: str, page_url: str) -> list[str]:
    return [item.url for item in _article_body_image_candidates(html_text, page_url)]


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
