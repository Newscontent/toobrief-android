"""In-feed video: ffmpeg preview generation and hosted URL resolution."""

from __future__ import annotations

import logging
import os
import shutil
import subprocess
from pathlib import Path
from typing import Optional
from urllib.parse import urlparse

import httpx
from sqlalchemy.orm import Session

from media_config import article_video_public_url, public_api_configured
from media_storage import upload_file
from models import ArticleRow

logger = logging.getLogger("trusted_news.video")

VIDEO_PREVIEW_SECONDS = max(5, int(os.getenv("VIDEO_PREVIEW_SECONDS", "30")))
VIDEO_CACHE_DIR = Path(os.getenv("VIDEO_CACHE_DIR", "/tmp/eyenewz-videos"))
FFMPEG_BIN = os.getenv("FFMPEG_BIN", "ffmpeg")


def ffmpeg_available() -> bool:
    return shutil.which(FFMPEG_BIN) is not None


def _is_youtube(url: str) -> bool:
    host = urlparse(url).netloc.lower()
    return "youtube.com" in host or "youtu.be" in host


def transcode_preview(source_url: str, output_path: Path) -> bool:
    """Create a short muted MP4 preview suitable for in-feed autoplay."""
    if not ffmpeg_available():
        logger.warning("ffmpeg not available; skipping video transcode")
        return False
    output_path.parent.mkdir(parents=True, exist_ok=True)
    command = [
        FFMPEG_BIN,
        "-y",
        "-hide_banner",
        "-loglevel",
        "error",
        "-i",
        source_url,
        "-t",
        str(VIDEO_PREVIEW_SECONDS),
        "-an",
        "-vf",
        "scale=-2:720",
        "-c:v",
        "libx264",
        "-preset",
        "veryfast",
        "-movflags",
        "+faststart",
        str(output_path),
    ]
    try:
        result = subprocess.run(
            command,
            capture_output=True,
            text=True,
            timeout=180,
            check=False,
        )
        if result.returncode != 0:
            logger.warning("ffmpeg failed: %s", result.stderr.strip()[:500])
            return False
        return output_path.exists() and output_path.stat().st_size > 0
    except Exception as exc:
        logger.warning("ffmpeg transcode error: %s", exc)
        return False


def ensure_hosted_video(
    session: Session,
    client: httpx.Client,
    article: ArticleRow,
) -> Optional[str]:
    """
    Return a stable hosted playback URL.
    Order: existing hosted URL -> S3 object -> local cache file served by API -> source redirect.
    """
    if getattr(article, "hosted_video_url", None):
        return article.hosted_video_url

    source = (article.video_url or "").strip()
    if not source:
        return None
    if _is_youtube(source) or (article.video_mime_type or "").endswith("youtube"):
        return source

    cache_file = VIDEO_CACHE_DIR / f"{article.id}.mp4"
    if cache_file.exists() and cache_file.stat().st_size > 0:
        hosted = (
            article_video_public_url(article.id) if public_api_configured() else None
        )
        if hosted:
            article.hosted_video_url = hosted
            session.commit()
        return hosted or source

    if not transcode_preview(source, cache_file):
        return source

    s3_key = f"videos/{article.id}.mp4"
    uploaded = upload_file(cache_file, s3_key, content_type="video/mp4")
    if uploaded:
        article.hosted_video_url = uploaded
        session.commit()
        return uploaded

    if public_api_configured():
        hosted = article_video_public_url(article.id)
        article.hosted_video_url = hosted
        session.commit()
        return hosted

    return source


def resolve_playback_target(article: ArticleRow) -> Optional[str]:
    if getattr(article, "hosted_video_url", None):
        return article.hosted_video_url
    source = (article.video_url or "").strip()
    if not source:
        return None
    if _is_youtube(source):
        return source
    cache_file = VIDEO_CACHE_DIR / f"{article.id}.mp4"
    if cache_file.exists() and cache_file.stat().st_size > 0:
        return str(cache_file)
    return source
