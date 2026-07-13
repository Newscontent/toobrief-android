"""Category and publisher image fallbacks for articles without hero images."""

from __future__ import annotations

from urllib.parse import quote, urlparse

CATEGORY_COLORS: dict[str, str] = {
    "ArtificialIntelligence": "1E3A5F",
    "MachineLearning": "2D4A3E",
    "Programming": "3D3A1E",
    "Cybersecurity": "4A2D3E",
    "Technology": "2D3A4A",
    "Sports": "1B5E20",
    "Bollywood": "880E4F",
    "Business": "1565C0",
    "Finance": "00695C",
    "WorldNews": "4527A0",
    "Science": "283593",
    "GovernmentSchemes": "E65100",
    "Agriculture": "33691E",
    "Entertainment": "AD1457",
}

DEFAULT_CATEGORY_COLOR = "263241"


def publisher_favicon_url(home_url: str) -> str | None:
    parsed = urlparse(home_url or "")
    if not parsed.scheme or not parsed.netloc:
        return None
    return f"{parsed.scheme}://{parsed.netloc}/favicon.ico"


def category_placeholder_url(category: str, width: int = 720) -> str:
    color = CATEGORY_COLORS.get(category, DEFAULT_CATEGORY_COLOR)
    label = category.replace("_", " ")
    safe_label = quote(label[:24])
    height = max(360, int(width * 2 / 3))
    return (
        f"https://placehold.co/{width}x{height}/{color}/FFFFFF/png"
        f"?text={safe_label}&font=montserrat"
    )
