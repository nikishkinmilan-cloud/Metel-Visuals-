package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

public final class HudOverlay {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private HudOverlay() {
    }

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        MetelFontRenderer font = MetelFontRenderer.get();
        ModuleManager mm = ModuleManager.get();

        // Winter Tint
        VisualModules.WinterTint tint = mm.getModule(VisualModules.WinterTint.class);
        if (tint != null && tint.isEnabled()) {
            int alpha = (int) (tint.coldness.getValue() * 0.9);
            g.fill(0, 0, sw, sh, Render2D.withAlpha(0x38BDF8, alpha));
        }

        // Frost Vignette
        VisualModules.FrostVignette frost = mm.getModule(VisualModules.FrostVignette.class);
        if (frost != null && frost.isEnabled()) {
            int maxA = (int) (frost.strength.getValue() * 1.4);
            int edge = 28;
            for (int i = 0; i < edge; i++) {
                float t = 1f - (float) i / edge;
                int c = Render2D.withAlpha(0xBAE6FD, Math.round(maxA * t * t));
                g.fill(0, i, sw, i + 1, c);
                g.fill(0, sh - i - 1, sw, sh - i, c);
            }
        }

        // In-game Snowfall
        VisualModules.SnowfallEffect snow = mm.getModule(VisualModules.SnowfallEffect.class);
        if (snow != null && snow.isEnabled() && snow.inGameHud.getValue() && mc.screen == null) {
            Render2D.renderSnowfall(g, sw, sh, snow.density.getValue().intValue(), 0.7f);
        }

        // Theme accent
        VisualModules.GuiThemeSettings theme = mm.getModule(VisualModules.GuiThemeSettings.class);
        int accent = theme != null ? theme.accentColor.getValue() : 0xFF38BDF8;

        // Watermark HUD
        VisualModules.WatermarkHud wm = mm.getModule(VisualModules.WatermarkHud.class);
        if (wm != null && wm.isEnabled()) {
            int wmAccent = wm.accent.getValue();
            StringBuilder info = new StringBuilder("❄ METEL VISUALS");
            if (wm.showFps.getValue()) {
                info.append("  •  ").append(mc.getFps()).append(" FPS");
            }
            if (wm.showCoords.getValue()) {
                info.append("  •  ").append(LocalTime.now().format(TIME_FMT));
            }
            String text = info.toString();
            float textW = font.getWidth(text, 11f);
            float boxW = textW + 20f;
            float boxH = 22f;
            float x = 10f;
            float y = 10f;

            Render2D.fillRoundedGradientVertical(g, x, y, boxW, boxH, 7f, 0xD80B1324, 0xD8111E36);
            Render2D.drawRoundedOutline(g, x, y, boxW, boxH, 7f, 1f, Render2D.withAlpha(wmAccent, 140));
            Render2D.fillRoundedRect(g, x + 3f, y + 4f, 2.5f, boxH - 8f, 1.2f, wmAccent);
            font.drawStringWithShadow(g, text, x + 10f, y + 5.5f, 11f, 0xFFF0F9FF);
        }

        // ArrayList HUD
        VisualModules.ArrayListHud arr = mm.getModule(VisualModules.ArrayListHud.class);
        if (arr != null && arr.isEnabled()) {
            float px = (float) (10.5 * arr.scale.getValue());
            List<Module> active = mm.getModules().stream()
                    .filter(Module::isEnabled)
                    .filter(m -> !arr.showOnlyVisuals.getValue() || m.getCategory() == com.metel.visuals.module.Category.VISUALS)
                    .sorted(Comparator.comparingDouble((Module m) -> -font.getWidth(m.getName(), px)))
                    .toList();

            float curY = 10f;
            for (int idx = 0; idx < active.size(); idx++) {
                Module m = active.get(idx);
                String name = m.getName();
                float w = font.getWidth(name, px) + 14f;
                float h = px + 6f;
                float x = sw - w - 10f;
                int rowAccent = Render2D.lerpColor(accent, 0xFFE0F2FE, (idx % 6) / 6f);

                Render2D.fillRoundedRect(g, x, curY, w, h, 5f, 0xB80B1324);
                Render2D.fillRoundedRect(g, x + w - 2.5f, curY + 2f, 2.5f, h - 4f, 1.2f, rowAccent);
                font.drawStringWithShadow(g, name, x + 6f, curY + 3f, px, 0xFFE0F2FE);
                curY += h + 3f;
            }
        }

        // Coordinates HUD
        VisualModules.CoordsHud coords = mm.getModule(VisualModules.CoordsHud.class);
        if (coords != null && coords.isEnabled()) {
            int px = (int) Math.floor(mc.player.getX());
            int py = (int) Math.floor(mc.player.getY());
            int pz = (int) Math.floor(mc.player.getZ());
            String line = String.format("XYZ: %d, %d, %d", px, py, pz);
            if (coords.showDirection.getValue()) {
                line += "  •  " + mc.player.getDirection().name();
            }
            float w = font.getWidth(line, 10.5f) + 16f;
            float x = 10f;
            float y = sh - 30f;
            Render2D.fillRoundedRect(g, x, y, w, 20f, 6f, 0xC80B1324);
            Render2D.drawRoundedOutline(g, x, y, w, 20f, 6f, 1f, Render2D.withAlpha(accent, 110));
            font.drawStringWithShadow(g, line, x + 8f, y + 4.5f, 10.5f, 0xFFE0F2FE);
        }

        // Keystrokes HUD
        VisualModules.KeystrokesHud ks = mm.getModule(VisualModules.KeystrokesHud.class);
        if (ks != null && ks.isEnabled()) {
            float baseX = 12f;
            float baseY = 44f;
            float keySize = 22f;
            float gap = 3f;

            drawKey(g, font, "W", baseX + keySize + gap, baseY, keySize, keySize, mc.options.keyUp.isDown(), accent);
            drawKey(g, font, "A", baseX, baseY + keySize + gap, keySize, keySize, mc.options.keyLeft.isDown(), accent);
            drawKey(g, font, "S", baseX + keySize + gap, baseY + keySize + gap, keySize, keySize, mc.options.keyDown.isDown(), accent);
            drawKey(g, font, "D", baseX + (keySize + gap) * 2f, baseY + keySize + gap, keySize, keySize, mc.options.keyRight.isDown(), accent);

            float fullW = keySize * 3f + gap * 2f;
            float spaceY = baseY + (keySize + gap) * 2f;
            drawKey(g, font, "SPACE", baseX, spaceY, fullW, 16f, mc.options.keyJump.isDown(), accent);

            if (ks.showMouse.getValue()) {
                float mouseW = (fullW - gap) * 0.5f;
                float mouseY = spaceY + 16f + gap;
                drawKey(g, font, "LMB", baseX, mouseY, mouseW, 18f, mc.options.keyAttack.isDown(), accent);
                drawKey(g, font, "RMB", baseX + mouseW + gap, mouseY, mouseW, 18f, mc.options.keyUse.isDown(), accent);
            }
        }
    }

    private static void drawKey(GuiGraphics g, MetelFontRenderer font, String label, float x, float y, float w, float h, boolean down, int accent) {
        int bg = down ? Render2D.withAlpha(accent, 195) : 0xB80B1324;
        int border = down ? 0xFFE0F2FE : Render2D.withAlpha(accent, 100);
        int textCol = down ? 0xFF071120 : 0xFFE0F2FE;

        Render2D.fillRoundedRect(g, x, y, w, h, 5f, bg);
        Render2D.drawRoundedOutline(g, x, y, w, h, 5f, 1f, border);
        font.drawCenteredString(g, label, x + w * 0.5f, y + (h - 9.5f) * 0.5f, 9.5f, textCol);
    }
}
