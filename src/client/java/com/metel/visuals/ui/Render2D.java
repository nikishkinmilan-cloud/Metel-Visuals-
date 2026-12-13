package com.metel.visuals.ui;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 2D rendering helpers for Metel Visuals: smooth rounded rectangles (no sharp corners),
 * vertical/horizontal gradients, ice-glass borders, and animated winter snowfall particles.
 */
public final class Render2D {
    private static final List<Snowflake> SNOWFLAKES = new ArrayList<>();
    private static final Random RNG = new Random(20261213L);

    private Render2D() {
    }

    public static void fillRoundedRect(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        if (w <= 0 || h <= 0) return;
        int alpha = (color >>> 24) & 0xFF;
        if (alpha <= 1) return;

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

        // Center body
        g.fill(ix, iy + ir, ix + iw, iy + ih - ir, color);

        // Top & bottom rounded horizontal strips
        for (int dy = 0; dy < ir; dy++) {
            float dist = ir - dy - 0.5f;
            int inset = (int) Math.floor(ir - Math.sqrt(Math.max(0f, ir * ir - dist * dist)));
            int x1 = ix + inset;
            int x2 = ix + iw - inset;
            if (x2 > x1) {
                g.fill(x1, iy + dy, x2, iy + dy + 1, color);
                g.fill(x1, iy + ih - dy - 1, x2, iy + ih - dy, color);
            }
        }
    }

    public static void drawRoundedOutline(GuiGraphics g, float x, float y, float w, float h, float r, float thickness, int color) {
        if (w <= 0 || h <= 0) return;
        float radius = Math.min(r, Math.min(w, h) * 0.5f);
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.round(w);
        int ih = Math.round(h);
        int ir = Math.max(0, Math.round(radius));
        int t = Math.max(1, Math.round(thickness));

        // Left & right vertical edges
        g.fill(ix, iy + ir, ix + t, iy + ih - ir, color);
        g.fill(ix + iw - t, iy + ir, ix + iw, iy + ih - ir, color);

        // Top & bottom edges + corners
        for (int dy = 0; dy < ir; dy++) {
            float dist = ir - dy - 0.5f;
            int inset = (int) Math.floor(ir - Math.sqrt(Math.max(0f, ir * ir - dist * dist)));
            int prevInset = dy == 0 ? ir : (int) Math.floor(ir - Math.sqrt(Math.max(0f, ir * ir - (ir - dy + 0.5f) * (ir - dy + 0.5f))));
            int span = Math.max(t, prevInset - inset + 1);

            if (dy < t) {
                g.fill(ix + inset, iy + dy, ix + iw - inset, iy + dy + 1, color);
                g.fill(ix + inset, iy + ih - dy - 1, ix + iw - inset, iy + ih - dy, color);
            } else {
                g.fill(ix + inset, iy + dy, ix + inset + span, iy + dy + 1, color);
                g.fill(ix + iw - inset - span, iy + dy, ix + iw - inset, iy + dy + 1, color);

                g.fill(ix + inset, iy + ih - dy - 1, ix + inset + span, iy + ih - dy, color);
                g.fill(ix + iw - inset - span, iy + ih - dy - 1, ix + iw - inset, iy + ih - dy, color);
            }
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

        for (int row = 0; row < ih; row++) {
            float t = ih <= 1 ? 0f : (float) row / (ih - 1);
            int c = lerpColor(topColor, bottomColor, t);
            int inset = 0;
            if (row < ir) {
                float dist = ir - row - 0.5f;
                inset = (int) Math.floor(ir - Math.sqrt(Math.max(0f, ir * ir - dist * dist)));
            } else if (row >= ih - ir) {
                int dy = ih - 1 - row;
                float dist = ir - dy - 0.5f;
                inset = (int) Math.floor(ir - Math.sqrt(Math.max(0f, ir * ir - dist * dist)));
            }
            if (ix + iw - inset > ix + inset) {
                g.fill(ix + inset, iy + row, ix + iw - inset, iy + row + 1, c);
            }
        }
    }

    public static void drawCircle(GuiGraphics g, float cx, float cy, float radius, int color) {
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
        alpha = Math.max(0, Math.min(255, alpha));
        return (alpha << 24) | (rgbOrArgb & 0x00FFFFFF);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * Math.max(0f, Math.min(1f, t));
    }

    public static boolean isHovered(double mouseX, double mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    public static void renderSnowfall(GuiGraphics g, int width, int height, int count, float alphaMul) {
        while (SNOWFLAKES.size() < count) {
            SNOWFLAKES.add(new Snowflake(
                    RNG.nextFloat() * Math.max(1, width),
                    RNG.nextFloat() * Math.max(1, height),
                    0.5f + RNG.nextFloat() * 1.4f,
                    0.35f + RNG.nextFloat() * 0.9f,
                    (RNG.nextFloat() - 0.5f) * 0.35f,
                    RNG.nextFloat() * 6.28f
            ));
        }
        if (SNOWFLAKES.size() > count) {
            SNOWFLAKES.subList(count, SNOWFLAKES.size()).clear();
        }

        long now = System.currentTimeMillis();
        for (Snowflake s : SNOWFLAKES) {
            s.y += s.speed;
            s.x += s.drift + (float) Math.sin(now * 0.0015 + s.phase) * 0.25f;
            if (s.y > height + 4) {
                s.y = -4f;
                s.x = RNG.nextFloat() * Math.max(1, width);
            }
            if (s.x < -4) s.x = width + 4;
            if (s.x > width + 4) s.x = -4;

            int a = Math.round((95 + s.size * 55) * alphaMul);
            int color = withAlpha(0xE0F2FE, a);
            drawCircle(g, s.x, s.y, s.size, color);
        }
    }

    private static final class Snowflake {
        float x, y, size, speed, drift, phase;

        Snowflake(float x, float y, float size, float speed, float drift, float phase) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.speed = speed;
            this.drift = drift;
            this.phase = phase;
        }
    }
}
