"""Regenerate TooBrief TOB mark across Android + website assets."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

# Prefer in-repo growth master; fall back to local Newscontent copy.
CANDIDATES = [
    Path(r"C:\Users\HARSHAL\Downloads\app\assets\brand\toobrief-logo.png"),
    Path(__file__).resolve().parents[1] / "docs" / "website" / "assets" / "logo.png",
]
ROOT = Path(r"C:\Users\HARSHAL\AndroidStudioProjects\Newscontent")
RED = (242, 4, 17, 255)


def load_src() -> Image.Image:
    for p in CANDIDATES:
        if p.exists():
            print(f"source: {p}")
            return Image.open(p).convert("RGBA")
    raise FileNotFoundError("No TOB logo source found")


def main() -> None:
    img = load_src()
    w, h = img.size
    side = max(w, h)
    square = Image.new("RGBA", (side, side), RED)
    square.paste(img, ((side - w) // 2, (side - h) // 2), img)

    def save_webp(im: Image.Image, path: Path, size: int) -> None:
        out = im.resize((size, size), Image.Resampling.LANCZOS)
        path.parent.mkdir(parents=True, exist_ok=True)
        rgb = Image.new("RGB", out.size, RED[:3])
        rgb.paste(out, mask=out.split()[-1])
        rgb.save(path, "WEBP", quality=95)
        print(f"wrote {path} ({size})")

    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    adaptive = {
        "mipmap-mdpi": 108,
        "mipmap-hdpi": 162,
        "mipmap-xhdpi": 216,
        "mipmap-xxhdpi": 324,
        "mipmap-xxxhdpi": 432,
    }

    res = ROOT / "androidApp" / "src" / "main" / "res"
    for folder, size in densities.items():
        d = res / folder
        save_webp(square, d / "ic_launcher.webp", size)
        save_webp(square, d / "ic_launcher_round.webp", size)

    for folder, size in adaptive.items():
        d = res / folder
        save_webp(square, d / "ic_launcher_foreground.webp", size)
        bg = Image.new("RGB", (size, size), RED[:3])
        bg.save(d / "ic_launcher_background.webp", "WEBP", quality=95)
        print(f"wrote {d / 'ic_launcher_background.webp'} ({size})")

    play = ROOT / "androidApp" / "src" / "main" / "ic_launcher-playstore.png"
    logo512 = square.resize((512, 512), Image.Resampling.LANCZOS)
    rgb512 = Image.new("RGB", (512, 512), RED[:3])
    rgb512.paste(logo512, (0, 0), logo512.split()[-1])
    rgb512.save(play, "PNG")
    print(f"wrote {play}")

    drawable = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)
    logo_png = drawable / "tob_mark.png"
    square.resize((512, 512), Image.Resampling.LANCZOS).save(logo_png, "PNG")
    print(f"wrote {logo_png}")

    web = ROOT / "docs" / "website" / "assets"
    web.mkdir(parents=True, exist_ok=True)
    web_rgb = square.resize((512, 512), Image.Resampling.LANCZOS).convert("RGB")
    web_rgb.save(web / "logo.png", "PNG")
    web_rgb.save(web / "logo.jpg", "JPEG", quality=95)
    web_rgb.resize((192, 192), Image.Resampling.LANCZOS).save(web / "icon.png", "PNG")
    web_rgb.resize((180, 180), Image.Resampling.LANCZOS).save(
        web / "apple-touch-icon.png", "PNG"
    )
    web_rgb.resize((32, 32), Image.Resampling.LANCZOS).save(web / "favicon-32.png", "PNG")

    # Feature / OG style banner
    og = Image.new("RGB", (1200, 630), RED[:3])
    mark = square.resize((280, 280), Image.Resampling.LANCZOS).convert("RGB")
    og.paste(mark, (64, 175))
    draw = ImageDraw.Draw(og)
    try:
        font = ImageFont.truetype("arialbd.ttf", 96)
        font_sm = ImageFont.truetype("arial.ttf", 36)
    except OSError:
        font = ImageFont.load_default()
        font_sm = font
    draw.text((400, 230), "TooBrief", fill=(255, 255, 255), font=font)
    draw.text(
        (400, 340),
        "60-word news briefs · India",
        fill=(255, 255, 255),
        font=font_sm,
    )
    og.save(web / "og-image.png", "PNG")

    svg = f"""<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 192 192" role="img" aria-label="TooBrief">
  <rect width="192" height="192" fill="#{RED[0]:02x}{RED[1]:02x}{RED[2]:02x}"/>
  <text x="96" y="118" text-anchor="middle" font-family="Arial Black, Helvetica Neue, Arial, sans-serif" font-size="72" font-weight="900" fill="#FFFFFF" letter-spacing="-2">TOB</text>
</svg>
"""
    (web / "logo.svg").write_text(svg, encoding="utf-8")
    print("wrote website logos + og-image + svg")


if __name__ == "__main__":
    main()
