package com.metel.visuals.ui;

import com.metel.visuals.config.ModuleConfig;
import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.Category;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.Setting;
import com.metel.visuals.module.impl.VisualModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Clean, high-FPS Pulse/macOS-style 3-pane ClickGUI for Metel Visuals.
 */
public class ClickGuiScreen extends Screen {
    private static final float MAX_WIN_W = 1040f;
    private static final float MAX_WIN_H = 600f;
    private static final float SIDEBAR_W = 170f;
    private static final float RIGHT_W = 280f;

    private static final String[] NAV_LABELS = {
            "Визуалы", "HUD", "Эффекты", "Интерфейс", "Профили", "Настройки"
    };

    private int activeNavIdx = 0;
    private Module selectedModule = null;

    private float openAnim = 0f;
    private float sidebarPillY = -1f;
    private float scrollOffset = 0f;
    private float targetScrollOffset = 0f;
    private float maxScroll = 0f;
    private float settingsScroll = 0f;
    private float targetSettingsScroll = 0f;
    private float maxSettingsScroll = 0f;

    private long lastFrameNs = 0L;
    private float frameDeltaStep = 0.28f;
    private String newProfileName = "WinterPvP";
    private boolean profileInputFocused = false;

    private final Map<Setting.BooleanSetting, Float> boolAnims = new IdentityHashMap<>();
    private final Map<Module, Float> modAnims = new IdentityHashMap<>();
    private Setting.SliderSetting draggingSlider = null;
    private float sliderTrackX = 0f;
    private float sliderTrackW = 0f;

    public ClickGuiScreen() {
        super(Component.literal("Metel Visuals"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        openAnim = 0.1f;
        List<Module> list = getNavModules();
        if (selectedModule == null && !list.isEmpty()) {
            selectedModule = list.get(0);
        }
    }

    @Override
    public void onClose() {
        HudLayout.setActiveHandEdit(0);
        ModuleConfig.saveDefault();
        super.onClose();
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

    private float getWinW() {
        float avail = Math.max(660f, getPhysW() - 40f);
        return Math.min(avail, Math.min(MAX_WIN_W, Math.max(880f, getPhysW() * 0.72f)));
    }

    private float getWinH() {
        float avail = Math.max(440f, getPhysH() - 40f);
        return Math.min(avail, Math.min(MAX_WIN_H, Math.max(520f, getPhysH() * 0.72f)));
    }

    private float getWinX() {
        return (getPhysW() - getWinW()) * 0.5f;
    }

    private float getWinY() {
        return (getPhysH() - getWinH()) * 0.5f;
    }

    private List<Module> getNavModules() {
        ModuleManager mm = ModuleManager.get();
        List<Module> all = mm.getModules();
        List<Module> out = new ArrayList<>();
        if (activeNavIdx == 0) {
            for (Module m : all) {
                if (!(m instanceof VisualModules.GuiThemeSettings)) out.add(m);
            }
        } else if (activeNavIdx == 1) {
            for (Module m : all) {
                if (m.getCategory() == Category.HUD) out.add(m);
            }
        } else if (activeNavIdx == 2) {
            for (Module m : all) {
                if (m.getCategory() == Category.COMBAT || m instanceof VisualModules.TargetEsp) out.add(m);
            }
        } else if (activeNavIdx == 3) {
            for (Module m : all) {
                if (m.getCategory() == Category.UTILITY || m instanceof VisualModules.GuiThemeSettings) out.add(m);
            }
        } else if (activeNavIdx == 5) {
            for (Module m : all) {
                if (m instanceof VisualModules.GuiThemeSettings) out.add(m);
            }
        }
        return out;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long nowNs = System.nanoTime();
        if (lastFrameNs != 0L) {
            double dtSec = Math.min(0.05, Math.max(0.001, (nowNs - lastFrameNs) / 1_000_000_000.0));
            frameDeltaStep = (float) Math.min(0.85, 1.0 - Math.exp(-16.0 * dtSec));
        }
        lastFrameNs = nowNs;

        openAnim = Render2D.lerp(openAnim, 1f, frameDeltaStep);
        scrollOffset = Render2D.lerp(scrollOffset, targetScrollOffset, Math.min(0.92f, frameDeltaStep * 1.4f));
        settingsScroll = Render2D.lerp(settingsScroll, targetSettingsScroll, Math.min(0.92f, frameDeltaStep * 1.4f));

        float scale = getGuiScale();
        double pmx = mouseX * scale;
        double pmy = mouseY * scale;

        g.pose().pushMatrix();
        g.pose().scale(1.0f / scale, 1.0f / scale);

        int physW = Math.round(getPhysW());
        int physH = Math.round(getPhysH());
        g.fill(0, 0, physW, physH, Render2D.withAlpha(0x040711, Math.round(150 * openAnim)));

        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 10f;
        float winW = getWinW();
        float winH = getWinH();

        Render2D.drawSoftShadow(g, wx, wy, winW, winH, 16f, 6, Math.round(115 * openAnim));
        Render2D.fillRoundedGradientVertical(g, wx, wy, winW, winH, 16f,
                Render2D.withAlpha(0x0B1220, Math.round(244 * openAnim)),
                Render2D.withAlpha(0x070C16, Math.round(248 * openAnim)));
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 16f, 1.2f,
                Render2D.withAlpha(0x38BDF8, Math.round(95 * openAnim)));

        MetelFontRenderer font = MetelFontRenderer.get();

        // Top-right close button
        float closeX = wx + winW - 34f;
        float ctrlY = wy + 14f;
        boolean closeHov = Render2D.isHovered(pmx, pmy, closeX, ctrlY, 20f, 20f);
        Render2D.fillRoundedRect(g, closeX, ctrlY, 20f, 20f, 10f, closeHov ? 0xCCEF4444 : 0x331E293B);
        font.drawCenteredString(g, "✕", closeX + 10f, ctrlY + 4f, 12.5f, 0xFFE2E8F0);

        renderSidebar(g, font, wx, wy, winH, pmx, pmy);
        renderCenterPanel(g, font, wx, wy, winW, winH, pmx, pmy);
        renderInspectorPanel(g, font, wx, wy, winW, winH, pmx, pmy);

        g.pose().popMatrix();
    }

    private void renderSidebar(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winH, double pmx, double pmy) {
        Render2D.fillRoundedRect(g, wx + 8f, wy + 8f, SIDEBAR_W - 12f, winH - 16f, 13f, 0xCC090F1C);
        Render2D.drawRoundedOutline(g, wx + 8f, wy + 8f, SIDEBAR_W - 12f, winH - 16f, 13f, 1f, 0x2638BDF8);

        // Brand
        float bx = wx + 22f;
        float by = wy + 22f;
        Render2D.fillRoundedGradientVertical(g, bx, by, 32f, 32f, 9f, 0xFF0EA5E9, 0xFF2563EB);
        font.drawCenteredString(g, "❄", bx + 16f, by + 6f, 17f, 0xFFFFFFFF);
        font.drawString(g, "METEL", bx + 40f, by + 2f, 15.5f, 0xFFF8FAFC, false);
        font.drawString(g, "Visuals 1.21.11", bx + 40f, by + 18f, 10.5f, 0xFF7DD3FC, false);

        float navY = wy + 74f;
        float itemH = 36f;
        float itemGap = 6f;
        float targetPillY = navY + activeNavIdx * (itemH + itemGap);
        sidebarPillY = (sidebarPillY < 0f) ? targetPillY : Render2D.lerp(sidebarPillY, targetPillY, frameDeltaStep * 1.4f);

        Render2D.fillRoundedGradientVertical(g, wx + 16f, sidebarPillY, SIDEBAR_W - 28f, itemH, 10f, 0xEE0EA5E9, 0xCC2563EB);
        Render2D.drawRoundedOutline(g, wx + 16f, sidebarPillY, SIDEBAR_W - 28f, itemH, 10f, 1f, 0x88BAE6FD);

        String[] icons = {"◈", "◆", "✦", "▣", "★", "⚙"};
        for (int i = 0; i < NAV_LABELS.length; i++) {
            float iy = navY + i * (itemH + itemGap);
            boolean active = (i == activeNavIdx);
            boolean hov = Render2D.isHovered(pmx, pmy, wx + 16f, iy, SIDEBAR_W - 28f, itemH);
            if (!active && hov) {
                Render2D.fillRoundedRect(g, wx + 16f, iy, SIDEBAR_W - 28f, itemH, 10f, 0x2238BDF8);
            }
            int col = active ? 0xFFFFFFFF : (hov ? 0xFFE0F2FE : 0xFF94A3B8);
            font.drawString(g, icons[i], wx + 27f, iy + 10f, 13.5f, col, false);
            font.drawString(g, NAV_LABELS[i], wx + 47f, iy + 10f, 13.8f, col, false);
        }

        // User chip at bottom
        String user = Minecraft.getInstance().getUser().getName();
        Render2D.fillRoundedRect(g, wx + 16f, wy + winH - 54f, SIDEBAR_W - 28f, 36f, 10f, 0x99111B2E);
        Render2D.drawCircle(g, wx + 32f, wy + winH - 36f, 4f, 0xFF22C55E);
        font.drawString(g, font.trimToWidth(user, SIDEBAR_W - 60f, 12.5f), wx + 42f, wy + winH - 42f, 12.5f, 0xFFE2E8F0, false);
    }

    private void renderCenterPanel(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winW, float winH, double pmx, double pmy) {
        float cx = wx + SIDEBAR_W + 10f;
        float cw = winW - SIDEBAR_W - RIGHT_W - 24f;
        float cy = wy + 18f;

        font.drawString(g, NAV_LABELS[activeNavIdx], cx + 4f, cy + 2f, 20f, 0xFFF8FAFC, false);
        font.drawString(g, "Клик — вкл/выкл  •  ПКМ — настройки справа", cx + 4f, cy + 26f, 11.5f, 0xFF94A3B8, false);

        float listY = cy + 50f;
        float listH = winH - 80f;

        if (activeNavIdx == 4) {
            renderProfilesTab(g, font, cx, listY, cw, listH, pmx, pmy);
            return;
        }

        List<Module> modules = getNavModules();
        g.enableScissor(Math.round(cx), Math.round(listY), Math.round(cx + cw), Math.round(listY + listH));

        float gap = 10f;
        float cardW = cw;
        float cardH = 62f;
        float totalH = modules.size() * (cardH + gap);
        maxScroll = Math.max(0f, totalH - listH);
        targetScrollOffset = Math.max(0f, Math.min(maxScroll, targetScrollOffset));

        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            float my = listY + i * (cardH + gap) - scrollOffset;
            if (my + cardH < listY || my > listY + listH) continue;

            boolean enabled = m.isEnabled();
            boolean selected = (m == selectedModule);
            boolean hov = Render2D.isHovered(pmx, pmy, cx, my, cardW, cardH);
            float anim = modAnims.getOrDefault(m, enabled ? 1f : 0f);
            anim = Render2D.lerp(anim, enabled ? 1f : 0f, frameDeltaStep);
            modAnims.put(m, anim);

            int bg = Render2D.lerpColor(hov ? 0xCC111C30 : 0xAA0C1526, 0xCC122848, anim * 0.7f);
            Render2D.fillRoundedRect(g, cx, my, cardW, cardH, 12f, bg);
            int border = selected ? 0xFF38BDF8 : (enabled ? 0x8838BDF8 : (hov ? 0x557DD3FC : 0x2238BDF8));
            Render2D.drawRoundedOutline(g, cx, my, cardW, cardH, 12f, selected ? 1.4f : 1f, border);

            // Toggle pill on right
            float swX = cx + cardW - 52f;
            float swY = my + 21f;
            int trackCol = Render2D.lerpColor(0xFF1E293B, 0xFF0EA5E9, anim);
            Render2D.fillRoundedRect(g, swX, swY, 38f, 20f, 10f, trackCol);
            Render2D.drawCircle(g, swX + 10f + anim * 18f, swY + 10f, 7f, 0xFFFFFFFF);

            float textMaxW = cardW - 76f;
            font.drawString(g, font.trimToWidth(m.getName(), textMaxW, 15f), cx + 16f, my + 13f, 15f, 0xFFF8FAFC, false);
            font.drawString(g, font.trimToWidth(m.getDescription(), textMaxW, 11.5f), cx + 16f, my + 34f, 11.5f, 0xFF94A3B8, false);
        }
        g.disableScissor();
    }

    private void renderProfilesTab(GuiGraphics g, MetelFontRenderer font, float cx, float cy, float cw, float ch, double pmx, double pmy) {
        Render2D.fillRoundedRect(g, cx, cy, cw, 50f, 12f, 0xAA0C1526);
        Render2D.drawRoundedOutline(g, cx, cy, cw, 50f, 12f, 1f, profileInputFocused ? 0xFF38BDF8 : 0x3338BDF8);
        font.drawString(g, newProfileName + (profileInputFocused ? "_" : ""), cx + 14f, cy + 16f, 14f, 0xFFF8FAFC, false);

        float saveBtnX = cx + cw - 110f;
        boolean saveHov = Render2D.isHovered(pmx, pmy, saveBtnX, cy + 9f, 96f, 32f);
        Render2D.fillRoundedGradientVertical(g, saveBtnX, cy + 9f, 96f, 32f, 9f, saveHov ? 0xFF38BDF8 : 0xFF0EA5E9, 0xFF2563EB);
        font.drawCenteredString(g, "Сохранить", saveBtnX + 48f, cy + 17f, 12.5f, 0xFFFFFFFF);

        List<String> profiles = ModuleConfig.listProfiles();
        float py = cy + 62f;
        for (String name : profiles) {
            if (py + 44f > cy + ch) break;
            Render2D.fillRoundedRect(g, cx, py, cw, 44f, 11f, 0x990C1526);
            Render2D.drawRoundedOutline(g, cx, py, cw, 44f, 11f, 1f, 0x2638BDF8);
            font.drawString(g, "★  " + name, cx + 14f, py + 14f, 13.5f, 0xFFE0F2FE, false);

            float loadX = cx + cw - 92f;
            boolean loadHov = Render2D.isHovered(pmx, pmy, loadX, py + 8f, 80f, 28f);
            Render2D.fillRoundedRect(g, loadX, py + 8f, 80f, 28f, 8f, loadHov ? 0xCC0EA5E9 : 0x661D4ED8);
            font.drawCenteredString(g, "Загрузить", loadX + 40f, py + 14f, 12f, 0xFFFFFFFF);
            py += 52f;
        }
    }

    private void renderInspectorPanel(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winW, float winH, double pmx, double pmy) {
        float rx = wx + winW - RIGHT_W - 10f;
        float ry = wy + 44f;
        float rw = RIGHT_W;
        float rh = winH - 54f;

        Render2D.fillRoundedGradientVertical(g, rx, ry, rw, rh, 14f, 0xCC091120, 0xCC060B16);
        Render2D.drawRoundedOutline(g, rx, ry, rw, rh, 14f, 1f, 0x3338BDF8);

        if (selectedModule == null) {
            font.drawCenteredString(g, "Выберите модуль", rx + rw * 0.5f, ry + rh * 0.48f, 13.5f, 0xFF94A3B8);
            return;
        }

        font.drawString(g, selectedModule.getName(), rx + 16f, ry + 14f, 16.5f, 0xFFF8FAFC, false);
        font.drawString(g, font.trimToWidth(selectedModule.getDescription(), rw - 32f, 11f), rx + 16f, ry + 36f, 11f, 0xFF7DD3FC, false);

        float listY = ry + 58f;
        float listH = rh - 68f;
        g.enableScissor(Math.round(rx), Math.round(listY), Math.round(rx + rw), Math.round(listY + listH));

        float sy = listY - settingsScroll;
        float totalH = 0f;
        for (Setting<?> s : selectedModule.getSettings()) {
            float sh = getSettingHeight(s);
            if (sy + sh >= listY && sy <= listY + listH) {
                renderSettingItem(g, font, s, rx + 14f, sy, rw - 28f);
            }
            sy += sh + 8f;
            totalH += sh + 8f;
        }
        maxSettingsScroll = Math.max(0f, totalH - listH);
        targetSettingsScroll = Math.max(0f, Math.min(maxSettingsScroll, targetSettingsScroll));
        g.disableScissor();
    }

    private float getSettingHeight(Setting<?> s) {
        if (s instanceof Setting.BooleanSetting) return 34f;
        if (s instanceof Setting.SliderSetting) return 46f;
        if (s instanceof Setting.ModeSetting) return 46f;
        if (s instanceof Setting.ColorSetting) return 50f;
        return 34f;
    }

    private void renderSettingItem(GuiGraphics g, MetelFontRenderer font, Setting<?> s, float x, float y, float w) {
        if (s instanceof Setting.BooleanSetting b) {
            Render2D.fillRoundedRect(g, x, y, w, 34f, 9f, 0x77101B30);
            font.drawString(g, b.getName(), x + 10f, y + 10f, 12.5f, 0xFFE2E8F0, false);
            float anim = boolAnims.getOrDefault(b, b.getValue() ? 1f : 0f);
            anim = Render2D.lerp(anim, b.getValue() ? 1f : 0f, frameDeltaStep);
            boolAnims.put(b, anim);

            float swX = x + w - 42f;
            float swY = y + 8f;
            int trackCol = Render2D.lerpColor(0xFF1E293B, 0xFF0EA5E9, anim);
            Render2D.fillRoundedRect(g, swX, swY, 34f, 18f, 9f, trackCol);
            Render2D.drawCircle(g, swX + 9f + anim * 16f, swY + 9f, 6f, 0xFFFFFFFF);
        } else if (s instanceof Setting.SliderSetting sl) {
            Render2D.fillRoundedRect(g, x, y, w, 46f, 9f, 0x77101B30);
            font.drawString(g, sl.getName(), x + 10f, y + 7f, 12f, 0xFFE2E8F0, false);
            String val = String.format(Locale.ROOT, "%.2f", sl.getValue());
            font.drawString(g, val, x + w - font.getWidth(val, 11.5f) - 10f, y + 7f, 11.5f, 0xFF7DD3FC, false);

            float tx = x + 10f;
            float tw = w - 20f;
            float ty = y + 30f;
            float frac = (float) ((sl.getValue() - sl.getMin()) / Math.max(0.0001, sl.getMax() - sl.getMin()));
            Render2D.fillRoundedRect(g, tx, ty, tw, 5f, 2.5f, 0xFF1E293B);
            Render2D.fillRoundedRect(g, tx, ty, Math.max(5f, tw * frac), 5f, 2.5f, 0xFF0EA5E9);
            Render2D.drawCircle(g, tx + tw * frac, ty + 2.5f, 5.5f, 0xFFFFFFFF);
        } else if (s instanceof Setting.ModeSetting m) {
            Render2D.fillRoundedRect(g, x, y, w, 46f, 9f, 0x77101B30);
            font.drawString(g, m.getName(), x + 10f, y + 6f, 11.5f, 0xFF94A3B8, false);
            font.drawString(g, "◀  " + m.getValue() + "  ▶", x + 10f, y + 24f, 13f, 0xFF7DD3FC, false);
        } else if (s instanceof Setting.ColorSetting c) {
            Render2D.fillRoundedRect(g, x, y, w, 50f, 9f, 0x77101B30);
            font.drawString(g, c.getName(), x + 10f, y + 6f, 12f, 0xFFE2E8F0, false);
            int[] palette = {0xFFE0F2FE, 0xFF38BDF8, 0xFF8B5CF6, 0xFFA855F7, 0xFFEC4899, 0xFF22C55E, 0xFFFACC15};
            for (int i = 0; i < palette.length; i++) {
                float sx = x + 10f + i * 31f;
                float sy = y + 25f;
                Render2D.fillRoundedRect(g, sx, sy, 22f, 16f, 5f, palette[i]);
                if (c.getValue() == palette[i]) {
                    Render2D.drawRoundedOutline(g, sx - 1f, sy - 1f, 24f, 18f, 5f, 1.5f, 0xFFFFFFFF);
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float scale = getGuiScale();
        double pmx = event.x() * scale;
        double pmy = event.y() * scale;
        int button = event.button();

        float wx = getWinX();
        float wy = getWinY();
        float winW = getWinW();
        float winH = getWinH();

        float closeX = wx + winW - 34f;
        float ctrlY = wy + 14f;
        if (Render2D.isHovered(pmx, pmy, closeX, ctrlY, 20f, 20f)) {
            onClose();
            Minecraft.getInstance().setScreen(null);
            return true;
        }

        // Sidebar
        float navY = wy + 74f;
        float itemH = 36f;
        float itemGap = 6f;
        for (int i = 0; i < NAV_LABELS.length; i++) {
            float iy = navY + i * (itemH + itemGap);
            if (Render2D.isHovered(pmx, pmy, wx + 16f, iy, SIDEBAR_W - 28f, itemH)) {
                activeNavIdx = i;
                targetScrollOffset = 0f;
                List<Module> list = getNavModules();
                if (!list.isEmpty()) {
                    selectedModule = list.get(0);
                    targetSettingsScroll = 0f;
                }
                return true;
            }
        }

        // Center
        float cx = wx + SIDEBAR_W + 10f;
        float cw = winW - SIDEBAR_W - RIGHT_W - 24f;
        float listY = wy + 68f;
        float listH = winH - 80f;

        if (activeNavIdx == 4) {
            if (Render2D.isHovered(pmx, pmy, cx, listY, cw - 114f, 50f)) {
                profileInputFocused = true;
                return true;
            }
            profileInputFocused = false;
            float saveBtnX = cx + cw - 110f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, listY + 9f, 96f, 32f)) {
                if (!newProfileName.isBlank()) ModuleConfig.saveProfile(newProfileName.trim());
                return true;
            }
            List<String> profiles = ModuleConfig.listProfiles();
            float py = listY + 62f;
            for (String name : profiles) {
                float loadX = cx + cw - 92f;
                if (Render2D.isHovered(pmx, pmy, loadX, py + 8f, 80f, 28f)) {
                    ModuleConfig.loadProfile(name);
                    return true;
                }
                py += 52f;
            }
        } else if (Render2D.isHovered(pmx, pmy, cx, listY, cw, listH)) {
            List<Module> modules = getNavModules();
            float gap = 10f;
            float cardH = 62f;
            for (int i = 0; i < modules.size(); i++) {
                Module m = modules.get(i);
                float my = listY + i * (cardH + gap) - scrollOffset;
                if (Render2D.isHovered(pmx, pmy, cx, my, cw, cardH)) {
                    selectedModule = m;
                    targetSettingsScroll = 0f;
                    if (button == 0) {
                        m.toggle();
                    }
                    return true;
                }
            }
        }

        // Right inspector
        float rx = wx + winW - RIGHT_W - 10f;
        float ry = wy + 44f;
        float rw = RIGHT_W;
        float rh = winH - 54f;

        if (selectedModule != null && Render2D.isHovered(pmx, pmy, rx, ry, rw, rh)) {
            float sy = ry + 58f - settingsScroll;
            for (Setting<?> s : selectedModule.getSettings()) {
                float sh = getSettingHeight(s);
                if (Render2D.isHovered(pmx, pmy, rx + 14f, sy, rw - 28f, sh)) {
                    if (s instanceof Setting.BooleanSetting b) {
                        b.setValue(!b.getValue());
                    } else if (s instanceof Setting.ModeSetting m) {
                        if (button == 1) m.cycleBackward(); else m.cycle();
                    } else if (s instanceof Setting.SliderSetting sl) {
                        draggingSlider = sl;
                        sliderTrackX = rx + 24f;
                        sliderTrackW = rw - 48f;
                        updateSliderFromMouse(pmx);
                    } else if (s instanceof Setting.ColorSetting c) {
                        int[] palette = {0xFFE0F2FE, 0xFF38BDF8, 0xFF8B5CF6, 0xFFA855F7, 0xFFEC4899, 0xFF22C55E, 0xFFFACC15};
                        for (int i = 0; i < palette.length; i++) {
                            float sx = rx + 24f + i * 31f;
                            if (Render2D.isHovered(pmx, pmy, sx, sy + 25f, 22f, 16f)) {
                                c.setValue(palette[i]);
                                break;
                            }
                        }
                    }
                    return true;
                }
                sy += sh + 8f;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    private void updateSliderFromMouse(double pmx) {
        if (draggingSlider == null) return;
        double frac = Math.max(0.0, Math.min(1.0, (pmx - sliderTrackX) / Math.max(1f, sliderTrackW)));
        double val = draggingSlider.getMin() + frac * (draggingSlider.getMax() - draggingSlider.getMin());
        draggingSlider.setValue(val);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSlider != null) {
            updateSliderFromMouse(event.x() * getGuiScale());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingSlider = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float scale = getGuiScale();
        double pmx = mouseX * scale;
        float wx = getWinX();
        float winW = getWinW();
        if (pmx > wx + winW - RIGHT_W - 10f) {
            targetSettingsScroll = Math.max(0f, Math.min(maxSettingsScroll, targetSettingsScroll - (float) verticalAmount * 28f));
        } else {
            targetScrollOffset = Math.max(0f, Math.min(maxScroll, targetScrollOffset - (float) verticalAmount * 34f));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (profileInputFocused && activeNavIdx == 4) {
            if (event.key() == GLFW.GLFW_KEY_BACKSPACE && !newProfileName.isEmpty()) {
                newProfileName = newProfileName.substring(0, newProfileName.length() - 1);
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                profileInputFocused = false;
                return true;
            }
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            Minecraft.getInstance().setScreen(null);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (profileInputFocused && activeNavIdx == 4) {
            char ch = (char) event.codepoint();
            if (ch >= 32 && newProfileName.length() < 20) {
                newProfileName += ch;
                return true;
            }
        }
        return super.charTyped(event);
    }
}
