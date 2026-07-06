"""Optional embedding-based headline deduplication."""

import os

EMBEDDING_DEDUP_ENABLED = os.getenv("EMBEDDING_DEDUP_ENABLED", "false").lower() in {
    "1",
    "true",
    "yes",
}
SIMILARITY_THRESHOLD = 0.92


def embedding_dedup_enabled() -> bool:
    return EMBEDDING_DEDUP_ENABLED


def is_embedding_duplicate(_headline: str, _candidates: list[str]) -> bool:
    """Placeholder for pgvector embedding dedup when EMBEDDING_DEDUP_ENABLED=true."""
    return False
