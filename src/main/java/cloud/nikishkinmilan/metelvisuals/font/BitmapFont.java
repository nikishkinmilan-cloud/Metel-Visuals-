package cloud.nikishkinmilan.metelvisuals.font;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import cloud.nikishkinmilan.metelvisuals.MetelVisualsClient;
import net.minecraft.client.gl.RenderPipelines;

/**
 * Self-contained bitmap font: glyph cells packed into a texture atlas PNG,
 * drawn with plain DrawContext.drawTexture calls. Deliberately bypasses the vanilla
 * font stack (no font-provider JSON, no Style.withFont) — the mod owns the
 * texture and the layout math.
 *
 * Geometry constants must stay in sync with tools/generate_font_atlas.py.
 */
public final class BitmapFont {
    public static final int CELL_WIDTH = 8;
    public static final int CELL_HEIGHT = 12;
    public static final int COLUMNS = 16;

    private static final int FIRST_CHAR = 32;
    private static final int LAST_CHAR = 126;
    private static final int ATLAS_WIDTH = COLUMNS * CELL_WIDTH;
    private static final int ATLAS_HEIGHT = 6 * CELL_HEIGHT;
    private static final Identifier ATLAS = Identifier.of(
            MetelVisualsClient.MOD_ID, "textures/font/atlas.png");

    /** Fallback glyph for characters outside the atlas range. */
    private static final char UNKNOWN = '?';

    /**
     * Draws one line of text. {@code color} is an ARGB tint multiplied over
     * the white glyphs (alpha included), matching the DrawContext color
     * convention.
     */
    public void draw(DrawContext graphics, String text, int x, int y, int color) {
        drawInternal(graphics, text, x, y, color, false);
    }

    /** Draws text with a translucent shadow offset one pixel down-right. */
    public void drawWithShadow(DrawContext graphics, String text, int x, int y, int color) {
        drawInternal(graphics, text, x + 1, y + 1, 0x66000000, false);
        drawInternal(graphics, text, x, y, color, false);
    }

    public int width(String text) {
        return text.length() * CELL_WIDTH;
    }

    public void drawCentered(DrawContext graphics, String text, int centerX, int y, int color) {
        draw(graphics, text, centerX - width(text) / 2, y, color);
    }

    private void drawInternal(DrawContext graphics, String text, int x, int y, int color, boolean unused) {
        int penX = x;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != ' ') {
                blitGlyph(graphics, glyphIndex(c), penX, y, color);
            }
            penX += CELL_WIDTH;
        }
    }

    private void blitGlyph(DrawContext graphics, int index, int x, int y, int color) {
        int col = index % COLUMNS;
        int row = index / COLUMNS;
        float u = col * (float) CELL_WIDTH;
        float v = row * (float) CELL_HEIGHT;
        graphics.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                ATLAS,
                x, y,
                u, v,
                CELL_WIDTH, CELL_HEIGHT,
                ATLAS_WIDTH, ATLAS_HEIGHT,
                color);
    }

    private static int glyphIndex(char c) {
        if (c < FIRST_CHAR || c > LAST_CHAR) {
            c = UNKNOWN;
        }
        return c - FIRST_CHAR;
    }
}
