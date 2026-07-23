"""Category and publisher image fallbacks for articles without hero images."""

from __future__ import annotations

from io import BytesIO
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
    """Remote placeholder URL (legacy). Prefer category_placeholder_bytes on the hot path."""
    color = CATEGORY_COLORS.get(category, DEFAULT_CATEGORY_COLOR)
    label = category.replace("_", " ")
    safe_label = quote(label[:24])
    height = max(360, int(width * 2 / 3))
    return (
        f"https://placehold.co/{width}x{height}/{color}/FFFFFF/png"
        f"?text={safe_label}&font=montserrat"
    )


def _hex_to_rgb(hex_color: str) -> tuple[int, int, int]:
    raw = (hex_color or DEFAULT_CATEGORY_COLOR).lstrip("#")
    if len(raw) != 6:
        raw = DEFAULT_CATEGORY_COLOR
    return int(raw[0:2], 16), int(raw[2:4], 16), int(raw[4:6], 16)


def category_placeholder_bytes(category: str, width: int = 720) -> bytes:
    """Generate a local category image so the proxy never waits on placehold.co."""
    width = max(240, min(1440, int(width or 720)))
    height = max(360, int(width * 2 / 3))
    color = CATEGORY_COLORS.get(category or "", DEFAULT_CATEGORY_COLOR)
    rgb = _hex_to_rgb(color)
    label = (category or "News").replace("_", " ")
    display = ""
    for i, ch in enumerate(label):
        if i > 0 and ch.isupper() and not label[i - 1].isspace():
            display += " "
        display += ch
    display = display.strip()[:28] or "News"

    try:
        from PIL import Image, ImageDraw, ImageFont

        image = Image.new("RGB", (width, height), rgb)
        draw = ImageDraw.Draw(image)
        try:
            font = ImageFont.truetype(
                "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                size=max(28, width // 18),
            )
        except OSError:
            font = ImageFont.load_default()

        bbox = draw.textbbox((0, 0), display, font=font)
        text_w = bbox[2] - bbox[0]
        text_h = bbox[3] - bbox[1]
        x = max(0, (width - text_w) // 2)
        y = max(0, (height - text_h) // 2)
        draw.text((x, y), display, fill=(255, 255, 255), font=font)

        out = BytesIO()
        image.save(out, format="WEBP", quality=80, method=4)
        return out.getvalue()
    except Exception:
        return _solid_png_bytes(width, height, rgb)


def _solid_png_bytes(width: int, height: int, rgb: tuple[int, int, int]) -> bytes:
    """Minimal solid-color PNG when Pillow is unavailable."""
    import struct
    import zlib

    def chunk(tag: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    # Cap size so pure-Python encode stays cheap without Pillow.
    width = min(width, 480)
    height = min(height, 320)
    r, g, b = rgb
    raw = b"".join(b"\x00" + bytes([r, g, b]) * width for _ in range(height))
    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(raw, 6))
        + chunk(b"IEND", b"")
    )