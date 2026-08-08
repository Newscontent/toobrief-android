"""Download, trim, and host short in-feed video clips (EyeNewz shorts)."""

from __future__ import annotations

import logging
import os
import re
import subprocess
import tempfile
from dataclasses import dataclass
from pathlib import Path
from typing import Optional
from urllib.parse import urlparse

import httpx
from sqlalchemy import desc
from sqlalchemy.orm import Session

from models import ArticleRow

logger = logging.getLogger("trusted_news.video")

VIDEO_PROCESSING_ENABLED = os.getenv("VIDEO_PROCESSING_ENABLED", "true").lower() in {
    "1",
    "true",
    "yes",
}
VIDEO_CLIP_MAX_SECONDS = max(3, int(os.getenv("VIDEO_CLIP_MAX_SECONDS", "10")))
VIDEO_MAX_FEED_DURATION_MS = max(
    5_000, int(os.getenv("VIDEO_MAX_FEED_DURATION_MS", "15000"))
)
MEDIA_STORAGE_DIR = Path(os.getenv("MEDIA_STORAGE_DIR", "/var/lib/trusted_news/media"))
PUBLIC_API_BASE_URL = os.getenv("PUBLIC_API_BASE_URL", "").strip()
S3_BUCKET = os.getenv("S3_BUCKET", "").strip()
S3_ENDPOINT_URL = os.getenv("S3_ENDPOINT_URL", "").strip() or None
S3_PUBLIC_BASE_URL = os.getenv("S3_PUBLIC_BASE_URL", "").strip()
S3_ACCESS_KEY_ID = os.getenv("S3_ACCESS_KEY_ID", "").strip()
S3_SECRET_ACCESS_KEY = os.getenv("S3_SECRET_ACCESS_KEY", "").strip()
S3_REGION = os.getenv("S3_REGION", "auto").strip()

YOUTUBE_RE = re.compile(
    r"(?:youtube\.com/(?:watch\?v=|embed/|shorts/)|youtu\.be/)([A-Za-z0-9_-]{6,})",
    re.IGNORECASE,
)
DOWNLOAD_USER_AGENT = "Mozilla/5.0 (compatible; EyeNewzBot/1.0; +https://eyenewz.com)"


@dataclass(frozen=True)
class ProcessedVideo:
    local_path: Path
    duration_ms: int
    hosted_url: str


def is_gif_url(url: str) -> bool:
    lowered = url.lower().split("?", 1)[0]
    return lowered.endswith(".gif")


def is_youtube_url(url: str) -> bool:
    return bool(YOUTUBE_RE.search(url or ""))


def is_processable_video_url(url: str) -> bool:
    if not url or not url.startswith(("http://", "https://")):
        return False
    if is_youtube_url(url):
        return False
    lowered = url.lower().split("?", 1)[0]
    return (
        lowered.endswith((".mp4", ".webm", ".mov", ".m3u8", ".gif"))
        or ".m3u8" in lowered
    )


def promote_gif_media(article: ArticleRow) -> bool:
    """Treat animated GIF hero images as video stories for clip processing."""
    if article.media_type == "video" and article.video_url:
        return False
    for url in (article.image_url, article.poster_url, article.thumbnail_url):
        if url and is_gif_url(url):
            if not article.source_video_url:
                article.source_video_url = url
            article.video_url = url
            article.media_type = "video"
            article.video_mime_type = "image/gif"
            if not article.poster_url:
                article.poster_url = article.image_url
            return True
    return False


def local_video_path(article_id: str) -> Path:
    MEDIA_STORAGE_DIR.mkdir(parents=True, exist_ok=True)
    return MEDIA_STORAGE_DIR / f"{article_id}.mp4"


def build_hosted_video_url(article_id: str) -> str:
    if S3_PUBLIC_BASE_URL and S3_BUCKET:
        return f"{S3_PUBLIC_BASE_URL.rstrip('/')}/videos/{article_id}.mp4"
    if PUBLIC_API_BASE_URL:
        return f"{PUBLIC_API_BASE_URL.rstrip('/')}/v1/articles/{article_id}/video"
    return f"/v1/articles/{article_id}/video"


def video_eligible_for_feed(row: ArticleRow) -> bool:
    if (row.media_type or "image") != "video" or not row.video_url:
        return False
    duration = getattr(row, "video_duration_ms", None)
    if duration and duration > VIDEO_MAX_FEED_DURATION_MS:
        return False
    return True


def _run_command(command: list[str]) -> bool:
    try:
        subprocess.run(
            command,
            check=True,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )
        return True
    except (subprocess.CalledProcessError, FileNotFoundError) as exc:
        logger.warning("Command failed (%s): %s", exc, " ".join(command))
        return False


def probe_duration_ms(path: Path) -> Optional[int]:
    if not path.exists():
        return None
    try:
        result = subprocess.run(
            [
                "ffprobe",
                "-v",
                "error",
                "-show_entries",
                "format=duration",
                "-of",
                "default=noprint_wrappers=1:nokey=1",
                str(path),
            ],
            check=True,
            capture_output=True,
            text=True,
        )
        seconds = float(result.stdout.strip())
        return max(0, int(seconds * 1000))
    except (subprocess.CalledProcessError, FileNotFoundError, ValueError):
        return None


def transcode_clip(source_path: Path, output_path: Path, max_seconds: int) -> bool:
    output_path.parent.mkdir(parents=True, exist_ok=True)
    return _run_command(
        [
            "ffmpeg",
            "-y",
            "-i",
            str(source_path),
            "-t",
            str(max_seconds),
            "-an",
            "-c:v",
            "libx264",
            "-preset",
            "veryfast",
            "-movflags",
            "+faststart",
            "-pix_fmt",
            "yuv420p",
            "-vf",
            "scale=trunc(iw/2)*2:trunc(ih/2)*2",
            str(output_path),
        ]
    )


def download_source(client: httpx.Client, url: str, destination: Path) -> bool:
    try:
        response = client.get(
            url,
            headers={"User-Agent": DOWNLOAD_USER_AGENT, "Accept": "*/*"},
            timeout=45.0,
        )
        response.raise_for_status()
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(response.content)
        return destination.stat().st_size > 0
    except Exception as exc:
        logger.warning("Video download failed for %s: %s", url, exc)
        return False


def upload_to_object_storage(local_path: Path, article_id: str) -> Optional[str]:
    if not S3_BUCKET:
        return None
    try:
        import boto3

        client_kwargs: dict = {}
        if S3_ENDPOINT_URL:
            client_kwargs["endpoint_url"] = S3_ENDPOINT_URL
        if S3_REGION:
            client_kwargs["region_name"] = S3_REGION
        if S3_ACCESS_KEY_ID and S3_SECRET_ACCESS_KEY:
            client_kwargs["aws_access_key_id"] = S3_ACCESS_KEY_ID
            client_kwargs["aws_secret_access_key"] = S3_SECRET_ACCESS_KEY

        s3 = boto3.client("s3", **client_kwargs)
        key = f"videos/{article_id}.mp4"
        s3.upload_file(
            str(local_path),
            S3_BUCKET,
            key,
            ExtraArgs={
                "ContentType": "video/mp4",
                "CacheControl": "public, max-age=86400",
            },
        )
        if S3_PUBLIC_BASE_URL:
            return f"{S3_PUBLIC_BASE_URL.rstrip('/')}/{key}"
        parsed = urlparse(S3_ENDPOINT_URL or "")
        if parsed.netloc:
            return f"{parsed.scheme}://{S3_BUCKET}.{parsed.netloc}/{key}"
        return f"https://{S3_BUCKET}.s3.amazonaws.com/{key}"
    except Exception as exc:
        logger.warning("S3 upload failed for %s: %s", article_id, exc)
        return None


def process_article_video(
    session: Session,
    client: httpx.Client,
    article: ArticleRow,
) -> Optional[ProcessedVideo]:
    if not VIDEO_PROCESSING_ENABLED:
        return None
    if article.hosted_video_url:
        return None

    source_url = article.source_video_url or article.video_url
    if not source_url or not is_processable_video_url(source_url):
        return None

    output_path = local_video_path(article.id)
    if output_path.exists() and output_path.stat().st_size > 0:
        duration_ms = probe_duration_ms(output_path) or 0
        hosted_url = article.hosted_video_url or build_hosted_video_url(article.id)
        return ProcessedVideo(output_path, duration_ms, hosted_url)

    with tempfile.TemporaryDirectory(prefix="video_ingest_") as temp_dir:
        temp_input = Path(temp_dir) / "source"
        suffix = (
            ".gif"
            if is_gif_url(source_url)
            else Path(urlparse(source_url).path).suffix or ".mp4"
        )
        temp_input = temp_input.with_suffix(suffix)
        if not download_source(client, source_url, temp_input):
            return None
        if not transcode_clip(temp_input, output_path, VIDEO_CLIP_MAX_SECONDS):
            return None

    duration_ms = probe_duration_ms(output_path)
    if not duration_ms:
        duration_ms = VIDEO_CLIP_MAX_SECONDS * 1000

    hosted_url = upload_to_object_storage(
        output_path, article.id
    ) or build_hosted_video_url(article.id)

    if not article.source_video_url:
        article.source_video_url = source_url
    article.hosted_video_url = hosted_url
    article.video_url = hosted_url
    article.video_mime_type = "video/mp4"
    article.media_type = "video"
    article.video_duration_ms = min(duration_ms, VIDEO_CLIP_MAX_SECONDS * 1000)
    session.commit()

    return ProcessedVideo(output_path, article.video_duration_ms, hosted_url)


def process_pending_videos(
    session: Session,
    client: Optional[httpx.Client] = None,
    limit: int = 20,
) -> int:
    if not VIDEO_PROCESSING_ENABLED:
        return 0

    own_client = client is None
    http = client or httpx.Client(timeout=45.0, follow_redirects=True)
    processed = 0
    try:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "published")
            .filter(ArticleRow.media_type == "video")
            .filter(ArticleRow.video_url.isnot(None))
            .filter(ArticleRow.hosted_video_url.is_(None))
            .order_by(desc(ArticleRow.published_at_epoch_millis))
            .limit(limit * 3)
            .all()
        )
        for row in rows:
            if processed >= limit:
                break
            promote_gif_media(row)
            source_url = row.source_video_url or row.video_url
            if not source_url or not is_processable_video_url(source_url):
                continue
            if process_article_video(session, http, row):
                processed += 1
    finally:
        if own_client:
            http.close()
    return processed
