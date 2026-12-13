package com.metel.visuals.ui;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fast, anti-aliased 2D rendering helpers for Metel Visuals.
 * Uses single-quad body fills + corner-only AA rows for 240+ FPS performance.
 */
public final class Render2D {
    private static final List<Snowflake> SNOWFLAKES = new ArrayList<>();
    private static final Random RNG = new Random(20261213L);

    private Render2D() {
    }

    public static void fillRoundedRect(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        if (w <= 0 || h <= 0) return;
        int baseAlpha = (color >>> 24) & 0xFF;
        if (baseAlpha <= 1) return;

        float radius = Math.min(r, Math.min(w, h) * 0.5f);
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(w);
        int ih = Math.round(h);
        int ir = Math.max(0, Math.round(radius));

        if (ir <= 0) {
            g.fill(ix, iy, ix + iw, iy + ih, color);
            return;
        }

        // Single quad for the center body
        if (ih > ir * 2) {
            g.fill(ix, iy + ir, ix + iw, iy + ih - ir, color);
        }

        // Corner rows only (top & bottom ir rows)
        for (int dy = 0; dy < ir; dy++) {
            float dist = ir - dy - 0.5f;
            float exactInset = ir - (float) Math.sqrt(Math.max(0f, ir * ir - dist * dist));
            int solidInset = (int) Math.ceil(exactInset);
            float aaFrac = Math.max(0f, Math.min(1f, solidInset - exactInset));

            int x1 = ix + solidInset;
            int x2 = ix + iw - solidInset;
            if (x2 > x1) {
                g.fill(x1, iy + dy, x2, iy + dy + 1, color);
                g.fill(x1, iy + ih - dy - 1, x2, iy + ih - dy, color);
            }
            if (aaFrac > 0.08f && solidInset > 0) {
                int aaColor = withAlpha(color, Math.round(baseAlpha * aaFrac));
                g.fill(x1 - 1, iy + dy, x1, iy + dy + 1, aaColor);
                g.fill(x2, iy + dy, x2 + 1, iy + dy + 1, aaColor);
                g.fill(x1 - 1, iy + ih - dy - 1, x1, iy + ih - dy, aaColor);
                g.fill(x2, iy + ih - dy - 1, x2 + 1, iy + ih - dy, aaColor);
            }
        }
    }

    public static void drawRoundedOutline(GuiGraphics g, float x, float y, float w, float h, float r, float thickness, int color) {
        if (w <= 0 || h <= 0) return;
        int baseAlpha = (color >>> 24) & 0xFF;
        if (baseAlpha <= 1) return;

        float radius = Math.min(r, Math.min(w, h) * 0.5f);
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(w);
        int ih = Math.round(h);
        int ir = Math.max(0, Math.round(radius));
        int t = Math.max(1, Math.round(thickness));

        // 2 vertical edges (2 calls total)
        if (ih > ir * 2) {
            g.fill(ix, iy + ir, ix + t, iy + ih - ir, color);
            g.fill(ix + iw - t, iy + ir, ix + iw, iy + ih - ir, color);
        }

        // Top & bottom straight edges (2 calls total)
        if (iw > ir * 2) {
            g.fill(ix + ir, iy, ix + iw - ir, iy + t, color);
            g.fill(ix + ir, iy + ih - t, ix + iw - ir, iy + ih, color);
        }

        // Corner arcs only
        for (int dy = 0; dy < ir; dy++) {
            float dist = ir - dy - 0.5f;
            float exactInset = ir - (float) Math.sqrt(Math.max(0f, ir * ir - dist * dist));
            int inset = (int) Math.floor(exactInset);
            float prevDist = ir - dy + 0.5f;
            int prevInset = dy == 0 ? ir : (int) Math.floor(ir - Math.sqrt(Math.max(0f, ir * ir - prevDist * prevDist)));
            int span = Math.max(t, prevInset - inset + 1);

            g.fill(ix + inset, iy + dy, Math.min(ix + ir + 1, ix + inset + span), iy + dy + 1, color);
            g.fill(Math.max(ix + iw - ir - 1, ix + iw - inset - span), iy + dy, ix + iw - inset, iy + dy + 1, color);

            g.fill(ix + inset, iy + ih - dy - 1, Math.min(ix + ir + 1, ix + inset + span), iy + ih - dy, color);
            g.fill(Math.max(ix + iw - ir - 1, ix + iw - inset - span), iy + ih - dy - 1, ix + iw - inset, iy + ih - dy, color);
        }
    }

    public static void fillRoundedGradientVertical(GuiGraphics g, float x, float y, float w, float h, float r, int topColor, int bottomColor) {
        if (w <= 0 || h <= 0) return;
        float radius = Math.min(r, Math.min(w, h) * 0.5f);
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(w);
        int ih = Math.round(h);
        int ir = Math.max(0, Math.round(radius));

        if (ir <= 0) {
            g.fillGradient(ix, iy, ix + iw, iy + ih, topColor, bottomColor);
            return;
        }

        // Single GPU gradient quad for center body
        if (ih > ir * 2) {
            float tTop = (float) ir / ih;
            float tBot = (float) (ih - ir) / ih;
            g.fillGradient(ix, iy + ir, ix + iw, iy + ih - ir,
                    lerpColor(topColor, bottomColor, tTop),
                    lerpColor(topColor, bottomColor, tBot));
        }

        // Top & bottom corner rows only
        for (int dy = 0; dy < ir; dy++) {
            float dist = ir - dy - 0.5f;
            float exactInset = ir - (float) Math.sqrt(Math.max(0f, ir * ir - dist * dist));
            int solidInset = (int) Math.ceil(exactInset);
            float aaFrac = Math.max(0f, Math.min(1f, solidInset - exactInset));

            int cTop = lerpColor(topColor, bottomColor, (float) dy / Math.max(1, ih - 1));
            int cBot = lerpColor(topColor, bottomColor, (float) (ih - 1 - dy) / Math.max(1, ih - 1));
            int x1 = ix + solidInset;
            int x2 = ix + iw - solidInset;
            if (x2 > x1) {
                g.fill(x1, iy + dy, x2, iy + dy + 1, cTop);
                g.fill(x1, iy + ih - dy - 1, x2, iy + ih - dy, cBot);
            }
            if (aaFrac > 0.08f && solidInset > 0) {
                int aTop = withAlpha(cTop, Math.round(((cTop >>> 24) & 0xFF) * aaFrac));
                int aBot = withAlpha(cBot, Math.round(((cBot >>> 24) & 0xFF) * aaFrac));
                g.fill(x1 - 1, iy + dy, x1, iy + dy + 1, aTop);
                g.fill(x2, iy + dy, x2 + 1, iy + dy + 1, aTop);
                g.fill(x1 - 1, iy + ih - dy - 1, x1, iy + ih - dy, aBot);
                g.fill(x2, iy + ih - dy - 1, x2 + 1, iy + ih - dy, aBot);
            }
        }
    }

    public static void drawCircle(GuiGraphics g, float cx, float cy, float radius, int color) {
        if (radius <= 2.2f) {
            int x = Math.round(cx - radius);
            int y = Math.round(cy - radius);
            int d = Math.max(1, Math.round(radius * 2f));
            g.fill(x, y, x + d, y + d, color);
            return;
        }
        fillRoundedRect(g, cx - radius, cy - radius, radius * 2f, radius * 2f, radius, color);
    }

    public static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aA = (a >>> 24) & 0xFF, aR = (a >>> 16) & 0xFF, aG = (a >>> 8) & 0xFF, aB = a & 0xFF;
        int bA = (b >>> 24) & 0xFF, bR = (b >>> 16) & 0xFF, bG = (b >>> 8) & 0xFF, bB = b & 0xFF;
        int rA = Math.round(aA + (bA - aA) * t);
        int rR = Math.round(aR + (bR - aR) * t);
        int rG = Math.round(aG + (bG - aG) * t);
        int rB = Math.round(aB + (bB - aB) * t);
        return (rA << 24) | (rR << 16) | (rG << 8) | rB;
    }

    public static int withAlpha(int rgbOrArgb, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (rgbOrArgb & 0x00FFFFFF);
    }

    public static float lerp(float current, float target, float speed) {
        return current + (target - current) * Math.max(0f, Math.min(1f, speed));
    }

    public static boolean isHovered(double mouseX, double mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    public static void renderSnowfall(GuiGraphics g, int width, int height, int count, float alphaMultiplier) {
        int capped = Math.min(40, count);
        while (SNOWFLAKES.size() < capped) {
            SNOWFLAKES.add(new Snowflake(
                    RNG.nextFloat() * Math.max(1, width),
                    RNG.nextFloat() * Math.max(1, height),
                    0.5f + RNG.nextFloat() * 1.1f,
                    (RNG.nextFloat() - 0.5f) * 0.45f,
                    1.5f + RNG.nextFloat() * 1.5f,
                    80 + RNG.nextInt(120)
            ));
        }
        while (SNOWFLAKES.size() > capped) {
            SNOWFLAKES.remove(SNOWFLAKES.size() - 1);
        }

        for (Snowflake s : SNOWFLAKES) {
            s.y += s.speedY;
            s.x += s.speedX + (float) Math.sin(s.y * 0.015f) * 0.25f;
            if (s.y > height + 6) {
                s.y = -4f;
                s.x = RNG.nextFloat() * Math.max(1, width);
            }
            if (s.x < -6) s.x = width + 4f;
            if (s.x > width + 6) s.x = -4f;

            int a = Math.round(s.alpha * alphaMultiplier);
            if (a > 6) {
                int sx = Math.round(s.x);
                int sy = Math.round(s.y);
                int sz = Math.max(2, Math.round(s.size));
                g.fill(sx, sy, sx + sz, sy + sz, withAlpha(0xE0F2FE, a));
            }
        }
    }

    private static final class Snowflake {
        float x, y, speedY, speedX, size;
        int alpha;

        Snowflake(float x, float y, float speedY, float speedX, float size, int alpha) {
            this.x = x;
            this.y = y;
            this.speedY = speedY;
            this.speedX = speedX;
            this.size = size;
            this.alpha = alpha;
        }
    }
}
