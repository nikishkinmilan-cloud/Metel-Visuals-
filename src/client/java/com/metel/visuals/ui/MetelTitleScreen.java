package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Premium Arctic Winter TitleScreen for Metel Visuals.
 * Features animated aurora sky, layered winter mountains, multi-depth snowfall,
 * frosted glass card, and smooth hover animations.
 */
public class MetelTitleScreen extends Screen {
    private static boolean bypassOnce = false;

    private static final String[] LABELS = {
            "Одиночная игра",
            "Сетевая игра",
            "Настройки",
            "Меню визуалов",
            "Выйти из игры"
    };

    private static final String[] ICONS = {"▶", "◈", "⚙", "✦", "✕"};

    private final float[] btnHover = new float[LABELS.length];
    private float vanillaBtnHover = 0f;
    private float openAnim = 0f;
    private long lastFrameNs = 0L;

    public MetelTitleScreen() {
        super(Component.literal("Metel Visuals"));
    }

    public static boolean consumeBypass() {
        if (bypassOnce) {
            bypassOnce = false;
            return true;
        }
        return false;
    }

    @Override
    protected void init() {
        super.init();
        openAnim = 0.05f;
        lastFrameNs = System.nanoTime();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private float getGuiScale() {
        return (float) Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
    }

    private float getPhysW() {
        return Minecraft.getInstance().getWindow().getWidth();
    }

    private float getPhysH() {
        return Minecraft.getInstance().getWindow().getHeight();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float scale = getGuiScale();
        float pw = getPhysW();
        float ph = getPhysH();
        float pmx = mouseX * scale;
        float pmy = mouseY * scale;

        long nowNs = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016f : Math.min(0.05f, (nowNs - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = nowNs;
        float step = Math.min(1f, 1f - (float) Math.exp(-dt * 14f));
        openAnim = Render2D.lerp(openAnim, 1f, step);

        double time = System.currentTimeMillis() * 0.001;

        g.pose().pushMatrix();
        g.pose().scale(1f / scale, 1f / scale);

        int iw = Math.round(pw);
        int ih = Math.round(ph);

        // 1. Deep Arctic Night Sky Gradient
        g.fillGradient(0, 0, iw, ih, 0xFF030712, 0xFF0B1933);

        // 2. Animated Northern Lights (Aurora Borealis) ribbons in upper sky
        int auroraBands = 10;
        float bandW = pw / auroraBands;
        for (int i = 0; i < auroraBands; i++) {
            float wave = (float) Math.sin(time * 0.65 + i * 0.34);
            int topY = Math.round(ph * 0.06f + wave * 24f);
            int botY = Math.round(ph * 0.42f + wave * 34f);
            int aCol = (i % 2 == 0) ? 0x1E38BDF8 : 0x1A6366F1;
            int bx1 = Math.round(i * bandW);
            int bx2 = Math.round((i + 1) * bandW + 1);
            g.fillGradient(bx1, topY, bx2, botY, 0x00000000, aCol);
            g.fillGradient(bx1, botY, bx2, Math.round(botY + ph * 0.16f), aCol, 0x00000000);
        }

        // 3. Layered Snowy Mountain Silhouettes at bottom
        drawMountainLayer(g, pw, ph, ph * 0.78f, 55f, 0.0032f, 0xFF0A1428);
        drawMountainLayer(g, pw, ph, ph * 0.85f, 38f, 0.0048f, 0xFF0E1D38);
        g.fillGradient(0, Math.round(ph * 0.88f), iw, ih, 0x0012284A, 0x66244C7A);

        // 4. Multi-depth Winter Snowfall
        Render2D.renderSnowfall(g, iw, ih, 45, 0.90f * openAnim);

        // 5. Center Frosted Ice Glass Card
        float cardW = Math.min(420f, pw - 48f);
        float cardH = 416f;
        float cx = (pw - cardW) * 0.5f;
        float cy = (ph - cardH) * 0.5f + (1f - openAnim) * 14f;

        // Ambient icy glow behind card
        Render2D.drawCircle(g, cx + cardW * 0.5f, cy + cardH * 0.42f, cardW * 0.58f,
                Render2D.withAlpha(0x38BDF8, Math.round(22 * openAnim)));
        Render2D.drawSoftShadow(g, cx, cy, cardW, cardH, 20f, 10, Math.round(135 * openAnim));
        Render2D.fillRoundedGradientVertical(g, cx, cy, cardW, cardH, 20f,
                Render2D.withAlpha(0x0B1426, Math.round(228 * openAnim)),
                Render2D.withAlpha(0x070E1C, Math.round(238 * openAnim)));
        Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 20f, 1.4f,
                Render2D.withAlpha(0x7DD3FC, Math.round(72 * openAnim)));

        MetelFontRenderer font = MetelFontRenderer.get();

        // Brand emblem + title
        float logoSize = 44f;
        float logoX = cx + (cardW - logoSize) * 0.5f;
        float logoY = cy + 26f;
        Render2D.fillRoundedGradientVertical(g, logoX, logoY, logoSize, logoSize, 13f, 0xFF0EA5E9, 0xFF1D4ED8);
        Render2D.drawRoundedOutline(g, logoX, logoY, logoSize, logoSize, 13f, 1.2f, 0xAABAE6FD);
        drawSnowflakeMark(g, logoX + logoSize * 0.5f, logoY + logoSize * 0.5f, 10f, 0xFFFFFFFF);

        font.drawCenteredString(g, "METEL VISUALS", cx + cardW * 0.5f, logoY + 54f, 22f,
                Render2D.withAlpha(0xF8FAFC, Math.round(255 * openAnim)));
        font.drawCenteredString(g, "1.21.11  •  Winter Blizzard Edition", cx + cardW * 0.5f, logoY + 79f, 11.5f,
                Render2D.withAlpha(0x7DD3FC, Math.round(220 * openAnim)));

        // Action buttons
        float btnX = cx + 26f;
        float btnW = cardW - 52f;
        float btnH = 42f;
        float gap = 10f;
        float startY = cy + 144f;

        for (int i = 0; i < LABELS.length; i++) {
            float by = startY + i * (btnH + gap);
            boolean hov = Render2D.isHovered(pmx, pmy, btnX, by, btnW, btnH);
            btnHover[i] = Render2D.lerp(btnHover[i], hov ? 1f : 0f, step);

            boolean isPrimary = (i == 0);
            boolean isDanger = (i == LABELS.length - 1);

            if (isPrimary) {
                int topC = Render2D.lerpColor(0xFF0284C7, 0xFF38BDF8, btnHover[i] * 0.7f);
                int botC = Render2D.lerpColor(0xFF1D4ED8, 0xFF2563EB, btnHover[i] * 0.7f);
                Render2D.fillRoundedGradientVertical(g, btnX, by, btnW, btnH, 12f, topC, botC);
                Render2D.drawRoundedOutline(g, btnX, by, btnW, btnH, 12f, 1.2f,
                        Render2D.lerpColor(0x887DD3FC, 0xFFE0F2FE, btnHover[i]));
            } else {
                int bg = isDanger
                        ? Render2D.lerpColor(0xBB0F172A, 0xCC45121B, btnHover[i])
                        : Render2D.lerpColor(0xBB0F1A2E, 0xDD172A4A, btnHover[i]);
                int outline = isDanger
                        ? Render2D.lerpColor(0x4464748B, 0xAAF87171, btnHover[i])
                        : Render2D.lerpColor(0x4438BDF8, 0xCC7DD3FC, btnHover[i]);
                Render2D.fillRoundedRect(g, btnX, by, btnW, btnH, 12f, bg);
                Render2D.drawRoundedOutline(g, btnX, by, btnW, btnH, 12f, 1f, outline);
            }

            int txtCol = isPrimary ? 0xFFFFFFFF : Render2D.lerpColor(0xFFCBD5E1, 0xFFFFFFFF, btnHover[i]);
            font.drawString(g, ICONS[i], btnX + 16f, by + 13f, 13f, isPrimary ? 0xFFE0F2FE : 0xFF7DD3FC, false);
            font.drawCenteredString(g, LABELS[i], btnX + btnW * 0.5f + 4f, by + 13f, 14f, txtCol);
        }

        // Bottom-left user status pill
        String user = Minecraft.getInstance().getUser().getName();
        String footerText = "❄  " + user + "  •  Metel 1.0.0";
        float pillW = font.getWidth(footerText, 11.5f) + 24f;
        Render2D.fillRoundedRect(g, 18f, ph - 40f, pillW, 24f, 12f, 0xAA0A1426);
        Render2D.drawRoundedOutline(g, 18f, ph - 40f, pillW, 24f, 12f, 1f, 0x447DD3FC);
        font.drawString(g, footerText, 30f, ph - 34f, 11.5f, 0xFFE0F2FE, false);

        // Bottom-right vanilla screen toggle
        float vw = 134f;
        float vh = 28f;
        float vx = pw - vw - 18f;
        float vy = ph - vh - 16f;
        boolean vHov = Render2D.isHovered(pmx, pmy, vx, vy, vw, vh);
        vanillaBtnHover = Render2D.lerp(vanillaBtnHover, vHov ? 1f : 0f, step);
        Render2D.fillRoundedRect(g, vx, vy, vw, vh, 14f, Render2D.lerpColor(0xAA0B1528, 0xDD15284A, vanillaBtnHover));
        Render2D.drawRoundedOutline(g, vx, vy, vw, vh, 14f, 1f, Render2D.lerpColor(0x447DD3FC, 0xAA7DD3FC, vanillaBtnHover));
        font.drawCenteredString(g, "Ванильное меню", vx + vw * 0.5f, vy + 8f, 11.5f, 0xFFE2E8F0);

        g.pose().popMatrix();
    }

    private static void drawMountainLayer(GuiGraphics g, float pw, float ph, float baseY, float amp, float freq, int color) {
        int cols = 24;
        float colW = pw / cols;
        int ih = Math.round(ph);
        for (int i = 0; i < cols; i++) {
            float x1 = i * colW;
            float peak = (float) (Math.abs(Math.sin(x1 * freq)) * amp + Math.abs(Math.cos(x1 * freq * 1.9)) * amp * 0.45f);
            int y = Math.round(baseY - peak);
            g.fill(Math.round(x1), y, Math.round(x1 + colW + 1), ih, color);
        }
    }

    private static void drawSnowflakeMark(GuiGraphics g, float cx, float cy, float r, int color) {
        int ir = Math.round(r);
        int ix = Math.round(cx);
        int iy = Math.round(cy);
        g.fill(ix - 1, iy - ir, ix + 1, iy + ir, color);
        g.fill(ix - ir, iy - 1, ix + ir, iy + 1, color);
        int d = Math.round(r * 0.65f);
        g.fill(ix - d, iy - d, ix - d + 2, iy - d + 2, color);
        g.fill(ix + d - 2, iy - d, ix + d, iy - d + 2, color);
        g.fill(ix - d, iy + d - 2, ix - d + 2, iy + d, color);
        g.fill(ix + d - 2, iy + d - 2, ix + d, iy + d, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float scale = getGuiScale();
        float pmx = (float) event.x() * scale;
        float pmy = (float) event.y() * scale;
        float pw = getPhysW();
        float ph = getPhysH();

        float cardW = Math.min(420f, pw - 48f);
        float cardH = 416f;
        float cx = (pw - cardW) * 0.5f;
        float cy = (ph - cardH) * 0.5f;

        float btnX = cx + 26f;
        float btnW = cardW - 52f;
        float btnH = 42f;
        float gap = 10f;
        float startY = cy + 144f;

        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < LABELS.length; i++) {
            float by = startY + i * (btnH + gap);
            if (Render2D.isHovered(pmx, pmy, btnX, by, btnW, btnH)) {
                switch (i) {
                    case 0 -> mc.setScreen(new SelectWorldScreen(this));
                    case 1 -> mc.setScreen(new JoinMultiplayerScreen(this));
                    case 2 -> mc.setScreen(new OptionsScreen(this, mc.options));
                    case 3 -> mc.setScreen(new ClickGuiScreen());
                    case 4 -> mc.stop();
                }
                return true;
            }
        }

        float vw = 134f;
        float vh = 28f;
        float vx = pw - vw - 18f;
        float vy = ph - vh - 16f;
        if (Render2D.isHovered(pmx, pmy, vx, vy, vw, vh)) {
            bypassOnce = true;
            mc.setScreen(new TitleScreen());
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            Minecraft.getInstance().setScreen(new ClickGuiScreen());
            return true;
        }
        return super.keyPressed(event);
    }
}
