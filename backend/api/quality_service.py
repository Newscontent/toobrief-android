"""Quality checks and auto-publish vs admin-review rules."""

import os
import re
from dataclasses import dataclass

from models import ArticleRow

AUTO_PUBLISH_MODE = os.getenv("AUTO_PUBLISH_MODE", "balanced").strip().lower()
AUTO_PUBLISH_THRESHOLD = float(os.getenv("AUTO_PUBLISH_THRESHOLD", "0.75"))

SENSITIVE_CATEGORIES = {
    "Crime",
    "War",
    "Religion",
}

CLICKBAIT_PATTERNS = (
    r"you won'?t believe",
    r"shocking",
    r"what happened next",
    r"one weird trick",
    r"doctors hate",
    r"breaking:",
)


@dataclass(frozen=True)
class QualityResult:
    score: float
    auto_publish: bool
    reasons: list[str]
    ai_confidence: float


def evaluate_article(article: ArticleRow) -> QualityResult:
    reasons: list[str] = []
    score = 1.0

    if not article.headline or len(article.headline.strip()) < 8:
        score -= 0.4
        reasons.append("short_headline")

    if not article.original_url.startswith(("http://", "https://")):
        score -= 0.5
        reasons.append("invalid_url")

    if (
        article.license == "LicensedSummary"
        and len((article.summary or "").split()) < 8
    ):
        score -= 0.2
        reasons.append("weak_summary")

    if not article.image_url:
        score -= 0.1
        reasons.append("missing_image")
    else:
        from image_resolver import is_generic_publisher_image_url

        if is_generic_publisher_image_url(article.image_url):
            score -= 0.1
            reasons.append("missing_image")

    headline_lower = article.headline.lower()
    if any(re.search(pattern, headline_lower) for pattern in CLICKBAIT_PATTERNS):
        score -= 0.25
        reasons.append("clickbait")

    if article.category in SENSITIVE_CATEGORIES:
        score -= 0.2
        reasons.append("sensitive_category")

    ai_confidence = max(0.0, min(1.0, score))
    # Never auto-publish cards without a real story photo.
    blocks_auto = {"invalid_url", "short_headline", "missing_image"}
    if AUTO_PUBLISH_MODE != "aggressive":
        blocks_auto.add("sensitive_category")
    auto_publish = score >= AUTO_PUBLISH_THRESHOLD and not any(
        reason in reasons for reason in blocks_auto
    )
    if not auto_publish and "sensitive_category" in reasons:
        reasons.append("needs_admin_review")

    return QualityResult(
        score=score,
        auto_publish=auto_publish,
        reasons=reasons,
        ai_confidence=ai_confidence,
    )
