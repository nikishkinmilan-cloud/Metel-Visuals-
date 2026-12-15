package com.metel.visuals.font;

public record Glyph(
        int codepoint,
        int x,
        int y,
        int width,
        int height,
        int xOffset,
        int yOffset,
        float advance
) {
}
