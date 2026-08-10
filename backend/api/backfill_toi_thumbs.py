#!/usr/bin/env python3
"""Rewrite broken static.toiimg.com URLs missing /thumb/ and re-mirror heroes.

Usage (inside API container):
  python backfill_toi_thumbs.py [--limit 500]
"""

from __future__ import annotations

import argparse
import os
import sys

import httpx

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from feed_cache import invalidate_feed_cache
from hero_image import resolve_and_apply_hero
from image_cache import invalidate_article_image
from image_resolver import IMAGE_FETCH_USER_AGENT, upgrade_image_url
from models import ArticleRow, create_session_factory


def _needs_toi_repair(url: str | None) -> bool:
    if not url:
        return False
    lowered = url.lower()
    return (
        "static.toiimg.com" in lowered
        and "msid-" in lowered
        and "/thumb/" not in lowered
    )


def _repair_field(row: ArticleRow, attr: str) -> bool:
    current = getattr(row, attr, None)
    if not _needs_toi_repair(current):
        return False
    repaired = upgrade_image_url(str(current))
    if repaired == current:
        return False
    setattr(row, attr, repaired)
    return True


def main() -> int:
    parser = argparse.ArgumentParser(description="Repair TOI /thumb/ hero URLs")
    parser.add_argument("--limit", type=int, default=500)
    args = parser.parse_args()

    database_url = os.environ.get("DATABASE_URL")
    if not database_url:
        print("DATABASE_URL is required", file=sys.stderr)
        return 1

    SessionLocal = create_session_factory(database_url)
    rewritten = 0
    remirrored = 0
    checked = 0

    with SessionLocal() as session, httpx.Client(
        timeout=30.0,
        follow_redirects=True,
        headers={"User-Agent": IMAGE_FETCH_USER_AGENT},
    ) as client:
        rows = (
            session.query(ArticleRow)
            .filter(ArticleRow.publish_status == "published")
            .filter(
                ArticleRow.image_url.ilike("%static.toiimg.com%")
                | ArticleRow.thumbnail_url.ilike("%static.toiimg.com%")
                | ArticleRow.poster_url.ilike("%static.toiimg.com%")
            )
            .order_by(ArticleRow.published_at_epoch_millis.desc())
            .limit(max(args.limit, 1))
            .all()
        )
        for row in rows:
            checked += 1
            changed = False
            for attr in ("image_url", "thumbnail_url", "poster_url"):
                if _repair_field(row, attr):
                    changed = True
            if not changed and not _needs_toi_repair(row.image_url):
                # Already has /thumb/; still try mirror if missing hosted.
                if getattr(row, "hosted_image_url", None):
                    continue

            if changed:
                rewritten += 1

            before_hosted = getattr(row, "hosted_image_url", None)
            try:
                resolve_and_apply_hero(client, row)
            except Exception as exc:
                print(f"WARN {row.id[:12]} resolve failed: {exc}")
                session.rollback()
                continue

            after_hosted = getattr(row, "hosted_image_url", None)
            if changed or after_hosted != before_hosted:
                invalidate_article_image(row.id)
                remirrored += 1
                print(
                    f"OK {row.id[:12]} hosted={bool(after_hosted)} "
                    f"{(row.headline or '')[:50]}"
                )
            session.commit()

    invalidate_feed_cache()
    print(f"done checked={checked} rewritten={rewritten} remirrored={remirrored}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
