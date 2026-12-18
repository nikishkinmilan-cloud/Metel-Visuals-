package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Custom Arctic Main Menu using high-res aurora taiga background texture
 * and transparent ornate crystalline METEL VISUALS emblem.
 */
public class MetelTitleScreen extends Screen {
    private static final Identifier MENU_BG = Identifier.fromNamespaceAndPath("metel", "textures/gui/menu_bg.png");
    private static final Identifier METEL_LOGO = Identifier.fromNamespaceAndPath("metel", "textures/gui/metel_logo.png");
    private static final int BG_TEX_W = 1280;
    private static final int BG_TEX_H = 720;
    private static final int LOGO_TEX_W = 640;
    private static final int LOGO_TEX_H = 387;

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

    public static void allowNextVanillaTitle() {
        bypassOnce = true;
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

        g.pose().pushMatrix();
        g.pose().scale(1f / scale, 1f / scale);

        int iw = Math.round(pw);
        int ih = Math.round(ph);

        // 1. Full-bleed cover-fit high-res aurora forest background
        float screenAspect = pw / Math.max(1f, ph);
        float texAspect = (float) BG_TEX_W / BG_TEX_H;
        float u = 0f, v = 0f, rw = BG_TEX_W, rh = BG_TEX_H;
        if (screenAspect > texAspect) {
            rh = BG_TEX_W / screenAspect;
            v = (BG_TEX_H - rh) * 0.5f;
        } else {
            rw = BG_TEX_H * screenAspect;
            u = (BG_TEX_W - rw) * 0.5f;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, MENU_BG, 0, 0, u, v, iw, ih, Math.round(rw), Math.round(rh), BG_TEX_W, BG_TEX_H);

        // 2. Subtle atmospheric vignette for UI legibility
        g.fillGradient(0, 0, iw, Math.round(ph * 0.35f), 0x66020814, 0x00020814);
        g.fillGradient(0, Math.round(ph * 0.58f), iw, ih, 0x00020814, 0x88030A18);
        g.fill(0, 0, iw, ih, 0x22040D1C);

        // 3. Soft falling snow
        Render2D.renderSnowfall(g, iw, ih, 42, 0.72f * openAnim);

        MetelFontRenderer mf = MetelFontRenderer.get();

        // 4. Top-left frosted User Card
        float ucX = Math.max(18f, pw * 0.02f);
        float ucY = Math.max(18f, ph * 0.028f);
        float ucW = 216f;
        float ucH = 56f;
        Render2D.fillRoundedRect(g, ucX, ucY, ucW, ucH, 12f, 0x7A091426);
        Render2D.drawRoundedOutline(g, ucX, ucY, ucW, ucH, 12f, 1.1f, 0x447DD3FC);
        Render2D.fillRoundedRect(g, ucX + 10f, ucY + 9f, 38f, 38f, 8f, 0xAA163154);
        Render2D.drawRoundedOutline(g, ucX + 10f, ucY + 9f, 38f, 38f, 8f, 1f, 0x667DD3FC);
        String nick = Minecraft.getInstance().getUser().getName();
        String initial = nick.isEmpty() ? "M" : nick.substring(0, 1).toUpperCase();
        mf.drawCenteredString(g, initial, ucX + 29f, ucY + 19f, 17f, 0xFFE0F2FE);
        Render2D.fillRoundedRect(g, ucX + 40f, ucY + 39f, 9f, 9f, 4.5f, 0xFF22C55E);
        mf.drawString(g, nick, ucX + 57f, ucY + 13f, 14f, 0xFFFFFFFF);
        mf.drawString(g, "Client User", ucX + 57f, ucY + 32f, 11f, 0xFF94A3B8);
        Render2D.fillRoundedRect(g, ucX + ucW - 56f, ucY + 13.5f, 6f, 6f, 3f, 0xFF22C55E);
        mf.drawString(g, "Online", ucX + ucW - 46f, ucY + 11f, 10.5f, 0xFF4ADE80);

        // 5. Glass button panel & crystalline logo above it
        float cardW = Math.min(390f, pw * 0.40f);
        float btnH = Math.min(44f, Math.max(36f, ph * 0.062f));
        float btnGap = 9f;
        float pad = 20f;
        float cardH = pad * 2f + LABELS.length * btnH + (LABELS.length - 1) * btnGap;
        float cardX = (pw - cardW) * 0.5f;
        float logoW = Math.min(pw * 0.40f, ph * 0.56f);
        float logoH = logoW * ((float) LOGO_TEX_H / LOGO_TEX_W);
        float totalBlockH = logoH * 0.88f + cardH;
        float blockTop = Math.max(12f, (ph - totalBlockH) * 0.48f) + (1f - openAnim) * 14f;
        float logoX = (pw - logoW) * 0.5f;
        float logoY = blockTop;
        float cardY = logoY + logoH * 0.86f;

        // Draw ornate transparent icy logo
        g.blit(RenderPipelines.GUI_TEXTURED, METEL_LOGO,
                Math.round(logoX), Math.round(logoY),
                0f, 0f,
                Math.round(logoW), Math.round(logoH),
                LOGO_TEX_W, LOGO_TEX_H,
                LOGO_TEX_W, LOGO_TEX_H);

        // Frosted glass button panel
        Render2D.fillRoundedRect(g, cardX, cardY, cardW, cardH, 16f, 0x6E0A1629);
        Render2D.drawRoundedOutline(g, cardX, cardY, cardW, cardH, 16f, 1.2f, 0x55A5E4FF);

        for (int i = 0; i < LABELS.length; i++) {
            float bx = cardX + pad;
            float by = cardY + pad + i * (btnH + btnGap);
            float bw = cardW - pad * 2f;
            boolean hover = pmx >= bx && pmx <= bx + bw && pmy >= by && pmy <= by + btnH;
            btnHover[i] = Render2D.lerp(btnHover[i], hover ? 1f : 0f, step);

            int fill = Render2D.lerpColor(0x88182A44, 0xB80EA5E9, btnHover[i] * 0.72f);
            int outline = Render2D.lerpColor(0x44CBD5E1, 0xCC7DD3FC, btnHover[i]);
            Render2D.fillRoundedRect(g, bx, by, bw, btnH, 10f, fill);
            Render2D.drawRoundedOutline(g, bx, by, bw, btnH, 10f, 1.1f, outline);
            mf.drawCenteredString(g, LABELS[i], bx + bw * 0.5f, by + (btnH - 14f) * 0.5f, 15f, 0xFFF8FAFC);
        }

        // Bottom-left version text
        mf.drawString(g, "Metel Visuals 1.21.11", Math.max(18f, pw * 0.02f), ph - 26f, 12.5f, 0xFFBAE6FD);

        g.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float scale = getGuiScale();
        float pw = Minecraft.getInstance().getWindow().getWidth();
        float ph = Minecraft.getInstance().getWindow().getHeight();
        float pmx = (float) event.x() * scale;
        float pmy = (float) event.y() * scale;

        float cardW = Math.min(390f, pw * 0.40f);
        float btnH = Math.min(44f, Math.max(36f, ph * 0.062f));
        float btnGap = 9f;
        float pad = 20f;
        float cardH = pad * 2f + LABELS.length * btnH + (LABELS.length - 1) * btnGap;
        float cardX = (pw - cardW) * 0.5f;
        float logoW = Math.min(pw * 0.40f, ph * 0.56f);
        float logoH = logoW * ((float) LOGO_TEX_H / LOGO_TEX_W);
        float totalBlockH = logoH * 0.88f + cardH;
        float blockTop = Math.max(12f, (ph - totalBlockH) * 0.48f);
        float cardY = blockTop + logoH * 0.86f;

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
