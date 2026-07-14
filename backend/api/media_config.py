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


def article_image_public_url(article_id: str, width: int = 720) -> str:
    return f"{PUBLIC_API_BASE_URL}/v1/articles/{article_id}/image?w={width}"


def article_video_public_url(article_id: str) -> str:
    return f"{PUBLIC_API_BASE_URL}/v1/articles/{article_id}/video"
