#!/usr/bin/env python3
"""Generates a high-resolution white-on-transparent bitmap font atlas and glyph metrics JSON
for Metel Visuals (Cyrillic + Latin + digits + UI symbols) so Minecraft 1.21.11 can render
crisp anti-aliased text via GuiGraphics.blit without relying on vanilla font-provider."""

import json
import os
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

FONT_CANDIDATES = [
    "/usr/share/fonts/truetype/remy-style-packs/OpenSans-Bold.ttf",
    "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
]

FONT_SIZE = 48
ATLAS_WIDTH = 2048
PADDING = 4


def pick_font():
    for path in FONT_CANDIDATES:
        if os.path.exists(path):
            return path
    raise FileNotFoundError("No suitable Cyrillic TTF font found")


def build_charset():
    chars = []
    # ASCII printable
    for cp in range(0x0020, 0x007F):
        chars.append(chr(cp))
    # Cyrillic (А-Я, а-я, Ё, ё, etc.)
    for cp in range(0x0400, 0x0460):
        chars.append(chr(cp))
    # Extra UI & typographic symbols
    extras = "•❄★✓✕›‹—–…°№₽⚡⚙◈◆▲▼◀▶«»±×÷"
    for ch in extras:
        if ch not in chars:
            chars.append(ch)
    return chars


def main():
    root = Path(__file__).resolve().parent.parent
    out_dir = root / "src" / "main" / "resources" / "assets" / "metel" / "fonts"
    out_dir.mkdir(parents=True, exist_ok=True)

    font_path = pick_font()
    font = ImageFont.truetype(font_path, FONT_SIZE)
    ascent, descent = font.getmetrics()
    line_height = ascent + descent

    chars = build_charset()

    # Measure all glyphs first
    glyph_records = []
    cursor_x = PADDING
    cursor_y = PADDING
    row_height = 0

    for ch in chars:
        cp = ord(ch)
        bbox = font.getbbox(ch)  # (left, top, right, bottom)
        advance = font.getlength(ch)

        if bbox is None or ch == " ":
            glyph_records.append({
                "codepoint": cp,
                "char": ch,
                "x": 0,
                "y": 0,
                "width": 0,
                "height": 0,
                "xOffset": 0,
                "yOffset": 0,
                "advance": round(float(advance), 2),
            })
            continue

        left, top, right, bottom = bbox
        gw = max(1, right - left)
        gh = max(1, bottom - top)

        if cursor_x + gw + PADDING > ATLAS_WIDTH:
            cursor_x = PADDING
            cursor_y += row_height + PADDING
            row_height = 0

        glyph_records.append({
            "codepoint": cp,
            "char": ch,
            "x": cursor_x,
            "y": cursor_y,
            "width": gw,
            "height": gh,
            "xOffset": left,
            "yOffset": top,
            "advance": round(float(advance), 2),
            "_draw_left": left,
            "_draw_top": top,
        })

        cursor_x += gw + PADDING
        row_height = max(row_height, gh)

    atlas_height = 1
    needed_h = cursor_y + row_height + PADDING
    while atlas_height < needed_h:
        atlas_height *= 2

    atlas = Image.new("RGBA", (ATLAS_WIDTH, atlas_height), (255, 255, 255, 0))
    draw = ImageDraw.Draw(atlas)

    for g in glyph_records:
        if g["width"] == 0 or g["height"] == 0:
            continue
        # Render glyph into a temporary alpha mask and paste as white + alpha
        # Drawing directly at (x - left, y - top) puts bbox top-left at (x, y)
        ch = g["char"]
        dx = g["x"] - g.pop("_draw_left")
        dy = g["y"] - g.pop("_draw_top")
        draw.text((dx, dy), ch, font=font, fill=(255, 255, 255, 255))

    png_path = out_dir / "metel_font.png"
    json_path = out_dir / "metel_font.json"

    atlas.save(png_path, "PNG")

    metadata = {
        "fontName": os.path.basename(font_path),
        "fontSize": FONT_SIZE,
        "ascent": ascent,
        "descent": descent,
        "lineHeight": line_height,
        "atlasWidth": ATLAS_WIDTH,
        "atlasHeight": atlas_height,
        "glyphs": glyph_records,
    }

    with open(json_path, "w", encoding="utf-8") as f:
        json.dump(metadata, f, ensure_ascii=False, indent=2)

    print(f"Generated {png_path} ({ATLAS_WIDTH}x{atlas_height}) with {len(glyph_records)} glyphs")


if __name__ == "__main__":
    main()
