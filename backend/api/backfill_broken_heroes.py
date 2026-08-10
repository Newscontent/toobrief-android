#!/usr/bin/env python3
"""Universal hero heal: repair dead image URLs for ALL publishers.

For each published article (newest first):
  1. Expand stored URL variants (original + upgraded)
  2. If none download, re-scrape the article page
  3. Persist the working URL and attempt R2 mirror
  4. Invalidate per-article image cache

Usage (inside API container):
  python backfill_broken_heroes.py [--limit 300]
"""

from __future__ import annotations

import argparse
import os
import sys

import httpx

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from feed_cache import invalidate_feed_cache
from feed_quality import has_real_hero_image
from hero_image import resolve_and_apply_hero, verify_image_url
from image_cache import invalidate_article_image
from image_resolver import (
    IMAGE_FETCH_USER_AGENT,
    image_url_variants,
    is_generic_publisher_image_url,
)
from models import ArticleRow, create_session_factory


def _url_is_live(client: httpx.Client, url: str, referer: str) -> str | None:
    for variant in image_url_variants(url, referer):
        verified = verify_image_url(client, variant, referer=referer or None)
        if verified and verified.downloadable and verified.url:
            return verified.url
    return None


def main() -> int:
    parser = argparse.ArgumentParser(description="Universal broken-hero backfill")
    parser.add_argument("--limit", type=int, default=300)
    args = parser.parse_args()

    database_url = os.environ.get("DATABASE_URL")
    if not database_url:
        print("DATABASE_URL is required", file=sys.stderr)
        return 1

    SessionLocal = create_session_factory(database_url)
    checked = 0
    fixed = 0
    skipped = 0

    with SessionLocal() as session, httpx.Client(
        timeout=25.0,
        follow_redirects=True,
        headers={"User-Agent": IMAGE_FETCH_USER_AGENT},
    ) as client:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "published")
            .filter(ArticleRow.license == "LicensedSummary")
            .order_by(ArticleRow.published_at_epoch_millis.desc())
            .limit(max(args.limit, 1))
            .all()
        )
        for row in rows:
            checked += 1
            referer = row.original_url or ""
            image = (row.image_url or "").strip()
            hosted = (getattr(row, "hosted_image_url", None) or "").strip()

            needs = False
            if not has_real_hero_image(row):
                needs = True
            elif image and is_generic_publisher_image_url(image):
                needs = True
            elif image:
                live = _url_is_live(client, image, referer)
                if not live:
                    needs = True
                elif live != image:
                    row.image_url = live
                    needs = True
                elif not hosted:
                    needs = True  # attempt mirror
            else:
                needs = True

            if not needs:
                skipped += 1
                continue

            before = row.image_url
            try:
                resolved = resolve_and_apply_hero(client, row)
            except Exception as exc:
                print(f"WARN {row.id[:12]} {exc}")
                session.rollback()
                continue

            if resolved or row.image_url != before:
                invalidate_article_image(row.id)
                fixed += 1
                print(
                    f"OK {row.id[:12]} hosted={bool(getattr(row, 'hosted_image_url', None))} "
                    f"{(row.headline or '')[:48]}"
                )
                session.commit()
            else:
                session.commit()

    invalidate_feed_cache()
    print(f"done checked={checked} fixed={fixed} skipped_ok={skipped}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
