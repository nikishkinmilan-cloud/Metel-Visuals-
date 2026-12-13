package com.metel.visuals.ui;

import com.metel.visuals.config.ModuleConfig;
import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.Category;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.Setting;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * Crisp 1:1 physical-pixel ClickGUI inspired by PulseVisuals.
 * Bypasses integer GUI scaling so rounded corners, pills, and typography are razor-sharp.
 */
public class ClickGuiScreen extends Screen {
    private static final float MAX_WIN_W = 820f;
    private static final float MAX_WIN_H = 470f;
    private static final float SETTINGS_W = 286f;
    private static final float DOCK_H = 46f;

    private Category activeCategory = Category.VISUALS;
    private Module selectedModule = null;
    private float settingsSlideAnim = 0f;
    private float openAnim = 0f;
    private float scrollOffset = 0f;
    private float maxScroll = 0f;

    private String searchQuery = "";
    private boolean searchFocused = false;
    private String newProfileName = "WinterPvP";
    private boolean profileInputFocused = false;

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
        openAnim = 0.08f;
    }

    @Override
    public void onClose() {
        ModuleConfig.saveDefault();
        super.onClose();
    }

    private float getGuiScale() {
        Minecraft mc = Minecraft.getInstance();
        return (float) Math.max(1.0, mc.getWindow().getGuiScale());
    }

    private float getPhysW() {
        return Minecraft.getInstance().getWindow().getWidth();
    }

    private float getPhysH() {
        return Minecraft.getInstance().getWindow().getHeight();
    }

    private float getWinW() {
        return Math.min(MAX_WIN_W, Math.max(520f, getPhysW() - 64f));
    }

    private float getWinH() {
        return Math.min(MAX_WIN_H, Math.max(320f, getPhysH() - 124f));
    }

    private float getWinX() {
        float winW = getWinW();
        float physW = getPhysW();
        float totalWithSide = winW + 16f + SETTINGS_W;
        if (settingsSlideAnim > 0.02f && totalWithSide <= physW - 32f) {
            return (physW - winW - (SETTINGS_W + 16f) * settingsSlideAnim) * 0.5f;
        }
        return (physW - winW) * 0.5f;
    }

    private float getWinY() {
        return Math.max(20f, (getPhysH() - getWinH() - DOCK_H - 16f) * 0.5f);
    }

    private float getSettingsPanelX(float wx, float winW) {
        float physW = getPhysW();
        float externalX = wx + winW + 14f;
        if (externalX + SETTINGS_W <= physW - 16f) {
            return externalX;
        }
        return wx + winW - SETTINGS_W - 14f;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!MetelSecurity.isVerified()) {
            Minecraft.getInstance().setScreen(null);
            return;
        }

        float guiScale = getGuiScale();
        float physW = getPhysW();
        float physH = getPhysH();
        float pmx = mouseX * guiScale;
        float pmy = mouseY * guiScale;

        VisualModules.GuiThemeSettings theme = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
        boolean animEnabled = theme == null || theme.animations.getValue();
        int accent = theme != null ? theme.accentColor.getValue() : 0xFF38BDF8;
        int bgAlpha = theme != null ? Math.round(theme.bgOpacity.getValue().floatValue() * 2.45f) : 220;

        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, 0.24f) : 1f;
        float targetSlide = (selectedModule != null && activeCategory != Category.PROFILES) ? 1f : 0f;
        settingsSlideAnim = animEnabled ? Render2D.lerp(settingsSlideAnim, targetSlide, 0.24f) : targetSlide;

        g.pose().pushMatrix();
        g.pose().scale(1f / guiScale, 1f / guiScale);

        // Soft backdrop
        g.fill(0, 0, Math.round(physW), Math.round(physH), Render2D.withAlpha(0x050912, Math.round(135 * openAnim)));

        // Optional snowfall in physical pixels
        VisualModules.SnowfallEffect snow = ModuleManager.get().getModule(VisualModules.SnowfallEffect.class);
        if (snow == null || snow.isEnabled()) {
            int count = snow != null ? snow.density.getValue().intValue() : 55;
            Render2D.renderSnowfall(g, Math.round(physW), Math.round(physH), count, openAnim * 0.8f);
        }

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 18f;

        // Main Window Container
        Render2D.fillRoundedGradientVertical(g, wx, wy, winW, winH, 16f,
                Render2D.withAlpha(0x0B1220, bgAlpha),
                Render2D.withAlpha(0x0F172A, bgAlpha));
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 16f, 1.5f, Render2D.withAlpha(accent, 115));

        MetelFontRenderer font = MetelFontRenderer.get();

        // Top Header Bar
        Render2D.fillRoundedRect(g, wx + 12f, wy + 12f, winW - 24f, 50f, 12f, 0xA8070D19);
        Render2D.drawRoundedOutline(g, wx + 12f, wy + 12f, winW - 24f, 50f, 12f, 1f, Render2D.withAlpha(0xBAE6FD, 30));

        font.drawStringWithShadow(g, "❄ METEL", wx + 26f, wy + 26f, 19f, 0xFFF8FAFC);

        // Version pill
        float verX = wx + 126f;
        Render2D.fillRoundedRect(g, verX, wy + 25f, 70f, 22f, 7f, Render2D.withAlpha(accent, 38));
        Render2D.drawRoundedOutline(g, verX, wy + 25f, 70f, 22f, 7f, 1f, Render2D.withAlpha(accent, 110));
        font.drawCenteredString(g, "1.21.11", verX + 35f, wy + 30f, 12.5f, accent);

        // Search Bar on right of header
        float searchW = Math.min(270f, winW * 0.34f);
        float searchX = wx + winW - 24f - searchW;
        float searchY = wy + 20f;
        Render2D.fillRoundedRect(g, searchX, searchY, searchW, 34f, 10f, 0xCC0B1324);
        Render2D.drawRoundedOutline(g, searchX, searchY, searchW, 34f, 10f, 1.2f,
                searchFocused ? accent : Render2D.withAlpha(0xBAE6FD, 42));

        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск модулей..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        font.drawString(g, font.trimToWidth(searchLabel, searchW - 24f, 13.5f),
                searchX + 12f, searchY + 9.5f, 13.5f,
                searchQuery.isEmpty() && !searchFocused ? 0xFF64748B : 0xFFE2E8F0);

        // Body Area
        float contentX = wx + 18f;
        float contentW = winW - 36f;
        float bodyY = wy + 74f;
        float bodyH = winH - 88f;

        if (activeCategory == Category.PROFILES) {
            renderProfilesView(g, font, contentX, bodyY, contentW, pmx, pmy, accent);
        } else {
            renderModulesGrid(g, font, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
        }

        // Floating Side Settings Panel
        if (settingsSlideAnim > 0.03f && selectedModule != null && activeCategory != Category.PROFILES) {
            float panelX = getSettingsPanelX(wx, winW);
            float panelY = wy + (1f - settingsSlideAnim) * 10f;
            renderSettingsPanel(g, font, selectedModule, panelX, panelY, SETTINGS_W, winH, pmx, pmy, accent, bgAlpha);
        }

        // Bottom Floating Category Dock
        renderBottomDock(g, font, wx, wy + winH + 14f, winW, pmx, pmy, accent, bgAlpha);

        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderBottomDock(GuiGraphics g, MetelFontRenderer font, float wx, float dockY, float winW,
                                  float pmx, float pmy, int accent, int bgAlpha) {
        Category[] cats = Category.values();
        float itemW = Math.min(136f, (winW - 32f) / cats.length);
        float gap = 8f;
        float dockW = cats.length * itemW + (cats.length - 1) * gap + 16f;
        float dockX = wx + (winW - dockW) * 0.5f;

        Render2D.fillRoundedRect(g, dockX, dockY, dockW, DOCK_H, 14f, Render2D.withAlpha(0x0B1220, bgAlpha));
        Render2D.drawRoundedOutline(g, dockX, dockY, dockW, DOCK_H, 14f, 1.2f, Render2D.withAlpha(accent, 95));

        float ix = dockX + 8f;
        float iy = dockY + 6f;
        float itemH = DOCK_H - 12f;

        for (Category cat : cats) {
            boolean active = cat == activeCategory;
            boolean hov = Render2D.isHovered(pmx, pmy, ix, iy, itemW, itemH);

            int bg = active
                    ? Render2D.withAlpha(accent, 52)
                    : (hov ? Render2D.withAlpha(0xE2E8F0, 18) : 0x00000000);
            if (((bg >>> 24) & 0xFF) > 0) {
                Render2D.fillRoundedRect(g, ix, iy, itemW, itemH, 9f, bg);
            }
            if (active) {
                Render2D.drawRoundedOutline(g, ix, iy, itemW, itemH, 9f, 1f, Render2D.withAlpha(accent, 145));
            }

            int textCol = active ? 0xFFF8FAFC : (hov ? 0xFFBAE6FD : 0xFF94A3B8);
            font.drawCenteredString(g, cat.getIcon() + " " + cat.getDisplayName(), ix + itemW * 0.5f, iy + 9.5f, 13.5f, textCol);
            ix += itemW + gap;
        }
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                   float pmx, float pmy, int accent) {
        List<Module> list = getFilteredModules();
        int cols = w > 480f ? 2 : 1;
        float gap = 12f;
        float cardW = (w - gap * (cols - 1)) / cols;
        float cardH = 74f;

        int totalRows = (int) Math.ceil(list.size() / (double) cols);
        float totalH = totalRows * cardH + Math.max(0, totalRows - 1) * gap;
        maxScroll = Math.max(0f, totalH - h);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = x + col * (cardW + gap);
            float cy = y + row * (cardH + gap) - scrollOffset;

            if (cy < y - 6f || cy + cardH > y + h + 6f) {
                continue;
            }

            boolean hovered = Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH);
            m.stepAnimations(hovered, 0.24f);

            int cardBg = Render2D.lerpColor(0xCC0D1628, 0xE613223D, Math.max(m.getHoverAnim() * 0.55f, m.getToggleAnim() * 0.65f));
            int borderCol = m.isEnabled()
                    ? Render2D.withAlpha(accent, 180)
                    : Render2D.withAlpha(0xBAE6FD, hovered ? 75 : 30);

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 12f, cardBg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 12f, 1.2f, borderCol);

            // Icon badge
            int iconBg = m.isEnabled() ? Render2D.withAlpha(accent, 45) : 0x90131F36;
            Render2D.fillRoundedRect(g, cx + 12f, cy + 14f, 34f, 34f, 9f, iconBg);
            font.drawCenteredString(g, m.getIcon(), cx + 29f, cy + 22f, 16f, m.isEnabled() ? accent : 0xFF94A3B8);

            // Title & Description
            String title = font.trimToWidth(m.getName(), cardW - 150f, 15.5f);
            font.drawStringWithShadow(g, title, cx + 56f, cy + 14f, 15.5f, 0xFFF8FAFC);

            String desc = font.trimToWidth(m.getDescription(), cardW - 72f, 12f);
            font.drawString(g, desc, cx + 56f, cy + 39f, 12f, 0xFF94A3B8);

            // Gear settings button (if module has settings)
            if (!m.getSettings().isEmpty()) {
                float gx = cx + cardW - 86f;
                float gy = cy + 14f;
                boolean gearHov = Render2D.isHovered(pmx, pmy, gx, gy, 24f, 24f);
                boolean gearSel = selectedModule == m;
                int gearBg = gearSel ? Render2D.withAlpha(accent, 75) : (gearHov ? 0x50BAE6FD : 0x301E293B);
                Render2D.fillRoundedRect(g, gx, gy, 24f, 24f, 7f, gearBg);
                font.drawCenteredString(g, "⚙", gx + 12f, gy + 5f, 13f, gearSel ? 0xFFF8FAFC : 0xFF94A3B8);
            }

            // Smooth Pill Toggle Switch
            float swW = 42f;
            float swH = 22f;
            float swX = cx + cardW - swW - 12f;
            float swY = cy + 15f;
            int trackCol = Render2D.lerpColor(0xFF1E293B, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 11f, trackCol);
            float knobR = 8f;
            float knobCX = swX + 3f + knobR + m.getToggleAnim() * (swW - swH);
            Render2D.drawCircle(g, knobCX, swY + swH * 0.5f, knobR, 0xFFFFFFFF);
        }

        // Scroll indicator
        if (maxScroll > 2f) {
            float barX = x + w + 5f;
            float barH = Math.max(36f, h * (h / totalH));
            float barY = y + (scrollOffset / maxScroll) * (h - barH);
            Render2D.fillRoundedRect(g, barX, y, 4f, h, 2f, 0x351E293B);
            Render2D.fillRoundedRect(g, barX, barY, 4f, barH, 2f, Render2D.withAlpha(accent, 175));
        }
    }

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float x, float y, float w,
                                    float pmx, float pmy, int accent) {
        Render2D.fillRoundedRect(g, x, y, w, 58f, 12f, 0xCC0D1628);
        Render2D.drawRoundedOutline(g, x, y, w, 58f, 12f, 1.2f, Render2D.withAlpha(accent, 95));

        String inputDisplay = newProfileName + (profileInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        Render2D.fillRoundedRect(g, x + 12f, y + 12f, w - 160f, 34f, 9f, 0xCC070D19);
        Render2D.drawRoundedOutline(g, x + 12f, y + 12f, w - 160f, 34f, 9f, 1.2f,
                profileInputFocused ? accent : Render2D.withAlpha(0xBAE6FD, 45));
        font.drawString(g, inputDisplay, x + 22f, y + 21f, 14f, 0xFFE2E8F0);

        float saveBtnX = x + w - 136f;
        boolean saveHov = Render2D.isHovered(pmx, pmy, saveBtnX, y + 12f, 124f, 34f);
        Render2D.fillRoundedRect(g, saveBtnX, y + 12f, 124f, 34f, 9f, saveHov ? accent : Render2D.withAlpha(accent, 210));
        font.drawCenteredString(g, "Сохранить", saveBtnX + 62f, y + 21f, 14f, 0xFF071120);

        List<String> profiles = ModuleConfig.listProfiles();
        float py = y + 72f;
        for (String name : profiles) {
            Render2D.fillRoundedRect(g, x, py, w, 46f, 11f, 0xC40D1628);
            Render2D.drawRoundedOutline(g, x, py, w, 46f, 11f, 1f, Render2D.withAlpha(0xBAE6FD, 36));
            font.drawStringWithShadow(g, "★ " + name, x + 16f, py + 15f, 15f, 0xFFF8FAFC);

            float loadX = x + w - 180f;
            Render2D.fillRoundedRect(g, loadX, py + 8f, 112f, 30f, 8f, Render2D.withAlpha(accent, 165));
            font.drawCenteredString(g, "Загрузить", loadX + 56f, py + 16f, 13.5f, 0xFFF8FAFC);

            float delX = x + w - 58f;
            Render2D.fillRoundedRect(g, delX, py + 8f, 46f, 30f, 8f, 0xA8EF4444);
            font.drawCenteredString(g, "✕", delX + 23f, py + 16f, 13.5f, 0xFFFFFFFF);

            py += 54f;
        }
    }

    private void renderSettingsPanel(GuiGraphics g, MetelFontRenderer font, Module mod, float x, float y, float w, float h,
                                     float pmx, float pmy, int accent, int bgAlpha) {
        Render2D.fillRoundedGradientVertical(g, x, y, w, h, 15f,
                Render2D.withAlpha(0x0B1220, Math.min(245, bgAlpha + 18)),
                Render2D.withAlpha(0x0F172A, Math.min(245, bgAlpha + 18)));
        Render2D.drawRoundedOutline(g, x, y, w, h, 15f, 1.5f, Render2D.withAlpha(accent, 140));

        font.drawStringWithShadow(g, font.trimToWidth(mod.getName(), w - 58f, 17f), x + 16f, y + 16f, 17f, 0xFFF8FAFC);
        font.drawString(g, "Параметры модуля", x + 16f, y + 38f, 12f, Render2D.withAlpha(accent, 215));

        boolean closeHov = Render2D.isHovered(pmx, pmy, x + w - 40f, y + 15f, 26f, 26f);
        Render2D.fillRoundedRect(g, x + w - 40f, y + 15f, 26f, 26f, 8f, closeHov ? 0x80BAE6FD : 0x35BAE6FD);
        font.drawCenteredString(g, "✕", x + w - 27f, y + 21f, 13f, 0xFFE2E8F0);

        float sy = y + 66f;
        if (mod.getSettings().isEmpty()) {
            font.drawString(g, "Нет параметров", x + 16f, sy, 14f, 0xFF64748B);
            return;
        }

        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.BooleanSetting bs) {
                font.drawString(g, s.getName(), x + 16f, sy + 5f, 14f, 0xFFE2E8F0);
                float swW = 40f, swH = 20f;
                float swX = x + w - swW - 16f;
                Render2D.fillRoundedRect(g, swX, sy + 3f, swW, swH, 10f, bs.getValue() ? accent : 0xFF1E293B);
                float knobR = 7.2f;
                float knobCX = bs.getValue() ? swX + swW - 2.8f - knobR : swX + 2.8f + knobR;
                Render2D.drawCircle(g, knobCX, sy + 3f + swH * 0.5f, knobR, 0xFFFFFFFF);
                sy += 38f;
            } else if (s instanceof Setting.SliderSetting ss) {
                String valStr = ss.getStep() >= 1.0
                        ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                        : String.format(Locale.ROOT, "%.2f", ss.getValue());
                font.drawString(g, s.getName(), x + 16f, sy, 14f, 0xFFE2E8F0);
                float valW = font.getWidth(valStr, 13.5f);
                font.drawString(g, valStr, x + w - 16f - valW, sy, 13.5f, accent);

                float trackX = x + 16f;
                float trackY = sy + 22f;
                float trackW = w - 32f;
                float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));

                Render2D.fillRoundedRect(g, trackX, trackY, trackW, 6f, 3f, 0xFF1E293B);
                Render2D.fillRoundedRect(g, trackX, trackY, Math.max(6f, trackW * norm), 6f, 3f, accent);
                Render2D.drawCircle(g, trackX + trackW * norm, trackY + 3f, 7f, 0xFFFFFFFF);
                sy += 44f;
            } else if (s instanceof Setting.ModeSetting ms) {
                font.drawString(g, s.getName(), x + 16f, sy, 14f, 0xFFE2E8F0);
                Render2D.fillRoundedRect(g, x + 16f, sy + 20f, w - 32f, 28f, 8f, 0xCC070D19);
                Render2D.drawRoundedOutline(g, x + 16f, sy + 20f, w - 32f, 28f, 8f, 1f, Render2D.withAlpha(accent, 95));
                font.drawCenteredString(g, "‹  " + ms.getValue() + "  ›", x + w * 0.5f, sy + 26.5f, 13.5f, 0xFFE2E8F0);
                sy += 58f;
            } else if (s instanceof Setting.ColorSetting cs) {
                font.drawString(g, s.getName(), x + 16f, sy, 14f, 0xFFE2E8F0);
                int[] palette = Setting.ColorSetting.getPalette();
                float swSize = 26f;
                float sx = x + 16f;
                for (int c : palette) {
                    boolean active = cs.getValue() == c;
                    Render2D.fillRoundedRect(g, sx, sy + 21f, swSize, swSize, 7f, c);
                    if (active) {
                        Render2D.drawRoundedOutline(g, sx - 2f, sy + 19f, swSize + 4f, swSize + 4f, 8f, 2f, 0xFFFFFFFF);
                    }
                    sx += swSize + 9f;
                }
                sy += 58f;
            }
        }
    }

    private List<Module> getFilteredModules() {
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        return q.isEmpty()
                ? ModuleManager.get().getByCategory(activeCategory)
                : ModuleManager.get().getModules().stream()
                .filter(m -> m.getName().toLowerCase(Locale.ROOT).contains(q)
                        || m.getDescription().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float scale = getGuiScale();
        double pmx = event.x() * scale;
        double pmy = event.y() * scale;
        int button = event.button();

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY();

        // Side settings panel
        if (settingsSlideAnim > 0.7f && selectedModule != null && activeCategory != Category.PROFILES) {
            float panelX = getSettingsPanelX(wx, winW);
            float panelY = wy;
            if (Render2D.isHovered(pmx, pmy, panelX, panelY, SETTINGS_W, winH)) {
                if (Render2D.isHovered(pmx, pmy, panelX + SETTINGS_W - 40f, panelY + 15f, 26f, 26f)) {
                    selectedModule = null;
                    return true;
                }
                handleSettingsClick(selectedModule, panelX, panelY, SETTINGS_W, pmx, pmy);
                return true;
            }
        }

        // Bottom dock categories
        Category[] cats = Category.values();
        float itemW = Math.min(136f, (winW - 32f) / cats.length);
        float gap = 8f;
        float dockW = cats.length * itemW + (cats.length - 1) * gap + 16f;
        float dockX = wx + (winW - dockW) * 0.5f;
        float dockY = wy + winH + 14f;
        float ix = dockX + 8f;
        float iy = dockY + 6f;
        float itemH = DOCK_H - 12f;

        for (Category cat : cats) {
            if (Render2D.isHovered(pmx, pmy, ix, iy, itemW, itemH)) {
                activeCategory = cat;
                scrollOffset = 0f;
                if (cat == Category.PROFILES) {
                    selectedModule = null;
                }
                return true;
            }
            ix += itemW + gap;
        }

        // Search input
        float searchW = Math.min(270f, winW * 0.34f);
        float searchX = wx + winW - 24f - searchW;
        float searchY = wy + 20f;
        searchFocused = Render2D.isHovered(pmx, pmy, searchX, searchY, searchW, 34f);

        float contentX = wx + 18f;
        float contentW = winW - 36f;
        float bodyY = wy + 74f;
        float bodyH = winH - 88f;

        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(pmx, pmy, contentX + 12f, bodyY + 12f, contentW - 160f, 34f);

            float saveBtnX = contentX + contentW - 136f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, bodyY + 12f, 124f, 34f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }

            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 72f;
            for (String name : profiles) {
                float loadX = contentX + contentW - 180f;
                if (Render2D.isHovered(pmx, pmy, loadX, py + 8f, 112f, 30f)) {
                    ModuleConfig.loadProfile(name);
                    return true;
                }
                float delX = contentX + contentW - 58f;
                if (Render2D.isHovered(pmx, pmy, delX, py + 8f, 46f, 30f)) {
                    ModuleConfig.deleteProfile(name);
                    return true;
                }
                py += 54f;
            }
            return true;
        } else {
            profileInputFocused = false;
        }

        List<Module> list = getFilteredModules();
        int cols = contentW > 480f ? 2 : 1;
        float cardGap = 12f;
        float cardW = (contentW - cardGap * (cols - 1)) / cols;
        float cardH = 74f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = contentX + col * (cardW + cardGap);
            float cy = bodyY + row * (cardH + cardGap) - scrollOffset;

            if (cy < bodyY - 6f || cy + cardH > bodyY + bodyH + 6f) {
                continue;
            }

            if (Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH)) {
                boolean clickedGear = !m.getSettings().isEmpty()
                        && Render2D.isHovered(pmx, pmy, cx + cardW - 86f, cy + 14f, 24f, 24f);
                if (button == 1 || clickedGear) {
                    selectedModule = (selectedModule == m) ? null : m;
                } else {
                    m.toggle();
                    ModuleConfig.saveDefault();
                }
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    private void handleSettingsClick(Module mod, float x, float y, float w, double pmx, double pmy) {
        float sy = y + 66f;
        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.BooleanSetting bs) {
                if (Render2D.isHovered(pmx, pmy, x + 12f, sy, w - 24f, 32f)) {
                    bs.toggle();
                    ModuleConfig.saveDefault();
                    return;
                }
                sy += 38f;
            } else if (s instanceof Setting.SliderSetting ss) {
                float trackX = x + 16f;
                float trackW = w - 32f;
                if (Render2D.isHovered(pmx, pmy, trackX - 8f, sy + 12f, trackW + 16f, 26f)) {
                    draggingSlider = ss;
                    sliderTrackX = trackX;
                    sliderTrackW = trackW;
                    updateSlider(pmx);
                    return;
                }
                sy += 44f;
            } else if (s instanceof Setting.ModeSetting ms) {
                if (Render2D.isHovered(pmx, pmy, x + 16f, sy + 20f, w - 32f, 28f)) {
                    ms.cycle();
                    ModuleConfig.saveDefault();
                    return;
                }
                sy += 58f;
            } else if (s instanceof Setting.ColorSetting cs) {
                int[] palette = Setting.ColorSetting.getPalette();
                float sx = x + 16f;
                for (int c : palette) {
                    if (Render2D.isHovered(pmx, pmy, sx, sy + 21f, 26f, 26f)) {
                        cs.setValue(c);
                        ModuleConfig.saveDefault();
                        return;
                    }
                    sx += 35f;
                }
                sy += 58f;
            }
        }
    }

    private void updateSlider(double pmx) {
        if (draggingSlider == null || sliderTrackW <= 0f) return;
        double norm = Math.max(0.0, Math.min(1.0, (pmx - sliderTrackX) / sliderTrackW));
        double val = draggingSlider.getMin() + norm * (draggingSlider.getMax() - draggingSlider.getMin());
        draggingSlider.setValue(val);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSlider != null) {
            updateSlider(event.x() * getGuiScale());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider != null) {
            draggingSlider = null;
            ModuleConfig.saveDefault();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scrollOffset = Math.max(0f, Math.min(maxScroll, scrollOffset - (float) verticalAmount * 28f));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (selectedModule != null) {
                selectedModule = null;
                return true;
            }
            this.onClose();
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
            if (searchFocused && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                return true;
            }
            if (profileInputFocused && !newProfileName.isEmpty()) {
                newProfileName = newProfileName.substring(0, newProfileName.length() - 1);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!event.isAllowedChatCharacter()) {
            return super.charTyped(event);
        }
        String ch = event.codepointAsString();
        if (searchFocused && searchQuery.length() < 32) {
            searchQuery += ch;
            return true;
        }
        if (profileInputFocused && newProfileName.length() < 24) {
            newProfileName += ch;
            return true;
        }
        return super.charTyped(event);
    }
}
