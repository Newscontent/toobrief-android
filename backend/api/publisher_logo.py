"""Resolve and cache publisher logos for the web feed."""

from __future__ import annotations

import logging
import re
from io import BytesIO
from typing import Optional
from urllib.parse import urljoin, urlparse

import httpx

from image_cache import _get_client
from image_resolver import BROWSER_USER_AGENT, fetch_page_html
from media_storage import storage_enabled, upload_bytes

logger = logging.getLogger("trusted_news.publisher_logo")

LOGO_CACHE_TTL_SECONDS = 7 * 24 * 3600
LOGO_SIZE = 64

APPLE_TOUCH_RE = re.compile(
    r'<link[^>]+rel=["\'][^"\']*apple-touch-icon[^"\']*["\'][^>]*>',
    re.IGNORECASE,
)
ICON_LINK_RE = re.compile(
    r'<link[^>]+rel=["\'][^"\']*(?:shortcut\s+)?icon[^"\']*["\'][^>]*>',
    re.IGNORECASE,
)
HREF_RE = re.compile(r"""href=["']([^"']+)["']""", re.IGNORECASE)
SIZES_RE = re.compile(r"""sizes=["']([^"']+)["']""", re.IGNORECASE)
OG_LOGO_RE = re.compile(
    r'<meta[^>]+(?:property=["\']og:logo["\'][^>]+content=["\']([^"\']+)["\']'
    r'|content=["\']([^"\']+)["\'][^>]+property=["\']og:logo["\'])',
    re.IGNORECASE,
)
JSON_LD_LOGO_RE = re.compile(
    r'"logo"\s*:\s*(?:"([^"]+)"|\{[^}]*"url"\s*:\s*"([^"]+)")',
    re.IGNORECASE,
)


def _normalize_domain(domain: str) -> str:
    cleaned = (domain or "").strip().lower()
    if cleaned.startswith("http://") or cleaned.startswith("https://"):
        try:
            cleaned = urlparse(cleaned).hostname or ""
        except Exception:
            cleaned = ""
    cleaned = cleaned.replace("www.", "", 1) if cleaned.startswith("www.") else cleaned
    # Basic domain sanity
    if not cleaned or " " in cleaned or "/" in cleaned or len(cleaned) > 253:
        return ""
    if "." not in cleaned:
        return ""
    return cleaned


def _cache_key(domain: str) -> bytes:
    return f"publisher_logo:{domain}".encode("utf-8")


def get_cached_logo(domain: str) -> Optional[bytes]:
    client = _get_client()
    if client is None:
        return None
    try:
        raw = client.get(_cache_key(domain))
        return bytes(raw) if raw else None
    except Exception:
        return None


def set_cached_logo(domain: str, body: bytes) -> None:
    if not body:
        return
    client = _get_client()
    if client is None:
        return
    try:
        client.setex(_cache_key(domain), LOGO_CACHE_TTL_SECONDS, body)
    except Exception:
        pass


def _parse_size(sizes: str) -> int:
    if not sizes or sizes.strip().lower() == "any":
        return 0
    best = 0
    for part in re.split(r"[\s,]+", sizes.strip()):
        match = re.match(r"(\d+)x(\d+)", part, re.IGNORECASE)
        if match:
            best = max(best, int(match.group(1)))
    return best


def _extract_link_candidates(html_text: str, base_url: str, pattern: re.Pattern) -> list[tuple[int, str]]:
    found: list[tuple[int, str]] = []
    for tag in pattern.finditer(html_text or ""):
        chunk = tag.group(0)
        href_match = HREF_RE.search(chunk)
        if not href_match:
            continue
        href = href_match.group(1).strip()
        if not href or href.startswith("data:"):
            continue
        absolute = urljoin(base_url, href)
        if absolute.startswith("http://"):
            absolute = "https://" + absolute[7:]
        if not absolute.startswith("https://"):
            continue
        sizes_match = SIZES_RE.search(chunk)
        size = _parse_size(sizes_match.group(1) if sizes_match else "")
        found.append((size, absolute))
    found.sort(key=lambda item: item[0], reverse=True)
    return found


def _collect_logo_urls(html_text: str, base_url: str) -> list[str]:
    urls: list[str] = []
    seen: set[str] = set()

    def add(url: str, *, prefer_front: bool = False) -> None:
        cleaned = (url or "").strip()
        if not cleaned:
            return
        if cleaned.startswith("http://"):
            cleaned = "https://" + cleaned[7:]
        if not cleaned.startswith("https://") or cleaned in seen:
            return
        seen.add(cleaned)
        if prefer_front:
            urls.insert(0, cleaned)
        else:
            urls.append(cleaned)

    for _, url in _extract_link_candidates(html_text, base_url, APPLE_TOUCH_RE):
        add(url)

    icon_candidates = _extract_link_candidates(html_text, base_url, ICON_LINK_RE)
    non_ico = [u for _, u in icon_candidates if not u.lower().split("?", 1)[0].endswith(".ico")]
    ico = [u for _, u in icon_candidates if u.lower().split("?", 1)[0].endswith(".ico")]
    for url in non_ico + ico:
        add(url)

    for match in OG_LOGO_RE.finditer(html_text or ""):
        raw = next(group for group in match.groups() if group)
        add(urljoin(base_url, raw))

    for match in JSON_LD_LOGO_RE.finditer(html_text or ""):
        raw = next(group for group in match.groups() if group)
        add(urljoin(base_url, raw))

    parsed = urlparse(base_url)
    origin = f"{parsed.scheme}://{parsed.netloc}"
    add(f"{origin}/apple-touch-icon.png")
    add(f"{origin}/favicon.ico")
    return urls


def _normalize_to_webp(body: bytes) -> Optional[bytes]:
    try:
        from PIL import Image

        image = Image.open(BytesIO(body))
        image.load()
        if image.mode not in ("RGB", "RGBA"):
            image = image.convert("RGBA" if "A" in image.getbands() else "RGB")
        image = image.resize((LOGO_SIZE, LOGO_SIZE), Image.Resampling.LANCZOS)
        out = BytesIO()
        image.save(out, format="WEBP", quality=85, method=4)
        return out.getvalue()
    except Exception as exc:
        logger.debug("Logo normalize failed: %s", exc)
        return None


def _download_logo(client: httpx.Client, url: str, referer: str) -> Optional[bytes]:
    try:
        response = client.get(
            url,
            headers={
                "User-Agent": BROWSER_USER_AGENT,
                "Accept": "image/avif,image/webp,image/apng,image/*,*/*;q=0.8",
                "Referer": referer,
            },
            timeout=10.0,
            follow_redirects=True,
        )
        if response.status_code >= 400:
            return None
        body = response.content or b""
        if len(body) < 64 or len(body) > 2_000_000:
            return None
        return _normalize_to_webp(body)
    except Exception:
        return None


def resolve_publisher_logo(domain: str) -> Optional[bytes]:
    host = _normalize_domain(domain)
    if not host:
        return None

    cached = get_cached_logo(host)
    if cached:
        return cached

    home = f"https://{host}/"
    with httpx.Client(follow_redirects=True, timeout=15.0) as client:
        html_text = fetch_page_html(client, home) or ""
        candidates = _collect_logo_urls(html_text, home) if html_text else []
        if not candidates:
            candidates = [
                f"https://{host}/apple-touch-icon.png",
                f"https://{host}/favicon.ico",
            ]

        for url in candidates:
            webp = _download_logo(client, url, home)
            if not webp:
                continue
            set_cached_logo(host, webp)
            if storage_enabled():
                upload_bytes(
                    webp,
                    f"publisher-logos/{host}.webp",
                    content_type="image/webp",
                )
            return webp
    return None


def publisher_logo_public_path(domain: str) -> str:
    host = _normalize_domain(domain)
    return f"/v1/publishers/logo?domain={host}" if host else ""


def domain_from_home_url(home_url: str) -> str:
    try:
        host = urlparse(home_url or "").hostname or ""
        return _normalize_domain(host)
    except Exception:
        return ""
