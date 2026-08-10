#!/usr/bin/env python3
"""One-shot: re-resolve heroes for published rows with missing/broken images.

Usage (inside API container):
  python backfill_heroes.py [--limit 100]
"""

from __future__ import annotations

import argparse
import os
import sys

import httpx

# Allow running as `python backfill_heroes.py` from /app
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from feed_cache import invalidate_feed_cache
from image_cache import invalidate_article_image
from image_resolver import is_generic_publisher_image_url
from ingest import resolve_article_image_url
from models import ArticleRow, create_session_factory


def main() -> int:
    parser = argparse.ArgumentParser(description="Backfill article hero images")
    parser.add_argument("--limit", type=int, default=100)
    args = parser.parse_args()

    database_url = os.environ.get("DATABASE_URL")
    if not database_url:
        print("DATABASE_URL is required", file=sys.stderr)
        return 1

    SessionLocal = create_session_factory(database_url)
    updated = 0
    checked = 0
    cleared = 0

    with SessionLocal() as session, httpx.Client(
        timeout=30.0, follow_redirects=True
    ) as client:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "published")
            .filter(ArticleRow.license == "LicensedSummary")
            .order_by(ArticleRow.published_at_epoch_millis.desc())
            .limit(max(args.limit * 2, args.limit))
            .all()
        )
        for row in rows:
            if updated >= args.limit:
                break
            checked += 1
            before = row.image_url
            before_hosted = getattr(row, "hosted_image_url", None)
            needs = (
                not before
                or is_generic_publisher_image_url(before)
                or not before_hosted
            )
            if not needs and before:
                # Still re-verify; resolve clears dead URLs.
                needs = True
            if not needs:
                continue

            resolved = resolve_article_image_url(session, client, row)
            after = row.image_url
            after_hosted = getattr(row, "hosted_image_url", None)

            if not after and before:
                # Dead hero with no replacement — drop from feed quality path.
                row.image_url = None
                row.thumbnail_url = None
                if (row.media_type or "image") != "video":
                    row.poster_url = None
                invalidate_article_image(row.id)
                cleared += 1
                session.commit()
                continue

            if after != before or after_hosted != before_hosted:
                session.commit()
                invalidate_article_image(row.id)
                updated += 1
                print(
                    f"OK {row.id[:12]} hosted={bool(after_hosted)} "
                    f"{(row.headline or '')[:50]}"
                )

    invalidate_feed_cache()
    print(f"done checked={checked} updated={updated} cleared={cleared}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
