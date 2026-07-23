"""Public URL helpers for hosted media served by the API."""

import os

PUBLIC_API_BASE_URL = os.getenv("PUBLIC_API_BASE_URL", "").strip().rstrip("/")
VIDEO_AUTOPLAY_ENABLED = os.getenv("VIDEO_AUTOPLAY_ENABLED", "true").lower() in {
    "1",
    "true",
    "yes",
}
VIDEO_WIFI_ONLY = os.getenv("VIDEO_WIFI_ONLY", "false").lower() in {
    "1",
    "true",
    "yes",
}


def public_api_configured() -> bool:
    return bool(PUBLIC_API_BASE_URL)


def article_image_public_url(
    article_id: str, width: int = 720, fmt: str = "webp"
) -> str:
    format_name = (fmt or "webp").strip().lower() or "webp"
    if format_name not in {"webp", "jpeg", "jpg", "png"}:
        format_name = "webp"
    if format_name == "jpg":
        format_name = "jpeg"
    base = f"{PUBLIC_API_BASE_URL}/v1/articles/{article_id}/image?w={width}"
    if format_name != "webp":
        return f"{base}&fmt={format_name}"
    return base


def article_video_public_url(article_id: str) -> str:
    return f"{PUBLIC_API_BASE_URL}/v1/articles/{article_id}/video"
