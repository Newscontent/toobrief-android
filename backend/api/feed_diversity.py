"""Feed-level cluster and topic diversity."""

import os
from collections import defaultdict, deque

from models import ArticleRow

CLUSTER_DEDUP_TOP_N = max(10, int(os.getenv("CLUSTER_DEDUP_TOP_N", "50")))


def apply_cluster_dedup(
    rows: list[ArticleRow], top_n: int = CLUSTER_DEDUP_TOP_N
) -> list[ArticleRow]:
    """Keep at most one article per cluster in the top N positions."""
    if not rows:
        return rows
    seen_clusters: set[str] = set()
    result: list[ArticleRow] = []
    deferred: list[ArticleRow] = []

    for index, row in enumerate(rows):
        cluster_id = row.cluster_id or ""
        if index < top_n and cluster_id and cluster_id in seen_clusters:
            deferred.append(row)
            continue
        if index < top_n and cluster_id:
            seen_clusters.add(cluster_id)
        result.append(row)

    return result + deferred


def apply_topic_diversity(
    rows: list[ArticleRow], limit: int | None = None
) -> list[ArticleRow]:
    """Round-robin across categories to avoid topic clumping."""
    if len(rows) < 3:
        return rows
    target = limit or len(rows)
    queues: dict[str, deque[ArticleRow]] = defaultdict(deque)
    for row in rows:
        queues[row.category].append(row)

    categories = list(queues.keys())
    mixed: list[ArticleRow] = []
    while len(mixed) < target:
        picked = False
        for category in categories:
            if len(mixed) >= target:
                break
            queue = queues[category]
            if queue:
                mixed.append(queue.popleft())
                picked = True
        if not picked:
            break

    if len(mixed) < target:
        seen = {row.id for row in mixed}
        for row in rows:
            if len(mixed) >= target:
                break
            if row.id not in seen:
                mixed.append(row)
                seen.add(row.id)
    return mixed


def demote_seen_articles(
    rows: list[ArticleRow],
    seen_ids: set[str],
) -> list[ArticleRow]:
    """Move recently seen/learned stories to the end; keep them if the feed is thin."""
    if not rows or not seen_ids:
        return rows
    fresh: list[ArticleRow] = []
    demoted: list[ArticleRow] = []
    for row in rows:
        if row.id in seen_ids:
            demoted.append(row)
        else:
            fresh.append(row)
    return fresh + demoted
