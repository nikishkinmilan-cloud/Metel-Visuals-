package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Custom Arctic Main Menu matching the Metel Visuals design:
 * Aurora sky, snowy mountains & trees, snowfall, top-left user card,
 * crystalline METEL VISUALS header, and frosted glass button panel.
 */
public class MetelTitleScreen extends Screen {
    private static boolean bypassOnce = false;

    private static final String[] LABELS = {
            "Одиночная",
            "Сетевая",
            "Alt Manager",
            "Настройки",
            "Выход"
    };

    private final float[] btnHover = new float[LABELS.length];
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

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float scale = getGuiScale();
        float pw = Minecraft.getInstance().getWindow().getWidth();
        float ph = Minecraft.getInstance().getWindow().getHeight();
        float pmx = mouseX * scale;
        float pmy = mouseY * scale;

        long nowNs = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016f : Math.min(0.05f, (nowNs - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = nowNs;
        float step = Math.min(1f, 1f - (float) Math.exp(-dt * 12f));
        openAnim = Render2D.lerp(openAnim, 1f, step);

        double time = System.currentTimeMillis() * 0.001;

        g.pose().pushMatrix();
        g.pose().scale(1f / scale, 1f / scale);

        int iw = Math.round(pw);
        int ih = Math.round(ph);

        // 1. Deep night winter sky
        g.fillGradient(0, 0, iw, ih, 0xFF06101F, 0xFF10243E);

        // 2. Aurora ribbons
        int bands = 12;
        float bandW = pw / bands;
        for (int i = 0; i < bands; i++) {
            float wave = (float) Math.sin(time * 0.55 + i * 0.42);
            int topY = Math.round(ph * 0.02f + wave * 20f);
            int botY = Math.round(ph * 0.40f + wave * 30f);
            int aCol = (i % 3 == 0) ? 0x2238BDF8 : (i % 3 == 1 ? 0x1E2DD4BF : 0x1A34D399);
            int bx1 = Math.round(i * bandW);
            int bx2 = Math.round((i + 1) * bandW + 1);
            g.fillGradient(bx1, topY, bx2, botY, 0x00000000, aCol);
            g.fillGradient(bx1, botY, bx2, Math.round(botY + ph * 0.16f), aCol, 0x00000000);
        }

        // 3. Snowy hills & taiga pines silhouettes
        drawHillLayer(g, pw, ph, ph * 0.68f, 44f, 0.0028f, 0xFF0B1A2E);
        drawHillLayer(g, pw, ph, ph * 0.78f, 28f, 0.0041f, 0xFF11263F);
        // Frozen river shimmer
        g.fillGradient(Math.round(pw * 0.25f), Math.round(ph * 0.80f), Math.round(pw * 0.72f), ih, 0x442563A8, 0x6638BDF8);
        // Pines on left and right
        drawPine(g, pw * 0.08f, ph * 0.86f, ph * 0.30f, 0xFF091727);
        drawPine(g, pw * 0.16f, ph * 0.88f, ph * 0.22f, 0xFF0D2036);
        drawPine(g, pw * 0.83f, ph * 0.87f, ph * 0.28f, 0xFF091727);
        drawPine(g, pw * 0.91f, ph * 0.84f, ph * 0.34f, 0xFF071321);

        // 4. Gentle snowfall
        Render2D.renderSnowfall(g, iw, ih, 48, 0.85f * openAnim);

        MetelFontRenderer mf = MetelFontRenderer.get();

        // 5. Top-left User Card (matching screenshot)
        float ucX = 24f;
        float ucY = 22f;
        float ucW = 220f;
        float ucH = 60f;
        Render2D.fillRoundedRect(g, ucX, ucY, ucW, ucH, 12f, 0x88132238);
        Render2D.drawRoundedOutline(g, ucX, ucY, ucW, ucH, 12f, 1.2f, 0x447DD3FC);
        // Avatar tile
        Render2D.fillRoundedRect(g, ucX + 10f, ucY + 10f, 40f, 40f, 8f, 0xFF1E3A5F);
        Render2D.drawRoundedOutline(g, ucX + 10f, ucY + 10f, 40f, 40f, 8f, 1f, 0x667DD3FC);
        String nick = Minecraft.getInstance().getUser().getName();
        String initial = nick.isEmpty() ? "M" : nick.substring(0, 1).toUpperCase();
        mf.drawCenteredString(g, initial, ucX + 30f, ucY + 21f, 18f, 0xFFE0F2FE);
        // Online indicator dot
        Render2D.fillRoundedRect(g, ucX + 41f, ucY + 41f, 10f, 10f, 5f, 0xFF22C55E);
        mf.drawString(g, nick, ucX + 60f, ucY + 14f, 15f, 0xFFFFFFFF);
        mf.drawString(g, "Client User", ucX + 60f, ucY + 34f, 11.5f, 0xFF94A3B8);
        mf.drawString(g, "● Online", ucX + ucW - 62f, ucY + 12f, 10.5f, 0xFF4ADE80);

        // 6. Crystalline title header centered above glass panel
        float cardW = Math.min(400f, pw * 0.42f);
        float btnH = 44f;
        float btnGap = 10f;
        float pad = 22f;
        float cardH = pad * 2f + LABELS.length * btnH + (LABELS.length - 1) * btnGap;
        float cardX = (pw - cardW) * 0.5f;
        float cardY = ph * 0.52f - cardH * 0.44f + (1f - openAnim) * 18f;

        float titleY = cardY - 82f;
        mf.drawCenteredString(g, "◆", pw * 0.5f, titleY - 18f, 20f, 0xFF7DD3FC);
        mf.drawCenteredString(g, "METEL VISUALS", pw * 0.5f + 2f, titleY + 6f, 40f, 0x550EA5E9);
        mf.drawCenteredString(g, "METEL VISUALS", pw * 0.5f, titleY + 4f, 40f, 0xFFE0F2FE);
        mf.drawCenteredString(g, "◆", pw * 0.5f, titleY + 42f, 16f, 0xFF7DD3FC);

        // 7. Frosted glass button panel
        Render2D.fillRoundedRect(g, cardX, cardY, cardW, cardH, 18f, 0x6E18283E);
        Render2D.drawRoundedOutline(g, cardX, cardY, cardW, cardH, 18f, 1.4f, 0x55A5E4FF);

        for (int i = 0; i < LABELS.length; i++) {
            float bx = cardX + pad;
            float by = cardY + pad + i * (btnH + btnGap);
            float bw = cardW - pad * 2f;
            boolean hover = pmx >= bx && pmx <= bx + bw && pmy >= by && pmy <= by + btnH;
            btnHover[i] = Render2D.lerp(btnHover[i], hover ? 1f : 0f, step);

            int fill = Render2D.lerpColor(0x8824364F, 0xB80EA5E9, btnHover[i] * 0.7f);
            int outline = Render2D.lerpColor(0x44CBD5E1, 0xAA7DD3FC, btnHover[i]);
            Render2D.fillRoundedRect(g, bx, by, bw, btnH, 10f, fill);
            Render2D.drawRoundedOutline(g, bx, by, bw, btnH, 10f, 1.1f, outline);
            mf.drawCenteredString(g, LABELS[i], bx + bw * 0.5f, by + (btnH - 15f) * 0.5f, 15.5f, 0xFFF8FAFC);
        }

        // 8. Bottom-left version text
        mf.drawString(g, "Metel Visuals 1.21.11", 22f, ph - 28f, 13.5f, 0xFFBAE6FD);

        g.pose().popMatrix();
    }

    private void drawHillLayer(GuiGraphics g, float pw, float ph, float baseY, float amp, float freq, int color) {
        int cols = 28;
        float w = pw / cols;
        for (int i = 0; i < cols; i++) {
            float x = i * w;
            float h = baseY - (float) (Math.sin(x * freq) * amp + Math.cos(x * freq * 1.9 + 1.1) * amp * 0.45);
            g.fill(Math.round(x), Math.round(h), Math.round(x + w + 1), Math.round(ph), color);
        }
    }

    private void drawPine(GuiGraphics g, float cx, float baseY, float height, int color) {
        int tiers = 4;
        for (int t = 0; t < tiers; t++) {
            float ty = baseY - height * (0.2f + t * 0.2f);
            float halfW = height * (0.34f - t * 0.06f);
            float tierH = height * 0.28f;
            for (int r = 0; r < 6; r++) {
                float f = r / 6f;
                float ry = ty - tierH * f;
                float rw = halfW * (1f - f * 0.85f);
                g.fill(Math.round(cx - rw), Math.round(ry - tierH / 6f), Math.round(cx + rw), Math.round(ry + 1), color);
            }
        }
        g.fill(Math.round(cx - 5), Math.round(baseY - height * 0.2f), Math.round(cx + 5), Math.round(baseY), 0xFF1F1612);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float scale = getGuiScale();
        float pw = Minecraft.getInstance().getWindow().getWidth();
        float ph = Minecraft.getInstance().getWindow().getHeight();
        float pmx = (float) event.x() * scale;
        float pmy = (float) event.y() * scale;

        float cardW = Math.min(400f, pw * 0.42f);
        float btnH = 44f;
        float btnGap = 10f;
        float pad = 22f;
        float cardH = pad * 2f + LABELS.length * btnH + (LABELS.length - 1) * btnGap;
        float cardX = (pw - cardW) * 0.5f;
        float cardY = ph * 0.52f - cardH * 0.44f;

        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < LABELS.length; i++) {
            float bx = cardX + pad;
            float by = cardY + pad + i * (btnH + btnGap);
            float bw = cardW - pad * 2f;
            if (pmx >= bx && pmx <= bx + bw && pmy >= by && pmy <= by + btnH) {
                switch (i) {
                    case 0 -> mc.setScreen(new SelectWorldScreen(this));
                    case 1 -> mc.setScreen(new JoinMultiplayerScreen(this));
                    case 2 -> mc.setScreen(new AltManagerScreen(this));
                    case 3 -> mc.setScreen(new OptionsScreen(this, mc.options));
                    case 4 -> mc.stop();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
