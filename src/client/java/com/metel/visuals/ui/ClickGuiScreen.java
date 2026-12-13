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
 * Obsidian-dark, crisp 1:1 physical-pixel ClickGUI matching the modern Pulse/Obsidian layout:
 * - Top slash-separated category tabs + search bar + theme gear
 * - Sleek 2-column module cards with smooth pill toggles
 * - Scrollable floating side settings panel
 * - Live draggable HUD widgets right behind/around the menu
 */
public class ClickGuiScreen extends Screen {
    private static final float MAX_WIN_W = 840f;
    private static final float MAX_WIN_H = 490f;
    private static final float SETTINGS_W = 300f;

    private Category activeCategory = Category.VISUALS;
    private Module selectedModule = null;
    private float settingsSlideAnim = 0f;
    private float openAnim = 0f;
    private float scrollOffset = 0f;
    private float maxScroll = 0f;
    private float settingsScroll = 0f;
    private float maxSettingsScroll = 0f;

    private String searchQuery = "";
    private boolean searchFocused = false;
    private String newProfileName = "WinterPvP";
    private boolean profileInputFocused = false;

    private Setting.SliderSetting draggingSlider = null;
    private float sliderTrackX = 0f;
    private float sliderTrackW = 0f;

    private String draggingHudId = null;
    private float hudDragOffsetX = 0f;
    private float hudDragOffsetY = 0f;
    private boolean draggingHand = false;
    private double prevHandDragX = 0.0;
    private double prevHandDragY = 0.0;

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
        return Math.min(MAX_WIN_W, Math.max(540f, getPhysW() - 80f));
    }

    private float getWinH() {
        return Math.min(MAX_WIN_H, Math.max(340f, getPhysH() - 90f));
    }

    private float getWinX() {
        float winW = getWinW();
        float physW = getPhysW();
        if (settingsSlideAnim > 0.02f && winW + 16f + SETTINGS_W <= physW - 32f) {
            return (physW - winW - (SETTINGS_W + 16f) * settingsSlideAnim) * 0.5f;
        }
        return (physW - winW) * 0.5f;
    }

    private float getWinY() {
        return Math.max(24f, (getPhysH() - getWinH()) * 0.5f);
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
        int accent = theme != null ? theme.accentColor.getValue() : 0xFF8B5CF6;
        int bgAlpha = theme != null ? Math.round(theme.bgOpacity.getValue().floatValue() * 2.52f) : 230;

        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, 0.25f) : 1f;
        float targetSlide = (selectedModule != null && activeCategory != Category.PROFILES) ? 1f : 0f;
        settingsSlideAnim = animEnabled ? Render2D.lerp(settingsSlideAnim, targetSlide, 0.25f) : targetSlide;

        g.pose().pushMatrix();
        g.pose().scale(1f / guiScale, 1f / guiScale);

        // Soft dark vignette backdrop
        g.fill(0, 0, Math.round(physW), Math.round(physH), Render2D.withAlpha(0x040408, Math.round(115 * openAnim)));

        // Subtle snowfall in physical pixels
        VisualModules.SnowfallEffect snow = ModuleManager.get().getModule(VisualModules.SnowfallEffect.class);
        if (snow == null || snow.isEnabled()) {
            int count = snow != null ? snow.density.getValue().intValue() : 45;
            Render2D.renderSnowfall(g, Math.round(physW), Math.round(physH), count, openAnim * 0.6f);
        }

        // Subtle HUD drag outlines when hovering HUD widgets outside main window
        renderHudEditHints(g, guiScale, pmx, pmy, accent);

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 16f;

        // Main Obsidian Window
        Render2D.fillRoundedGradientVertical(g, wx, wy, winW, winH, 18f,
                Render2D.withAlpha(0x0C0C14, bgAlpha),
                Render2D.withAlpha(0x100F1B, bgAlpha));
        // Subtle top-glow bar
        Render2D.fillRoundedRect(g, wx + winW * 0.25f, wy, winW * 0.5f, 2f, 1f, Render2D.withAlpha(accent, 140));
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 18f, 1f, 0x18FFFFFF);

        MetelFontRenderer font = MetelFontRenderer.get();

        // Top Navigation Bar: Slash-separated tabs on left, Search + Theme Gear on right
        float tabX = wx + 26f;
        float tabY = wy + 22f;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category cat = cats[i];
            String label = cat.getDisplayName();
            float tw = font.getWidth(label, 14.5f);
            boolean active = cat == activeCategory;
            boolean hov = Render2D.isHovered(pmx, pmy, tabX - 4f, tabY - 6f, tw + 8f, 26f);

            int col = active ? 0xFFF8FAFC : (hov ? 0xFFCBD5E1 : 0xFF64748B);
            font.drawString(g, label, tabX, tabY, 14.5f, col);
            if (active) {
                Render2D.fillRoundedRect(g, tabX, tabY + 21f, tw, 2f, 1f, accent);
            }
            tabX += tw + 12f;
            if (i < cats.length - 1) {
                font.drawString(g, "/", tabX, tabY, 14f, 0xFF334155);
                tabX += 16f;
            }
        }

        // Theme Gear Button (top right)
        float gearBtnX = wx + winW - 50f;
        float gearBtnY = wy + 16f;
        boolean themeHov = Render2D.isHovered(pmx, pmy, gearBtnX, gearBtnY, 32f, 32f);
        Render2D.fillRoundedRect(g, gearBtnX, gearBtnY, 32f, 32f, 9f, themeHov ? 0x24FFFFFF : 0x10FFFFFF);
        font.drawCenteredString(g, "⚙", gearBtnX + 16f, gearBtnY + 8.5f, 15f, themeHov ? 0xFFF8FAFC : 0xFF94A3B8);

        // Search Input (next to gear)
        float searchW = Math.min(220f, winW * 0.28f);
        float searchX = gearBtnX - searchW - 10f;
        float searchY = wy + 16f;
        Render2D.fillRoundedRect(g, searchX, searchY, searchW, 32f, 9f, 0xFF141420);
        Render2D.drawRoundedOutline(g, searchX, searchY, searchW, 32f, 9f, 1f,
                searchFocused ? Render2D.withAlpha(accent, 180) : 0x12FFFFFF);

        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        font.drawString(g, font.trimToWidth(searchLabel, searchW - 22f, 13.5f),
                searchX + 12f, searchY + 9f, 13.5f,
                searchQuery.isEmpty() && !searchFocused ? 0xFF475569 : 0xFFE2E8F0);

        // Body Area
        float contentX = wx + 22f;
        float contentW = winW - 44f;
        float bodyY = wy + 64f;
        float bodyH = winH - 78f;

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

        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderHudEditHints(GuiGraphics g, float guiScale, float pmx, float pmy, int accent) {
        for (var entry : HudLayout.all().entrySet()) {
            HudLayout.WidgetPos wp = entry.getValue();
            if (wp.w <= 0f || wp.h <= 0f) continue;
            float px = wp.x * guiScale;
            float py = wp.y * guiScale;
            float pw = wp.w * guiScale;
            float ph = wp.h * guiScale;
            boolean hov = Render2D.isHovered(pmx, pmy, px, py, pw, ph);
            if (hov || entry.getKey().equals(draggingHudId)) {
                Render2D.drawRoundedOutline(g, px - 4f, py - 4f, pw + 8f, ph + 8f, 8f, 1.5f, accent);
            }
        }
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                   float pmx, float pmy, int accent) {
        List<Module> list = getFilteredModules();
        int cols = w > 480f ? 2 : 1;
        float gap = 12f;
        float cardW = (w - gap * (cols - 1)) / cols;
        float cardH = 56f;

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

            int baseBg = Render2D.lerpColor(0xFF13131E, 0xFF181526, m.getToggleAnim());
            int cardBg = Render2D.lerpColor(baseBg, 0xFF1E1A30, m.getHoverAnim() * 0.45f);
            int borderCol = m.isEnabled()
                    ? Render2D.withAlpha(accent, 75)
                    : (hovered ? 0x22FFFFFF : 0x0CFFFFFF);

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 12f, cardBg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 12f, 1f, borderCol);

            // Title & subtle subtitle
            int titleCol = m.isEnabled() ? 0xFFF8FAFC : (hovered ? 0xFFCBD5E1 : 0xFF64748B);
            String title = font.trimToWidth(m.getName(), cardW - 110f, 15f);
            font.drawString(g, title, cx + 18f, cy + 12f, 15f, titleCol);

            String desc = font.trimToWidth(m.getDescription(), cardW - 110f, 11.5f);
            font.drawString(g, desc, cx + 18f, cy + 33f, 11.5f, 0xFF475569);

            // Subtle settings gear button
            if (!m.getSettings().isEmpty()) {
                float gx = cx + cardW - 82f;
                float gy = cy + 16f;
                boolean gearHov = Render2D.isHovered(pmx, pmy, gx, gy, 24f, 24f);
                boolean gearSel = selectedModule == m;
                if (gearHov || gearSel) {
                    Render2D.fillRoundedRect(g, gx, gy, 24f, 24f, 7f, gearSel ? Render2D.withAlpha(accent, 65) : 0x18FFFFFF);
                }
                font.drawCenteredString(g, "⚙", gx + 12f, gy + 5f, 13f, gearSel ? accent : (gearHov ? 0xFFF8FAFC : 0xFF475569));
            }

            // Sleek Pill Toggle Switch
            float swW = 40f;
            float swH = 20f;
            float swX = cx + cardW - swW - 16f;
            float swY = cy + 18f;
            int trackCol = Render2D.lerpColor(0xFF232334, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 10f, trackCol);
            float knobR = 7.2f;
            float knobCX = swX + 2.8f + knobR + m.getToggleAnim() * (swW - swH);
            int knobCol = Render2D.lerpColor(0xFF64748B, 0xFFFFFFFF, m.getToggleAnim());
            Render2D.drawCircle(g, knobCX, swY + swH * 0.5f, knobR, knobCol);
        }

        if (maxScroll > 2f) {
            float barX = x + w + 7f;
            float barH = Math.max(36f, h * (h / totalH));
            float barY = y + (scrollOffset / maxScroll) * (h - barH);
            Render2D.fillRoundedRect(g, barX, y, 4f, h, 2f, 0x20FFFFFF);
            Render2D.fillRoundedRect(g, barX, barY, 4f, barH, 2f, Render2D.withAlpha(accent, 175));
        }
    }

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float x, float y, float w,
                                    float pmx, float pmy, int accent) {
        Render2D.fillRoundedRect(g, x, y, w, 56f, 12f, 0xFF13131E);
        Render2D.drawRoundedOutline(g, x, y, w, 56f, 12f, 1f, 0x16FFFFFF);

        String inputDisplay = newProfileName + (profileInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        Render2D.fillRoundedRect(g, x + 12f, y + 11f, w - 160f, 34f, 9f, 0xFF0B0B12);
        Render2D.drawRoundedOutline(g, x + 12f, y + 11f, w - 160f, 34f, 9f, 1f,
                profileInputFocused ? accent : 0x18FFFFFF);
        font.drawString(g, inputDisplay, x + 22f, y + 20f, 14f, 0xFFE2E8F0);

        float saveBtnX = x + w - 136f;
        boolean saveHov = Render2D.isHovered(pmx, pmy, saveBtnX, y + 11f, 124f, 34f);
        Render2D.fillRoundedRect(g, saveBtnX, y + 11f, 124f, 34f, 9f, saveHov ? accent : Render2D.withAlpha(accent, 210));
        font.drawCenteredString(g, "Сохранить", saveBtnX + 62f, y + 20f, 14f, 0xFFF8FAFC);

        List<String> profiles = ModuleConfig.listProfiles();
        float py = y + 70f;
        for (String name : profiles) {
            Render2D.fillRoundedRect(g, x, py, w, 46f, 11f, 0xFF13131E);
            Render2D.drawRoundedOutline(g, x, py, w, 46f, 11f, 1f, 0x10FFFFFF);
            font.drawString(g, "★ " + name, x + 16f, py + 15f, 14.5f, 0xFFF8FAFC);

            float loadX = x + w - 180f;
            Render2D.fillRoundedRect(g, loadX, py + 8f, 112f, 30f, 8f, Render2D.withAlpha(accent, 175));
            font.drawCenteredString(g, "Загрузить", loadX + 56f, py + 16f, 13.5f, 0xFFF8FAFC);

            float delX = x + w - 58f;
            Render2D.fillRoundedRect(g, delX, py + 8f, 46f, 30f, 8f, 0xA8EF4444);
            font.drawCenteredString(g, "✕", delX + 23f, py + 16f, 13.5f, 0xFFFFFFFF);

            py += 54f;
        }
    }

    private void renderSettingsPanel(GuiGraphics g, MetelFontRenderer font, Module mod, float x, float y, float w, float h,
                                     float pmx, float pmy, int accent, int bgAlpha) {
        Render2D.fillRoundedGradientVertical(g, x, y, w, h, 16f,
                Render2D.withAlpha(0x0C0C14, Math.min(250, bgAlpha + 15)),
                Render2D.withAlpha(0x11101C, Math.min(250, bgAlpha + 15)));
        Render2D.drawRoundedOutline(g, x, y, w, h, 16f, 1f, Render2D.withAlpha(accent, 90));

        font.drawString(g, font.trimToWidth(mod.getName(), w - 58f, 16.5f), x + 18f, y + 16f, 16.5f, 0xFFF8FAFC);
        font.drawString(g, "Настройки модуля", x + 18f, y + 37f, 12f, accent);

        boolean closeHov = Render2D.isHovered(pmx, pmy, x + w - 42f, y + 15f, 26f, 26f);
        Render2D.fillRoundedRect(g, x + w - 42f, y + 15f, 26f, 26f, 8f, closeHov ? 0x26FFFFFF : 0x12FFFFFF);
        font.drawCenteredString(g, "✕", x + w - 29f, y + 21f, 13f, 0xFFE2E8F0);

        float bodyTop = y + 64f;
        float bodyBot = y + h - 14f;
        float sy = bodyTop - settingsScroll;

        if (mod.getSettings().isEmpty()) {
            font.drawString(g, "Нет параметров", x + 18f, bodyTop, 14f, 0xFF64748B);
            return;
        }

        float totalH = 0f;
        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 36f
                    : (s instanceof Setting.SliderSetting) ? 44f : 56f;
            totalH += itemH;

            if (sy >= bodyTop - 4f && sy + itemH <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    font.drawString(g, s.getName(), x + 18f, sy + 5f, 13.5f, 0xFFE2E8F0);
                    float swW = 38f, swH = 19f;
                    float swX = x + w - swW - 18f;
                    Render2D.fillRoundedRect(g, swX, sy + 3f, swW, swH, 9.5f, bs.getValue() ? accent : 0xFF232334);
                    float knobR = 6.8f;
                    float knobCX = bs.getValue() ? swX + swW - 2.6f - knobR : swX + 2.6f + knobR;
                    Render2D.drawCircle(g, knobCX, sy + 3f + swH * 0.5f, knobR, 0xFFFFFFFF);
                } else if (s instanceof Setting.SliderSetting ss) {
                    String valStr = ss.getStep() >= 1.0
                            ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                            : String.format(Locale.ROOT, "%.2f", ss.getValue());
                    font.drawString(g, s.getName(), x + 18f, sy, 13.5f, 0xFFE2E8F0);
                    float valW = font.getWidth(valStr, 13f);
                    font.drawString(g, valStr, x + w - 18f - valW, sy, 13f, accent);

                    float trackX = x + 18f;
                    float trackY = sy + 22f;
                    float trackW = w - 36f;
                    float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));

                    Render2D.fillRoundedRect(g, trackX, trackY, trackW, 5f, 2.5f, 0xFF232334);
                    Render2D.fillRoundedRect(g, trackX, trackY, Math.max(5f, trackW * norm), 5f, 2.5f, accent);
                    Render2D.drawCircle(g, trackX + trackW * norm, trackY + 2.5f, 6.5f, 0xFFFFFFFF);
                } else if (s instanceof Setting.ModeSetting ms) {
                    font.drawString(g, s.getName(), x + 18f, sy, 13.5f, 0xFFE2E8F0);
                    Render2D.fillRoundedRect(g, x + 18f, sy + 19f, w - 36f, 28f, 8f, 0xFF141420);
                    Render2D.drawRoundedOutline(g, x + 18f, sy + 19f, w - 36f, 28f, 8f, 1f, Render2D.withAlpha(accent, 90));
                    font.drawCenteredString(g, "‹  " + ms.getValue() + "  ›", x + w * 0.5f, sy + 25.5f, 13f, 0xFFE2E8F0);
                } else if (s instanceof Setting.ColorSetting cs) {
                    font.drawString(g, s.getName(), x + 18f, sy, 13.5f, 0xFFE2E8F0);
                    int[] palette = Setting.ColorSetting.getPalette();
                    float swSize = 26f;
                    float sx = x + 18f;
                    for (int c : palette) {
                        boolean active = cs.getValue() == c;
                        Render2D.fillRoundedRect(g, sx, sy + 20f, swSize, swSize, 7f, c);
                        if (active) {
                            Render2D.drawRoundedOutline(g, sx - 2f, sy + 18f, swSize + 4f, swSize + 4f, 8f, 2f, 0xFFFFFFFF);
                        }
                        sx += swSize + 10f;
                    }
                }
            }
            sy += itemH;
        }
        maxSettingsScroll = Math.max(0f, totalH - (bodyBot - bodyTop));
        if (settingsScroll > maxSettingsScroll) settingsScroll = maxSettingsScroll;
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
                if (Render2D.isHovered(pmx, pmy, panelX + SETTINGS_W - 42f, panelY + 15f, 26f, 26f)) {
                    selectedModule = null;
                    return true;
                }
                handleSettingsClick(selectedModule, panelX, panelY, SETTINGS_W, winH, pmx, pmy);
                return true;
            }
        }

        // Check if clicking inside main window
        if (!Render2D.isHovered(pmx, pmy, wx, wy, winW, winH)) {
            // Check HUD widgets for dragging
            for (var entry : HudLayout.all().entrySet()) {
                HudLayout.WidgetPos wp = entry.getValue();
                if (wp.w <= 0f || wp.h <= 0f) continue;
                float px = wp.x * scale;
                float py = wp.y * scale;
                float pw = wp.w * scale;
                float ph = wp.h * scale;
                if (Render2D.isHovered(pmx, pmy, px - 4f, py - 4f, pw + 8f, ph + 8f)) {
                    draggingHudId = entry.getKey();
                    hudDragOffsetX = (float) event.x() - wp.x;
                    hudDragOffsetY = (float) event.y() - wp.y;
                    return true;
                }
            }

            // Double-click hand area
            double nx = pmx / Math.max(1f, getPhysW());
            double ny = pmy / Math.max(1f, getPhysH());
            int handSel = HudLayout.handleHandDoubleClick(nx, ny);
            if (handSel != 0 || HudLayout.getActiveHandEdit() != 0) {
                draggingHand = true;
                prevHandDragX = nx;
                prevHandDragY = ny;
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        // Top Navigation Tabs
        MetelFontRenderer font = MetelFontRenderer.get();
        float tabX = wx + 26f;
        float tabY = wy + 22f;
        for (Category cat : Category.values()) {
            String label = cat.getDisplayName();
            float tw = font.getWidth(label, 14.5f);
            if (Render2D.isHovered(pmx, pmy, tabX - 4f, tabY - 6f, tw + 8f, 26f)) {
                activeCategory = cat;
                scrollOffset = 0f;
                if (cat == Category.PROFILES) selectedModule = null;
                return true;
            }
            tabX += tw + 28f;
        }

        // Theme gear button
        float gearBtnX = wx + winW - 50f;
        float gearBtnY = wy + 16f;
        if (Render2D.isHovered(pmx, pmy, gearBtnX, gearBtnY, 32f, 32f)) {
            VisualModules.GuiThemeSettings themeMod = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
            if (themeMod != null) {
                selectedModule = (selectedModule == themeMod) ? null : themeMod;
                settingsScroll = 0f;
            }
            return true;
        }

        // Search Bar
        float searchW = Math.min(220f, winW * 0.28f);
        float searchX = gearBtnX - searchW - 10f;
        float searchY = wy + 16f;
        searchFocused = Render2D.isHovered(pmx, pmy, searchX, searchY, searchW, 32f);

        float contentX = wx + 22f;
        float contentW = winW - 44f;
        float bodyY = wy + 64f;
        float bodyH = winH - 78f;

        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(pmx, pmy, contentX + 12f, bodyY + 11f, contentW - 160f, 34f);

            float saveBtnX = contentX + contentW - 136f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, bodyY + 11f, 124f, 34f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }

            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 70f;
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
        float gap = 12f;
        float cardW = (contentW - gap * (cols - 1)) / cols;
        float cardH = 56f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = contentX + col * (cardW + gap);
            float cy = bodyY + row * (cardH + gap) - scrollOffset;

            if (cy < bodyY - 6f || cy + cardH > bodyY + bodyH + 6f) continue;

            if (Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH)) {
                boolean clickedGear = !m.getSettings().isEmpty()
                        && Render2D.isHovered(pmx, pmy, cx + cardW - 82f, cy + 16f, 24f, 24f);
                if (button == 1 || clickedGear) {
                    selectedModule = (selectedModule == m) ? null : m;
                    settingsScroll = 0f;
                } else {
                    m.toggle();
                    ModuleConfig.saveDefault();
                }
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    private void handleSettingsClick(Module mod, float x, float y, float w, float h, double pmx, double pmy) {
        float bodyTop = y + 64f;
        float bodyBot = y + h - 14f;
        float sy = bodyTop - settingsScroll;

        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 36f
                    : (s instanceof Setting.SliderSetting) ? 44f : 56f;
            if (sy >= bodyTop - 4f && sy + itemH <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    if (Render2D.isHovered(pmx, pmy, x + 14f, sy, w - 28f, 32f)) {
                        bs.toggle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.SliderSetting ss) {
                    float trackX = x + 18f;
                    float trackW = w - 36f;
                    if (Render2D.isHovered(pmx, pmy, trackX - 8f, sy + 12f, trackW + 16f, 26f)) {
                        draggingSlider = ss;
                        sliderTrackX = trackX;
                        sliderTrackW = trackW;
                        updateSlider(pmx);
                        return;
                    }
                } else if (s instanceof Setting.ModeSetting ms) {
                    if (Render2D.isHovered(pmx, pmy, x + 18f, sy + 19f, w - 36f, 28f)) {
                        ms.cycle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.ColorSetting cs) {
                    int[] palette = Setting.ColorSetting.getPalette();
                    float sx = x + 18f;
                    for (int c : palette) {
                        if (Render2D.isHovered(pmx, pmy, sx, sy + 20f, 26f, 26f)) {
                            cs.setValue(c);
                            ModuleConfig.saveDefault();
                            return;
                        }
                        sx += 36f;
                    }
                }
            }
            sy += itemH;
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
        float scale = getGuiScale();
        if (draggingSlider != null) {
            updateSlider(event.x() * scale);
            return true;
        }
        if (draggingHudId != null) {
            Minecraft mc = Minecraft.getInstance();
            float sw = Math.max(1f, mc.getWindow().getGuiScaledWidth());
            float sh = Math.max(1f, mc.getWindow().getGuiScaledHeight());
            HudLayout.WidgetPos wp = HudLayout.get(draggingHudId);
            wp.nx = Math.max(0.0f, Math.min(0.95f, ((float) event.x() - hudDragOffsetX) / sw));
            wp.ny = Math.max(0.0f, Math.min(0.95f, ((float) event.y() - hudDragOffsetY) / sh));
            return true;
        }
        if (draggingHand && HudLayout.getActiveHandEdit() != 0) {
            double nx = (event.x() * scale) / Math.max(1f, getPhysW());
            double ny = (event.y() * scale) / Math.max(1f, getPhysH());
            HudLayout.dragActiveHand(nx - prevHandDragX, ny - prevHandDragY);
            prevHandDragX = nx;
            prevHandDragY = ny;
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider != null || draggingHudId != null || draggingHand) {
            draggingSlider = null;
            draggingHudId = null;
            draggingHand = false;
            ModuleConfig.saveDefault();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float scale = getGuiScale();
        double pmx = mouseX * scale;
        double pmy = mouseY * scale;

        if (HudLayout.getActiveHandEdit() != 0) {
            HudLayout.scaleActiveHand(verticalAmount);
            ModuleConfig.saveDefault();
            return true;
        }

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY();

        if (settingsSlideAnim > 0.7f && selectedModule != null && activeCategory != Category.PROFILES) {
            float panelX = getSettingsPanelX(wx, winW);
            if (Render2D.isHovered(pmx, pmy, panelX, wy, SETTINGS_W, winH)) {
                settingsScroll = Math.max(0f, Math.min(maxSettingsScroll, settingsScroll - (float) verticalAmount * 26f));
                return true;
            }
        }

        scrollOffset = Math.max(0f, Math.min(maxScroll, scrollOffset - (float) verticalAmount * 28f));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (HudLayout.getActiveHandEdit() != 0) {
                HudLayout.setActiveHandEdit(0);
                return true;
            }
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
