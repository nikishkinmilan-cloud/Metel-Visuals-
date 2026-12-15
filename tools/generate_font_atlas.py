#!/usr/bin/env python3
"""Generate the Metel Visuals bitmap font atlas.

Renders the printable ASCII range from a monospace TTF into a fixed-cell
grid atlas PNG consumed by cloud.nikishkinmilan.metelvisuals.font.BitmapFont.
No Minecraft font-provider JSON is involved: the mod loads the PNG directly
and draws glyphs with GuiGraphics.blit.

The cell geometry below MUST stay in sync with the constants in BitmapFont.

Usage: python3 generate_font_atlas.py [font.ttf] [out_dir]
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

# Atlas geometry — keep in sync with BitmapFont.java
CELL_WIDTH = 8
CELL_HEIGHT = 12
COLUMNS = 16
FONT_SIZE = 9
FIRST_CHAR = 32   # space
LAST_CHAR = 126   # '~'


def render(font_path: Path, out_dir: Path) -> None:
    chars = [chr(c) for c in range(FIRST_CHAR, LAST_CHAR + 1)]
    rows = (len(chars) + COLUMNS - 1) // COLUMNS
    atlas = Image.new("RGBA", (COLUMNS * CELL_WIDTH, rows * CELL_HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(atlas)
    font = ImageFont.truetype(str(font_path), FONT_SIZE)

    for index, char in enumerate(chars):
        col = index % COLUMNS
        row = index // COLUMNS
        # Center monospace advance inside the cell, baseline near the bottom.
        advance = draw.textlength(char, font=font)
        offset_x = round((CELL_WIDTH - advance) / 2)
        bbox = draw.textbbox((0, 0), char, font=font)
        offset_y = CELL_HEIGHT - 2 - bbox[3]
        draw.text(
            (col * CELL_WIDTH + offset_x, row * CELL_HEIGHT + offset_y),
            char,
            font=font,
            fill=(255, 255, 255, 255),
        )
        clipped = (
            bbox[3] - bbox[1] > CELL_HEIGHT - 2
            or advance > CELL_WIDTH
        )
        if clipped:
            raise SystemExit(f"Glyph {char!r} exceeds cell bounds; adjust geometry")

    out_dir.mkdir(parents=True, exist_ok=True)
    atlas_path = out_dir / "atlas.png"
    atlas.save(atlas_path)

    metrics = {
        "cellWidth": CELL_WIDTH,
        "cellHeight": CELL_HEIGHT,
        "columns": COLUMNS,
        "firstChar": FIRST_CHAR,
        "lastChar": LAST_CHAR,
        "atlas": f"{atlas.width}x{atlas.height}",
    }
    (out_dir / "font_metrics.json").write_text(json.dumps(metrics, indent=2) + "\n")
    print(f"wrote {atlas_path} ({atlas.width}x{atlas.height})")


if __name__ == "__main__":
    font = Path(sys.argv[1] if len(sys.argv) > 1
                else "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf")
    destination = Path(sys.argv[2] if len(sys.argv) > 2
                       else "src/main/resources/assets/metelvisuals/textures/font")
    render(font, destination)
