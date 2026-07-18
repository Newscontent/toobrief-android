"""Optional Cloudflare R2 / S3 object storage for hosted video previews."""

from __future__ import annotations

import logging
import os
from pathlib import Path
from typing import Optional

logger = logging.getLogger("trusted_news.media_storage")

S3_BUCKET = os.getenv("S3_BUCKET", "").strip()
S3_ENDPOINT_URL = os.getenv("S3_ENDPOINT_URL", "").strip() or None
S3_PUBLIC_BASE_URL = os.getenv("S3_PUBLIC_BASE_URL", "").strip().rstrip("/")
S3_ACCESS_KEY_ID = os.getenv("S3_ACCESS_KEY_ID", "").strip()
S3_SECRET_ACCESS_KEY = os.getenv("S3_SECRET_ACCESS_KEY", "").strip()
S3_REGION = os.getenv("S3_REGION", "auto").strip()


def storage_enabled() -> bool:
    return bool(S3_BUCKET and S3_ACCESS_KEY_ID and S3_SECRET_ACCESS_KEY)


def _client():
    import boto3

    return boto3.client(
        "s3",
        endpoint_url=S3_ENDPOINT_URL,
        aws_access_key_id=S3_ACCESS_KEY_ID,
        aws_secret_access_key=S3_SECRET_ACCESS_KEY,
        region_name=S3_REGION,
    )


def public_object_url(key: str) -> str:
    if S3_PUBLIC_BASE_URL:
        return f"{S3_PUBLIC_BASE_URL}/{key.lstrip('/')}"
    if S3_ENDPOINT_URL and S3_BUCKET:
        return f"{S3_ENDPOINT_URL.rstrip('/')}/{S3_BUCKET}/{key.lstrip('/')}"
    return key


def upload_file(
    local_path: Path, key: str, content_type: str = "video/mp4"
) -> Optional[str]:
    if not storage_enabled():
        return None
    try:
        client = _client()
        client.upload_file(
            str(local_path),
            S3_BUCKET,
            key,
            ExtraArgs={"ContentType": content_type},
        )
        return public_object_url(key)
    except Exception as exc:
        logger.warning("S3 upload failed for %s: %s", key, exc)
        return None


def upload_bytes(
    data: bytes, key: str, content_type: str = "application/octet-stream"
) -> Optional[str]:
    if not storage_enabled():
        return None
    try:
        client = _client()
        client.put_object(
            Bucket=S3_BUCKET,
            Key=key,
            Body=data,
            ContentType=content_type,
        )
        return public_object_url(key)
    except Exception as exc:
        logger.warning("S3 put_object failed for %s: %s", key, exc)
        return None
