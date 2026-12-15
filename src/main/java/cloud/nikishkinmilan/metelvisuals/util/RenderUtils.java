package cloud.nikishkinmilan.metelvisuals.util;

import net.minecraft.client.gui.DrawContext;

/**
 * Screen-space drawing helpers shared by HUD modules: stepped line drawing
 * on top of DrawContext fills and distance-based color ramps.
 */
public final class RenderUtils {
    private static final int LINE_STEP = 3;

    private RenderUtils() {
    }

    /**
     * Draws a 1px line between two screen points by stepping along it with
     * small fills. DrawContext has no line primitive in 1.21.11, and the
     * step size keeps the result visually continuous at HUD scale.
     */
    public static void drawLine(DrawContext graphics, int x1, int y1, int x2, int y2, int color) {
        int dx = x2 - x1;
        int dy = y2 - y1;
        int steps = Math.max(Math.abs(dx), Math.abs(dy)) / LINE_STEP + 1;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            int x = x1 + Math.round(dx * t);
            int y = y1 + Math.round(dy * t);
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    /** Draws an outlined rectangle from four 1px fills. */
    public static void drawOutline(DrawContext graphics, int x1, int y1, int x2, int y2, int color) {
        if (x2 < x1) {
            int swap = x1;
            x1 = x2;
            x2 = swap;
        }
        if (y2 < y1) {
            int swap = y1;
            y1 = y2;
            y2 = swap;
        }
        graphics.fill(x1, y1, x2, y1 + 1, color);
        graphics.fill(x1, y2 - 1, x2, y2, color);
        graphics.fill(x1, y1, x1 + 1, y2, color);
        graphics.fill(x2 - 1, y1, x2, y2, color);
    }

    /**
     * Green-to-red ramp over the distance range: close targets render green,
     * far targets red. Pure, used by ESP coloring.
     */
    public static int distanceColor(float distance, float maxDistance) {
        float t = Math.clamp(distance / maxDistance, 0.0f, 1.0f);
        int r = Math.round(120 + (245 - 120) * t);
        int g = Math.round(245 - (245 - 120) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | 120;
    }

    /** Interpolates two ARGB colors by {@code factor} in [0, 1]. */
    public static int blendColors(int from, int to, float factor) {
        int fromA = (from >>> 24) & 0xFF;
        int fromR = (from >>> 16) & 0xFF;
        int fromG = (from >>> 8) & 0xFF;
        int fromB = from & 0xFF;
        int toA = (to >>> 24) & 0xFF;
        int toR = (to >>> 16) & 0xFF;
        int toG = (to >>> 8) & 0xFF;
        int toB = to & 0xFF;
        int a = Math.round(fromA + (toA - fromA) * factor);
        int r = Math.round(fromR + (toR - fromR) * factor);
        int g = Math.round(fromG + (toG - fromG) * factor);
        int b = Math.round(fromB + (toB - fromB) * factor);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
