"""Feed quality gates: real hero images + freshness (Inshorts-style card UX)."""

from __future__ import annotations

import os
import time

from image_resolver import is_generic_publisher_image_url

# Product rule (hard): feed is image posts only. Env cannot disable this.
FEED_REQUIRE_HERO_IMAGE = True
# Prefer latest stories (hours). Default 72h — old high-rank cards were crowding the feed.
FEED_MAX_AGE_HOURS = max(6, int(os.getenv("FEED_MAX_AGE_HOURS", "72")))


def feed_cutoff_ms(now_ms: int | None = None) -> int:
    now = now_ms if now_ms is not None else int(time.time() * 1000)
    return now - FEED_MAX_AGE_HOURS * 3_600_000


def has_real_hero_image(row) -> bool:
    """True when the article has a usable story photo (not empty / logo / default OG)."""
    for attr in ("hosted_image_url", "image_url", "poster_url", "thumbnail_url"):
        url = getattr(row, attr, None)
        if url and str(url).strip() and not is_generic_publisher_image_url(str(url)):
            return True
    return False


def apply_feed_quality_filters(rows: list) -> list:
    """Drop imageless rows after DB fetch. Always on — image posts only."""
    return [row for row in rows if has_real_hero_image(row)]
