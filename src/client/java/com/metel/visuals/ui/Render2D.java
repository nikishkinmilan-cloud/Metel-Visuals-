package com.metel.visuals.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.Random;

/**
 * High-quality GPU-filtered SDF 2D rendering helpers for Metel Visuals.
 * Uses 128x128 anti-aliased SDF textures (9-slice blits via RenderPipelines.GUI_TEXTURED)
 * for silky smooth rounded rects, borders, circles, and soft shadows with zero stair-stepping.
 */
public final class Render2D {
    private static final Identifier TEX_ROUND_FILL = Identifier.fromNamespaceAndPath("metel", "textures/gui/ui_round_fill.png");
    private static final Identifier TEX_ROUND_OUTLINE = Identifier.fromNamespaceAndPath("metel", "textures/gui/ui_round_outline.png");
    private static final Identifier TEX_GLOW_SOFT = Identifier.fromNamespaceAndPath("metel", "textures/gui/ui_glow_soft.png");
    private static final int TEX_SIZE = 128;
    private static final int HALF = 64;

    private static final int MAX_SNOW = 48;
    private static final float[] SNOW_X = new float[MAX_SNOW];
    private static final float[] SNOW_Y = new float[MAX_SNOW];
    private static final float[] SNOW_SY = new float[MAX_SNOW];
    private static final float[] SNOW_SX = new float[MAX_SNOW];
    private static final float[] SNOW_SZ = new float[MAX_SNOW];
    private static final int[] SNOW_A = new int[MAX_SNOW];
    private static int snowInitCount = 0;
    private static final Random RNG = new Random(20261213L);

    private Render2D() {
    }

    public static void fillRoundedRect(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        if (w <= 0 || h <= 0) return;
        int baseAlpha = (color >>> 24) & 0xFF;
        if (baseAlpha <= 1) return;

        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.max(1, Math.round(w));
        int ih = Math.max(1, Math.round(h));
        int ir = Math.max(0, Math.round(Math.min(r, Math.min(iw, ih) * 0.5f)));

        if (ir <= 0) {
            g.fill(ix, iy, ix + iw, iy + ih, color);
            return;
        }

        // Fast pure-GPU 4-corner + 3-body-quad rounded rect (zero jagged scanlines!)
        int midW = iw - ir * 2;
        int midH = ih - ir * 2;

        // 4 anti-aliased SDF corner quarters
        blitCorner(g, TEX_ROUND_FILL, ix, iy, ir, ir, 0f, 0f, HALF, HALF, color);
        blitCorner(g, TEX_ROUND_FILL, ix + iw - ir, iy, ir, ir, HALF, 0f, HALF, HALF, color);
        blitCorner(g, TEX_ROUND_FILL, ix, iy + ih - ir, ir, ir, 0f, HALF, HALF, HALF, color);
        blitCorner(g, TEX_ROUND_FILL, ix + iw - ir, iy + ih - ir, ir, ir, HALF, HALF, HALF, HALF, color);

        // Straight center quads
        if (midW > 0) {
            g.fill(ix + ir, iy, ix + iw - ir, iy + ir, color);
            g.fill(ix + ir, iy + ih - ir, ix + iw - ir, iy + ih, color);
        }
        if (midH > 0) {
            g.fill(ix, iy + ir, ix + iw, iy + ih - ir, color);
        }
    }

    public static void drawRoundedOutline(GuiGraphics g, float x, float y, float w, float h, float r, float thickness, int color) {
        if (w <= 0 || h <= 0) return;
        int baseAlpha = (color >>> 24) & 0xFF;
        if (baseAlpha <= 1) return;

        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.max(1, Math.round(w));
        int ih = Math.max(1, Math.round(h));
        int ir = Math.max(0, Math.round(Math.min(r, Math.min(iw, ih) * 0.5f)));
        int t = Math.max(1, Math.round(thickness));

        if (ir <= 0) {
            g.fill(ix, iy, ix + iw, iy + t, color);
            g.fill(ix, iy + ih - t, ix + iw, iy + ih, color);
            g.fill(ix, iy + t, ix + t, iy + ih - t, color);
            g.fill(ix + iw - t, iy + t, ix + iw, iy + ih - t, color);
            return;
        }

        // 4 anti-aliased SDF border corner arcs
        blitCorner(g, TEX_ROUND_OUTLINE, ix, iy, ir, ir, 0f, 0f, HALF, HALF, color);
        blitCorner(g, TEX_ROUND_OUTLINE, ix + iw - ir, iy, ir, ir, HALF, 0f, HALF, HALF, color);
        blitCorner(g, TEX_ROUND_OUTLINE, ix, iy + ih - ir, ir, ir, 0f, HALF, HALF, HALF, color);
        blitCorner(g, TEX_ROUND_OUTLINE, ix + iw - ir, iy + ih - ir, ir, ir, HALF, HALF, HALF, HALF, color);

        // Smooth 4 straight border edges (slightly inset to align with SDF ring thickness)
        if (iw > ir * 2) {
            g.fill(ix + ir, iy, ix + iw - ir, iy + t, color);
            g.fill(ix + ir, iy + ih - t, ix + iw - ir, iy + ih, color);
        }
        if (ih > ir * 2) {
            g.fill(ix, iy + ir, ix + t, iy + ih - ir, color);
            g.fill(ix + iw - t, iy + ir, ix + iw, iy + ih - ir, color);
        }
    }

    public static void fillRoundedGradientVertical(GuiGraphics g, float x, float y, float w, float h, float r, int topColor, int bottomColor) {
        if (w <= 0 || h <= 0) return;
        int ix = Math.round(x);
        int iy = Math.round(y);
        int iw = Math.max(1, Math.round(w));
        int ih = Math.max(1, Math.round(h));
        int ir = Math.max(0, Math.round(Math.min(r, Math.min(iw, ih) * 0.5f)));

        if (ir <= 0) {
            g.fillGradient(ix, iy, ix + iw, iy + ih, topColor, bottomColor);
            return;
        }

        // 4 GPU-filtered SDF corner quarters tinted to top/bottom gradient colors
        blitCorner(g, TEX_ROUND_FILL, ix, iy, ir, ir, 0f, 0f, HALF, HALF, topColor);
        blitCorner(g, TEX_ROUND_FILL, ix + iw - ir, iy, ir, ir, HALF, 0f, HALF, HALF, topColor);
        blitCorner(g, TEX_ROUND_FILL, ix, iy + ih - ir, ir, ir, 0f, HALF, HALF, HALF, bottomColor);
        blitCorner(g, TEX_ROUND_FILL, ix + iw - ir, iy + ih - ir, ir, ir, HALF, HALF, HALF, HALF, bottomColor);

        if (iw > ir * 2) {
            g.fill(ix + ir, iy, ix + iw - ir, iy + ir, topColor);
            g.fill(ix + ir, iy + ih - ir, ix + iw - ir, iy + ih, bottomColor);
        }
        if (ih > ir * 2) {
            float tTop = (float) ir / ih;
            float tBot = (float) (ih - ir) / ih;
            g.fillGradient(ix, iy + ir, ix + iw, iy + ih - ir,
                    lerpColor(topColor, bottomColor, tTop),
                    lerpColor(topColor, bottomColor, tBot));
        }
    }

    public static void drawSoftShadow(GuiGraphics g, float x, float y, float w, float h, float r, int layers, int maxAlpha) {
        // Use smooth double-gaussian glow sprite for silky ambient drop shadow instead of stepped boxes
        int shadowColor = withAlpha(0x000000, Math.min(220, maxAlpha));
        float pad = Math.max(10f, layers * 4.2f);
        g.blit(RenderPipelines.GUI_TEXTURED, TEX_GLOW_SOFT,
                Math.round(x - pad), Math.round(y - pad + 4f),
                0f, 0f,
                Math.max(1, Math.round(w + pad * 2f)),
                Math.max(1, Math.round(h + pad * 2f)),
                TEX_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE, shadowColor);
    }

    public static void drawGlow(GuiGraphics g, float cx, float cy, float radius, int color) {
        int d = Math.max(1, Math.round(radius * 2f));
        g.blit(RenderPipelines.GUI_TEXTURED, TEX_GLOW_SOFT,
                Math.round(cx - radius), Math.round(cy - radius),
                0f, 0f, d, d, TEX_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE, color);
    }

    public static void drawCircle(GuiGraphics g, float cx, float cy, float radius, int color) {
        int d = Math.max(1, Math.round(radius * 2f));
        g.blit(RenderPipelines.GUI_TEXTURED, TEX_ROUND_FILL,
                Math.round(cx - radius), Math.round(cy - radius),
                0f, 0f, d, d, TEX_SIZE, TEX_SIZE, TEX_SIZE, TEX_SIZE, color);
    }

    private static void blitCorner(GuiGraphics g, Identifier tex, int dx, int dy, int dw, int dh,
                                   float u, float v, int rw, int rh, int color) {
        if (dw <= 0 || dh <= 0) return;
        g.blit(RenderPipelines.GUI_TEXTURED, tex, dx, dy, u, v, dw, dh, rw, rh, TEX_SIZE, TEX_SIZE, color);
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
        int capped = Math.min(MAX_SNOW, Math.max(0, count));
        if (snowInitCount < capped) {
            int wMax = Math.max(1, width);
            int hMax = Math.max(1, height);
            for (int i = snowInitCount; i < capped; i++) {
                SNOW_X[i] = RNG.nextFloat() * wMax;
                SNOW_Y[i] = RNG.nextFloat() * hMax;
                SNOW_SY[i] = 0.5f + RNG.nextFloat() * 1.1f;
                SNOW_SX[i] = (RNG.nextFloat() - 0.5f) * 0.45f;
                SNOW_SZ[i] = 1.6f + RNG.nextFloat() * 1.8f;
                SNOW_A[i] = 80 + RNG.nextInt(120);
            }
            snowInitCount = capped;
        }

        for (int i = 0; i < capped; i++) {
            SNOW_Y[i] += SNOW_SY[i];
            SNOW_X[i] += SNOW_SX[i] + (float) Math.sin(SNOW_Y[i] * 0.015f) * 0.25f;
            if (SNOW_Y[i] > height + 6) {
                SNOW_Y[i] = -4f;
                SNOW_X[i] = RNG.nextFloat() * Math.max(1, width);
            }
            if (SNOW_X[i] < -6) SNOW_X[i] = width + 4f;
            if (SNOW_X[i] > width + 6) SNOW_X[i] = -4f;

            int a = Math.round(SNOW_A[i] * alphaMultiplier);
            if (a > 6) {
                drawGlow(g, SNOW_X[i], SNOW_Y[i], SNOW_SZ[i] * 1.9f, withAlpha(0xE0F2FE, a));
            }
        }
    }
}
