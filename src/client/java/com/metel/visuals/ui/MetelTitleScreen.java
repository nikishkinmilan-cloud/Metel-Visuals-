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
 * Custom winter-themed TitleScreen for Metel Visuals.
 * Crisp physical-pixel rendering, smooth hover easing, live snowfall, and quick access to ClickGUI.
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

        g.pose().pushMatrix();
        g.pose().scale(1f / scale, 1f / scale);

        // Deep winter night gradient background
        int iw = Math.round(pw);
        int ih = Math.round(ph);
        g.fillGradient(0, 0, iw, ih, 0xFF050812, 0xFF0A1426);

        // Subtle icy horizon glow
        int glowH = Math.round(ph * 0.45f);
        g.fillGradient(0, Math.round(ph - glowH), iw, ih, 0x00122A4A, 0x44163A66);

        // Soft snowfall
        Render2D.renderSnowfall(g, iw, ih, 48, 0.85f * openAnim);

        // Center glass card
        float cardW = Math.min(400f, pw - 48f);
        float cardH = 382f;
        float cx = (pw - cardW) * 0.5f;
        float cy = (ph - cardH) * 0.5f + (1f - openAnim) * 14f;

        Render2D.drawSoftShadow(g, cx, cy, cardW, cardH, 16f, 6, Math.round(80 * openAnim));
        Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 16f, Render2D.withAlpha(0x0B111E, Math.round(225 * openAnim)));
        Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 16f, 1f, Render2D.withAlpha(0x7DD3FC, Math.round(38 * openAnim)));

        MetelFontRenderer font = MetelFontRenderer.get();

        // Brand emblem + title
        float logoSize = 36f;
        float logoX = cx + (cardW - logoSize) * 0.5f;
        float logoY = cy + 26f;
        Render2D.fillRoundedRect(g, logoX, logoY, logoSize, logoSize, 10f, 0xFF0E294B);
        Render2D.drawRoundedOutline(g, logoX, logoY, logoSize, logoSize, 10f, 1f, 0x5538BDF8);
        drawSnowflakeMark(g, logoX + logoSize * 0.5f, logoY + logoSize * 0.5f, 8f, 0xFF7DD3FC);

        font.drawCenteredString(g, "METEL VISUALS", cx + cardW * 0.5f, logoY + 46f, 19f, 0xFFF8FAFC);
        font.drawCenteredString(g, "1.21.11  •  Winter Edition", cx + cardW * 0.5f, logoY + 68f, 11.5f, 0xFF7DD3FC);

        // Buttons
        float btnW = cardW - 56f;
        float btnH = 40f;
        float btnX = cx + 28f;
        float btnY = cy + 122f;
        float gap = 8f;

        for (int i = 0; i < LABELS.length; i++) {
            float by = btnY + i * (btnH + gap);
            boolean hov = Render2D.isHovered(pmx, pmy, btnX, by, btnW, btnH);
            btnHover[i] = Render2D.lerp(btnHover[i], hov ? 1f : 0f, step);

            boolean isPrimary = (i == 0 || i == 1);
            boolean isQuit = (i == LABELS.length - 1);

            int baseBg = isPrimary ? 0xFF13223D : 0xFF101829;
            int hovBg = isQuit ? 0xFF3A1622 : (isPrimary ? 0xFF19355E : 0xFF17253D);
            int bg = Render2D.lerpColor(baseBg, hovBg, btnHover[i]);

            int baseOut = isPrimary ? 0x3338BDF8 : 0x16FFFFFF;
            int hovOut = isQuit ? 0x88EF4444 : 0xAA38BDF8;
            int out = Render2D.lerpColor(baseOut, hovOut, btnHover[i]);

            Render2D.fillRoundedRect(g, btnX, by, btnW, btnH, 9f, bg);
            Render2D.drawRoundedOutline(g, btnX, by, btnW, btnH, 9f, 1f, out);

            int txtCol = Render2D.lerpColor(isQuit ? 0xFFCBD5E1 : 0xFFE2E8F0, 0xFFFFFFFF, btnHover[i]);
            font.drawCenteredString(g, LABELS[i], btnX + btnW * 0.5f, by + 13.5f, 13.5f, txtCol);
        }

        // Bottom-left user/version badge
        String nick = Minecraft.getInstance().getUser().getName();
        font.drawRegular(g, "Игрок: " + nick + "  •  Metel 1.0.0", 20f, ph - 26f, 11.5f, 0xFF94A3B8);

        // Bottom-right vanilla fallback button
        float vbW = 136f;
        float vbH = 28f;
        float vbX = pw - vbW - 18f;
        float vbY = ph - vbH - 16f;
        boolean vbHov = Render2D.isHovered(pmx, pmy, vbX, vbY, vbW, vbH);
        vanillaBtnHover = Render2D.lerp(vanillaBtnHover, vbHov ? 1f : 0f, step);
        Render2D.fillRoundedRect(g, vbX, vbY, vbW, vbH, 7f, Render2D.lerpColor(0x990F172A, 0xCC1E293B, vanillaBtnHover));
        Render2D.drawRoundedOutline(g, vbX, vbY, vbW, vbH, 7f, 1f, Render2D.lerpColor(0x22FFFFFF, 0x667DD3FC, vanillaBtnHover));
        font.drawCenteredString(g, "Ванильное меню", vbX + vbW * 0.5f, vbY + 8.5f, 11.5f, 0xFFCBD5E1);

        g.pose().popMatrix();
    }

    private void drawSnowflakeMark(GuiGraphics g, float cx, float cy, float r, int color) {
        int ix = Math.round(cx);
        int iy = Math.round(cy);
        int ir = Math.round(r);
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
        if (event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        float scale = getGuiScale();
        double pmx = event.x() * scale;
        double pmy = event.y() * scale;
        float pw = getPhysW();
        float ph = getPhysH();

        float cardW = Math.min(400f, pw - 48f);
        float cardH = 382f;
        float cx = (pw - cardW) * 0.5f;
        float cy = (ph - cardH) * 0.5f;

        float btnW = cardW - 56f;
        float btnH = 40f;
        float btnX = cx + 28f;
        float btnY = cy + 122f;
        float gap = 8f;

        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < LABELS.length; i++) {
            float by = btnY + i * (btnH + gap);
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

        // Bottom-right vanilla fallback
        float vbW = 136f;
        float vbH = 28f;
        float vbX = pw - vbW - 18f;
        float vbY = ph - vbH - 16f;
        if (Render2D.isHovered(pmx, pmy, vbX, vbY, vbW, vbH)) {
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
