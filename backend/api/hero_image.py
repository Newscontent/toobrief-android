"""Hero image engine: verify, rank, and optionally mirror story photos to R2."""

from __future__ import annotations

import logging
import os
from dataclasses import dataclass
from io import BytesIO
from typing import Optional

import httpx

from image_resolver import (
    IMAGE_FETCH_USER_AGENT,
    fetch_page_media,
    image_url_variants,
    is_generic_publisher_image_url,
    normalize_image_url,
    score_image_url,
    upgrade_image_url,
)
from media_storage import storage_enabled, upload_bytes

logger = logging.getLogger("trusted_news.hero_image")

MIN_IMAGE_BYTES = 8_000
MIN_WIDTH = 480
MAX_VERIFY_CANDIDATES = max(3, int(os.getenv("HERO_VERIFY_MAX_CANDIDATES", "6")))
HERO_RESCUE_ENABLED = os.getenv("HERO_RESCUE_ENABLED", "1").strip().lower() not in {
    "0",
    "false",
    "no",
}


@dataclass
class VerifiedImage:
    url: str
    width: int = 0
    height: int = 0
    content_type: str = "image/jpeg"
    body: bytes = b""
    score: float = 0.0
    # downloadable=True means our server fetched bytes; False = CDN blocked us (403)
    # but URL may still work on the phone.
    downloadable: bool = True


def _sniff_image_type(url: str, body: bytes, header_ctype: str) -> Optional[str]:
    ctype = (header_ctype or "").split(";", 1)[0].strip().lower()
    if ctype.startswith("image/") and "icon" not in ctype and "svg" not in ctype:
        return ctype
    if not body:
        return None
    if body[:4] == b"RIFF" and b"WEBP" in body[4:16]:
        return "image/webp"
    if body[:8] == b"\x89PNG\r\n\x1a\n":
        return "image/png"
    if body[:2] == b"\xff\xd8":
        return "image/jpeg"
    path = (url or "").split("?", 1)[0].lower()
    if path.endswith(".webp"):
        return "image/webp"
    if path.endswith(".png"):
        return "image/png"
    if path.endswith((".jpg", ".jpeg")):
        return "image/jpeg"
    return None


def _read_dimensions(body: bytes) -> tuple[int, int]:
    try:
        from PIL import Image

        image = Image.open(BytesIO(body))
        image.load()
        return int(image.width or 0), int(image.height or 0)
    except Exception:
        return 0, 0


def verify_image_url(
    client: httpx.Client,
    url: str,
    *,
    referer: Optional[str] = None,
) -> Optional[VerifiedImage]:
    """Download and validate a candidate. Returns None for dead/non-image URLs.

    On HTTP 401/403 returns a non-downloadable VerifiedImage so the phone can
    still hotlink while we skip mirroring.
    """
    if not url or is_generic_publisher_image_url(url):
        return None
    upgraded = upgrade_image_url(url.strip())
    # Prefer webp/jpeg/png. Listing avif first makes some CDNs return tiny AVIF
    # variants (<8KB) that fail our size bar even when a full PNG/JPEG exists.
    accept_variants = (
        "image/webp,image/apng,image/jpeg,image/png,image/*,*/*;q=0.8",
        "image/avif,image/webp,image/apng,image/*,*/*;q=0.8",
    )
    body = b""
    content_type = None
    final_url = upgraded
    for accept in accept_variants:
        headers = {
            "User-Agent": IMAGE_FETCH_USER_AGENT,
            "Accept": accept,
            "Referer": referer or upgraded,
        }
        try:
            response = client.get(upgraded, headers=headers, timeout=12.0)
        except Exception:
            continue

        if response.status_code in (401, 403):
            return VerifiedImage(
                url=upgraded,
                score=score_image_url(upgraded),
                downloadable=False,
            )
        if response.status_code >= 400:
            continue

        candidate_body = response.content or b""
        sniffed = _sniff_image_type(
            upgraded, candidate_body, response.headers.get("content-type", "")
        )
        if not sniffed:
            continue
        # Keep the largest successful decodeable body across Accept variants.
        if len(candidate_body) >= len(body):
            body = candidate_body
            content_type = sniffed
            final_url = str(response.url) if response.url else upgraded
        if len(body) >= MIN_IMAGE_BYTES:
            break

    if not content_type or len(body) < MIN_IMAGE_BYTES:
        return None
    if final_url.lower().endswith((".ico", ".svg", ".gif")):
        return None

    width, height = _read_dimensions(body)
    if width and width < MIN_WIDTH:
        return None
    if width and height:
        aspect = width / max(height, 1)
        # Extreme banners / pixels
        if aspect > 4.5 or aspect < 0.35:
            return None

    score = score_image_url(final_url, width=width, height=height)
    return VerifiedImage(
        url=final_url,
        width=width,
        height=height,
        content_type=content_type,
        body=body,
        score=score,
        downloadable=True,
    )


def pick_best_images(
    client: httpx.Client,
    candidates: list[str],
    *,
    referer: Optional[str] = None,
    max_check: int = MAX_VERIFY_CANDIDATES,
) -> tuple[Optional[VerifiedImage], Optional[VerifiedImage]]:
    """Verify/rank candidates. Returns (best, fallback)."""
    seen: set[str] = set()
    ordered: list[str] = []
    for raw in candidates:
        for variant in image_url_variants(raw or "", referer):
            if variant in seen or is_generic_publisher_image_url(variant):
                continue
            seen.add(variant)
            ordered.append(variant)

    # Prefer higher URL-heuristic scores first to save verify budget.
    ordered.sort(key=lambda u: score_image_url(u), reverse=True)

    downloadable: list[VerifiedImage] = []
    blocked: list[VerifiedImage] = []
    for url in ordered[:max_check]:
        result = verify_image_url(client, url, referer=referer)
        if result is None:
            continue
        if result.downloadable:
            downloadable.append(result)
        else:
            blocked.append(result)

    downloadable.sort(key=lambda item: item.score, reverse=True)
    blocked.sort(key=lambda item: item.score, reverse=True)
    pool = downloadable or blocked
    if not pool:
        return None, None
    best = pool[0]
    fallback = pool[1] if len(pool) > 1 else None
    return best, fallback


def collect_page_candidates(
    client: httpx.Client,
    page_url: str,
    *,
    seed_urls: Optional[list[str]] = None,
) -> list[str]:
    """Seed URLs + page scrape (+ AMP) candidate list."""
    candidates: list[str] = []
    seen: set[str] = set()

    def add(url: Optional[str]) -> None:
        if not url:
            return
        for variant in image_url_variants(url, page_url):
            if variant in seen or is_generic_publisher_image_url(variant):
                continue
            seen.add(variant)
            candidates.append(variant)

    for seed in seed_urls or []:
        add(seed)

    media = fetch_page_media(client, page_url)
    for url in media.image_urls:
        add(url)
    if media.poster_url:
        add(media.poster_url)

    return candidates


def to_webp_bytes(raw: bytes, content_type: str, width: int = 1200) -> bytes:
    try:
        from PIL import Image

        image = Image.open(BytesIO(raw))
        image.load()
        if image.width > width:
            ratio = width / float(image.width)
            height = max(1, int(image.height * ratio))
            image = image.resize((width, height), Image.Resampling.LANCZOS)
        if image.mode not in ("RGB", "L"):
            image = image.convert("RGB")
        out = BytesIO()
        image.save(out, format="WEBP", quality=82, method=4)
        return out.getvalue()
    except Exception:
        return raw


def mirror_hero_bytes(article_id: str, body: bytes, content_type: str = "image/jpeg") -> Optional[str]:
    """Upload verified hero bytes to R2/S3. Returns public URL or None."""
    if not storage_enabled() or not body or not article_id:
        return None
    webp = to_webp_bytes(body, content_type)
    key = f"heroes/{article_id}.webp"
    return upload_bytes(webp, key, content_type="image/webp")


def warm_hero_image_cache(
    article_id: str,
    body: bytes,
    content_type: str = "image/jpeg",
    widths: tuple[int, ...] = (720, 1080),
) -> int:
    """Pre-encode common feed widths into Redis so first swipe avoids PIL cold path."""
    if not body or not article_id:
        return 0
    from image_cache import set_cached_image

    warmed = 0
    for width in widths:
        try:
            encoded = to_webp_bytes(body, content_type, width=width)
            if encoded:
                set_cached_image(article_id, width, encoded, "webp")
                warmed += 1
        except Exception:
            continue
    return warmed


def apply_hero_to_article(
    article,
    best: VerifiedImage,
    fallback: Optional[VerifiedImage] = None,
) -> Optional[str]:
    """Write best/fallback URLs onto an article row; mirror when downloadable."""
    article.image_url = best.url
    if fallback and fallback.url != best.url:
        article.thumbnail_url = fallback.url
    elif not getattr(article, "thumbnail_url", None):
        article.thumbnail_url = best.url
    if not getattr(article, "poster_url", None):
        article.poster_url = best.url
    if best.width and best.height:
        try:
            article.image_aspect_ratio = round(best.width / float(best.height), 4)
        except Exception:
            pass

    hosted = None
    if best.downloadable and best.body:
        hosted = mirror_hero_bytes(article.id, best.body, best.content_type)
        if hosted:
            article.hosted_image_url = hosted
        try:
            warm_hero_image_cache(article.id, best.body, best.content_type)
        except Exception:
            pass
    return hosted


def resolve_and_apply_hero(
    client: httpx.Client,
    article,
    *,
    seed_urls: Optional[list[str]] = None,
) -> Optional[str]:
    """Collect → verify → rank → apply. Returns chosen image_url or None."""
    if getattr(article, "license", None) == "MetadataOnly":
        return None

    seeds = list(seed_urls or [])
    for attr in ("image_url", "thumbnail_url", "poster_url", "hosted_image_url"):
        value = getattr(article, attr, None)
        if value:
            seeds.append(str(value))

    page_url = getattr(article, "original_url", None) or ""
    candidates = collect_page_candidates(client, page_url, seed_urls=seeds)
    best, fallback = pick_best_images(client, candidates, referer=page_url)
    if best is None:
        return None
    apply_hero_to_article(article, best, fallback)
    return best.url
