#!/usr/bin/env python3
"""Generates the GreenGemCut IDE branding images (icons, splash, installer images) from one gem drawing.

Usage: python3 ide/tools/make_branding.py
Needs Pillow. Writes into ide/product/resources and ide/product/build/images.
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "product" / "resources"
IMAGES = ROOT / "product" / "build" / "images"

# The gem from intellij-plugin/src/main/resources/META-INF/pluginIcon.svg, in a 40 × 40 box.
GEM = [
    ("#2E9E5B", [(12, 6), (28, 6), (36, 15), (20, 35), (4, 15)]),
    ("#6FD69B", [(12, 6), (28, 6), (24, 15), (16, 15)]),
    ("#46B874", [(12, 6), (16, 15), (4, 15)]),
    ("#46B874", [(28, 6), (36, 15), (24, 15)]),
    ("#1F7A44", [(4, 15), (16, 15), (20, 35)]),
    ("#2E9E5B", [(16, 15), (24, 15), (20, 35)]),
    ("#24894D", [(24, 15), (36, 15), (20, 35)]),
]
DARK = (24, 43, 33)
BACKGROUND = (244, 246, 245)

FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_REGULAR = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def draw_gem(draw: ImageDraw.ImageDraw, x: float, y: float, size: float) -> None:
    """Draws the gem into the square (x, y, size)."""
    scale = size / 40.0
    for color, points in GEM:
        draw.polygon([(x + px * scale, y + py * scale) for px, py in points], fill=color)


def gem_icon(size: int, supersample: int = 4) -> Image.Image:
    big = Image.new("RGBA", (size * supersample, size * supersample), (0, 0, 0, 0))
    draw_gem(ImageDraw.Draw(big), 0, 0, size * supersample)
    return big.resize((size, size), Image.LANCZOS)


def banner(width: int, height: int, title_size: int, subtitle: str | None, background=BACKGROUND) -> Image.Image:
    """Gem on the left, product name on the right."""
    scale = 4
    image = Image.new("RGB", (width * scale, height * scale), background)
    draw = ImageDraw.Draw(image)
    gem_size = min(height * 0.62, width * 0.3) * scale
    margin = (height * scale - gem_size) / 2
    draw_gem(draw, margin, margin, gem_size)
    text_x = margin * 1.6 + gem_size
    title_font = ImageFont.truetype(FONT_BOLD, title_size * scale)
    title_box = draw.textbbox((0, 0), "GreenGemCut", font=title_font)
    title_height = title_box[3] - title_box[1]
    if subtitle:
        subtitle_font = ImageFont.truetype(FONT_REGULAR, int(title_size * 0.42) * scale)
        subtitle_height = draw.textbbox((0, 0), subtitle, font=subtitle_font)[3]
        top = (height * scale - title_height - subtitle_height * 1.5) / 2 - title_box[1]
        draw.text((text_x, top), "GreenGemCut", font=title_font, fill=DARK)
        draw.text((text_x, top + title_height * 1.45), subtitle, font=subtitle_font, fill=(74, 90, 82))
    else:
        draw.text((text_x, (height * scale - title_height) / 2 - title_box[1]), "GreenGemCut", font=title_font, fill=DARK)
    return image.resize((width, height), Image.LANCZOS)


def splash(width: int, height: int) -> Image.Image:
    scale = 2
    image = Image.new("RGBA", (width * scale, height * scale), (255, 255, 255, 255))
    draw = ImageDraw.Draw(image)
    # Soft green band at the bottom.
    draw.rectangle((0, int(height * scale * 0.86), width * scale, height * scale), fill=(46, 158, 91, 255))
    gem_size = height * 0.42 * scale
    draw_gem(draw, (width * scale - gem_size) / 2, height * 0.12 * scale, gem_size)
    title_font = ImageFont.truetype(FONT_BOLD, int(height * 0.1) * scale)
    subtitle_font = ImageFont.truetype(FONT_REGULAR, int(height * 0.042) * scale)
    for text, font, y, color in (
        ("GreenGemCut", title_font, 0.58, DARK),
        ("Greencode – Schliffdesign für Edelsteine", subtitle_font, 0.73, (74, 90, 82)),
    ):
        box = draw.textbbox((0, 0), text, font=font)
        draw.text(((width * scale - (box[2] - box[0])) / 2, height * y * scale), text, font=font, fill=color)
    return image.resize((width, height), Image.LANCZOS)


def svg(size: int) -> str:
    polygons = "\n".join(
        f'  <polygon points="{" ".join(f"{x},{y}" for x, y in points)}" fill="{color}"/>' for color, points in GEM
    )
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 40 40">\n{polygons}\n</svg>\n'


def main() -> None:
    (RESOURCES).mkdir(parents=True, exist_ok=True)
    for sub in ("linux", "win"):
        (IMAGES / sub).mkdir(parents=True, exist_ok=True)

    # Application icons (window, about dialog, welcome screen).
    (RESOURCES / "greengemcut.svg").write_text(svg(32))
    (RESOURCES / "greengemcut_16.svg").write_text(svg(16))

    # Splash screen and about logo.
    splash(640, 400).save(RESOURCES / "greengemcut_logo.png")
    splash(1280, 800).save(RESOURCES / "greengemcut_logo@2x.png")

    # Linux launcher icon.
    gem_icon(128).save(IMAGES / "linux" / "product_128.png")

    # Windows: application icon, installer and uninstaller icons, installer images.
    big = gem_icon(256)
    big.save(IMAGES / "win" / "product.ico", sizes=[(s, s) for s in (16, 20, 24, 32, 40, 48, 64, 256)])
    for name in ("install.ico", "uninstall.ico"):
        gem_icon(48).save(IMAGES / "win" / name, sizes=[(s, s) for s in (16, 24, 32, 48)])
    banner(150, 57, 12, None, background=(255, 255, 255)).save(IMAGES / "win" / "headerlogo.bmp")
    side = Image.new("RGB", (164, 314), (46, 158, 91))
    side_draw = ImageDraw.Draw(side)
    big_gem = gem_icon(112).convert("RGBA")
    side.paste(big_gem, (26, 60), big_gem)
    font = ImageFont.truetype(FONT_BOLD, 17)
    box = side_draw.textbbox((0, 0), "GreenGemCut", font=font)
    side_draw.text(((164 - (box[2] - box[0])) / 2, 196), "GreenGemCut", font=font, fill=(255, 255, 255))
    side.save(IMAGES / "win" / "logo.bmp")

    # Used by the .deb package and the desktop entry.
    gem_icon(256).save(IMAGES / "linux" / "product_256.png")
    print("Branding images written to", RESOURCES, "and", IMAGES)


if __name__ == "__main__":
    main()
