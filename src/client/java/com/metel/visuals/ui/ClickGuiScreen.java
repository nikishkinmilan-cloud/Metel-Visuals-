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
 * Sleek, 240+ FPS 1:1 physical-pixel ClickGUI with compact floating settings popover
 * and live draggable HUD widgets.
 */
public class ClickGuiScreen extends Screen {
    private static final float MAX_WIN_W = 740f;
    private static final float MAX_WIN_H = 430f;
    private static final float POPOVER_W = 248f;

    private Category activeCategory = Category.VISUALS;
    private Module selectedModule = null;
    private float popoverAnchorX = 0f;
    private float popoverAnchorY = 0f;
    private float popoverAnim = 0f;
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
        openAnim = 0.12f;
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
        return Math.min(MAX_WIN_W, Math.max(500f, getPhysW() - 80f));
    }

    private float getWinH() {
        return Math.min(MAX_WIN_H, Math.max(320f, getPhysH() - 80f));
    }

    private float getWinX() {
        return (getPhysW() - getWinW()) * 0.5f;
    }

    private float getWinY() {
        return Math.max(20f, (getPhysH() - getWinH()) * 0.5f);
    }

    private float getPopoverH(Module mod) {
        if (mod == null || mod.getSettings().isEmpty()) return 96f;
        float h = 58f;
        for (Setting<?> s : mod.getSettings()) {
            h += (s instanceof Setting.BooleanSetting) ? 32f
                    : (s instanceof Setting.SliderSetting) ? 40f : 50f;
        }
        return Math.min(295f, h + 10f);
    }

    private float getPopoverX() {
        return Math.max(12f, Math.min(getPhysW() - POPOVER_W - 12f, popoverAnchorX));
    }

    private float getPopoverY(float popH) {
        return Math.max(12f, Math.min(getPhysH() - popH - 12f, popoverAnchorY));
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

        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, 0.28f) : 1f;
        float targetPop = (selectedModule != null && activeCategory != Category.PROFILES) ? 1f : 0f;
        popoverAnim = animEnabled ? Render2D.lerp(popoverAnim, targetPop, 0.30f) : targetPop;

        g.pose().pushMatrix();
        g.pose().scale(1f / guiScale, 1f / guiScale);

        g.fill(0, 0, Math.round(physW), Math.round(physH), Render2D.withAlpha(0x040408, Math.round(105 * openAnim)));

        VisualModules.SnowfallEffect snow = ModuleManager.get().getModule(VisualModules.SnowfallEffect.class);
        if (snow != null && snow.isEnabled()) {
            Render2D.renderSnowfall(g, Math.round(physW), Math.round(physH), snow.density.getValue().intValue(), openAnim * 0.55f);
        }

        renderHudEditHints(g, guiScale, pmx, pmy, accent);

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 14f;

        // Main Window
        Render2D.fillRoundedGradientVertical(g, wx, wy, winW, winH, 16f,
                Render2D.withAlpha(0x0B0B13, bgAlpha),
                Render2D.withAlpha(0x100F1B, bgAlpha));
        Render2D.fillRoundedRect(g, wx + winW * 0.28f, wy, winW * 0.44f, 2f, 1f, Render2D.withAlpha(accent, 150));
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 16f, 1f, 0x18FFFFFF);

        MetelFontRenderer font = MetelFontRenderer.get();

        // Top Tabs
        float tabX = wx + 22f;
        float tabY = wy + 19f;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category cat = cats[i];
            String label = cat.getDisplayName();
            float tw = font.getWidth(label, 14f);
            boolean active = cat == activeCategory;
            boolean hov = Render2D.isHovered(pmx, pmy, tabX - 4f, tabY - 6f, tw + 8f, 24f);

            int col = active ? 0xFFF8FAFC : (hov ? 0xFFCBD5E1 : 0xFF64748B);
            font.drawString(g, label, tabX, tabY, 14f, col);
            if (active) {
                Render2D.fillRoundedRect(g, tabX, tabY + 19f, tw, 2f, 1f, accent);
            }
            tabX += tw + 10f;
            if (i < cats.length - 1) {
                font.drawString(g, "/", tabX, tabY, 13.5f, 0xFF334155);
                tabX += 14f;
            }
        }

        // Theme Gear Button
        float gearBtnX = wx + winW - 46f;
        float gearBtnY = wy + 13f;
        boolean themeHov = Render2D.isHovered(pmx, pmy, gearBtnX, gearBtnY, 30f, 30f);
        Render2D.fillRoundedRect(g, gearBtnX, gearBtnY, 30f, 30f, 8f, themeHov ? 0x24FFFFFF : 0x10FFFFFF);
        font.drawCenteredString(g, "⚙", gearBtnX + 15f, gearBtnY + 8f, 14f, themeHov ? 0xFFF8FAFC : 0xFF94A3B8);

        // Search Input
        float searchW = Math.min(185f, winW * 0.25f);
        float searchX = gearBtnX - searchW - 8f;
        float searchY = wy + 13f;
        Render2D.fillRoundedRect(g, searchX, searchY, searchW, 30f, 8f, 0xFF13131E);
        Render2D.drawRoundedOutline(g, searchX, searchY, searchW, 30f, 8f, 1f,
                searchFocused ? Render2D.withAlpha(accent, 180) : 0x12FFFFFF);

        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        font.drawString(g, font.trimToWidth(searchLabel, searchW - 18f, 13f),
                searchX + 10f, searchY + 8.5f, 13f,
                searchQuery.isEmpty() && !searchFocused ? 0xFF475569 : 0xFFE2E8F0);

        // Body
        float contentX = wx + 20f;
        float contentW = winW - 40f;
        float bodyY = wy + 56f;
        float bodyH = winH - 70f;

        if (activeCategory == Category.PROFILES) {
            renderProfilesView(g, font, contentX, bodyY, contentW, pmx, pmy, accent);
        } else {
            renderModulesGrid(g, font, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
        }

        // Compact Floating Settings Popover
        if (popoverAnim > 0.04f && selectedModule != null && activeCategory != Category.PROFILES) {
            float popH = getPopoverH(selectedModule);
            float px = getPopoverX();
            float py = getPopoverY(popH) + (1f - popoverAnim) * 8f;
            renderCompactPopover(g, font, selectedModule, px, py, POPOVER_W, popH, pmx, pmy, accent, bgAlpha);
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
            if (Render2D.isHovered(pmx, pmy, px, py, pw, ph) || entry.getKey().equals(draggingHudId)) {
                Render2D.drawRoundedOutline(g, px - 4f, py - 4f, pw + 8f, ph + 8f, 8f, 1.5f, accent);
            }
        }
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                   float pmx, float pmy, int accent) {
        List<Module> list = getFilteredModules();
        int cols = w > 450f ? 2 : 1;
        float gap = 10f;
        float cardW = (w - gap * (cols - 1)) / cols;
        float cardH = 50f;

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

            if (cy < y - 4f || cy + cardH > y + h + 4f) {
                continue;
            }

            boolean hovered = Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH);
            m.stepAnimations(hovered, 0.25f);

            int baseBg = Render2D.lerpColor(0xFF13131E, 0xFF181526, m.getToggleAnim());
            int cardBg = Render2D.lerpColor(baseBg, 0xFF1E1A30, m.getHoverAnim() * 0.45f);
            int borderCol = m.isEnabled()
                    ? Render2D.withAlpha(accent, 75)
                    : (hovered ? 0x22FFFFFF : 0x0CFFFFFF);

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 10f, cardBg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 10f, 1f, borderCol);

            int titleCol = m.isEnabled() ? 0xFFF8FAFC : (hovered ? 0xFFCBD5E1 : 0xFF64748B);
            String title = font.trimToWidth(m.getName(), cardW - 104f, 14f);
            font.drawString(g, title, cx + 15f, cy + 10f, 14f, titleCol);

            String desc = font.trimToWidth(m.getDescription(), cardW - 104f, 11f);
            font.drawString(g, desc, cx + 15f, cy + 29f, 11f, 0xFF475569);

            if (!m.getSettings().isEmpty()) {
                float gx = cx + cardW - 76f;
                float gy = cy + 14f;
                boolean gearHov = Render2D.isHovered(pmx, pmy, gx, gy, 22f, 22f);
                boolean gearSel = selectedModule == m;
                if (gearHov || gearSel) {
                    Render2D.fillRoundedRect(g, gx, gy, 22f, 22f, 6f, gearSel ? Render2D.withAlpha(accent, 65) : 0x18FFFFFF);
                }
                font.drawCenteredString(g, "⚙", gx + 11f, gy + 4.5f, 12.5f, gearSel ? accent : (gearHov ? 0xFFF8FAFC : 0xFF475569));
            }

            float swW = 36f;
            float swH = 18f;
            float swX = cx + cardW - swW - 14f;
            float swY = cy + 16f;
            int trackCol = Render2D.lerpColor(0xFF232334, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 9f, trackCol);
            float knobR = 6.5f;
            float knobCX = swX + 2.5f + knobR + m.getToggleAnim() * (swW - swH);
            int knobCol = Render2D.lerpColor(0xFF64748B, 0xFFFFFFFF, m.getToggleAnim());
            Render2D.drawCircle(g, knobCX, swY + swH * 0.5f, knobR, knobCol);
        }

        if (maxScroll > 2f) {
            float barX = x + w + 6f;
            float barH = Math.max(32f, h * (h / totalH));
            float barY = y + (scrollOffset / maxScroll) * (h - barH);
            Render2D.fillRoundedRect(g, barX, y, 3.5f, h, 2f, 0x20FFFFFF);
            Render2D.fillRoundedRect(g, barX, barY, 3.5f, barH, 2f, Render2D.withAlpha(accent, 175));
        }
    }

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float x, float y, float w,
                                    float pmx, float pmy, int accent) {
        Render2D.fillRoundedRect(g, x, y, w, 52f, 10f, 0xFF13131E);
        Render2D.drawRoundedOutline(g, x, y, w, 52f, 10f, 1f, 0x16FFFFFF);

        String inputDisplay = newProfileName + (profileInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        Render2D.fillRoundedRect(g, x + 10f, y + 10f, w - 146f, 32f, 8f, 0xFF0B0B12);
        Render2D.drawRoundedOutline(g, x + 10f, y + 10f, w - 146f, 32f, 8f, 1f, profileInputFocused ? accent : 0x18FFFFFF);
        font.drawString(g, inputDisplay, x + 18f, y + 19f, 13.5f, 0xFFE2E8F0);

        float saveBtnX = x + w - 126f;
        boolean saveHov = Render2D.isHovered(pmx, pmy, saveBtnX, y + 10f, 116f, 32f);
        Render2D.fillRoundedRect(g, saveBtnX, y + 10f, 116f, 32f, 8f, saveHov ? accent : Render2D.withAlpha(accent, 210));
        font.drawCenteredString(g, "Сохранить", saveBtnX + 58f, y + 19f, 13.5f, 0xFFF8FAFC);

        List<String> profiles = ModuleConfig.listProfiles();
        float py = y + 64f;
        for (String name : profiles) {
            Render2D.fillRoundedRect(g, x, py, w, 42f, 10f, 0xFF13131E);
            Render2D.drawRoundedOutline(g, x, py, w, 42f, 10f, 1f, 0x10FFFFFF);
            font.drawString(g, "★ " + name, x + 14f, py + 13.5f, 14f, 0xFFF8FAFC);

            float loadX = x + w - 166f;
            Render2D.fillRoundedRect(g, loadX, py + 7f, 104f, 28f, 7f, Render2D.withAlpha(accent, 175));
            font.drawCenteredString(g, "Загрузить", loadX + 52f, py + 14.5f, 13f, 0xFFF8FAFC);

            float delX = x + w - 54f;
            Render2D.fillRoundedRect(g, delX, py + 7f, 44f, 28f, 7f, 0xA8EF4444);
            font.drawCenteredString(g, "✕", delX + 22f, py + 14.5f, 13f, 0xFFFFFFFF);

            py += 48f;
        }
    }

    private void renderCompactPopover(GuiGraphics g, MetelFontRenderer font, Module mod, float x, float y, float w, float h,
                                      float pmx, float pmy, int accent, int bgAlpha) {
        // Subtle shadow + compact obsidian popover
        Render2D.fillRoundedRect(g, x + 3f, y + 4f, w, h, 13f, 0x70000000);
        Render2D.fillRoundedGradientVertical(g, x, y, w, h, 13f,
                Render2D.withAlpha(0x10101A, Math.min(252, bgAlpha + 18)),
                Render2D.withAlpha(0x151324, Math.min(252, bgAlpha + 18)));
        Render2D.drawRoundedOutline(g, x, y, w, h, 13f, 1f, Render2D.withAlpha(accent, 130));

        font.drawString(g, font.trimToWidth(mod.getName(), w - 50f, 14.5f), x + 14f, y + 12f, 14.5f, 0xFFF8FAFC);
        font.drawString(g, "Настройки", x + 14f, y + 30f, 11f, accent);

        boolean closeHov = Render2D.isHovered(pmx, pmy, x + w - 34f, y + 11f, 22f, 22f);
        Render2D.fillRoundedRect(g, x + w - 34f, y + 11f, 22f, 22f, 6f, closeHov ? 0x28FFFFFF : 0x12FFFFFF);
        font.drawCenteredString(g, "✕", x + w - 23f, y + 16f, 11.5f, 0xFFE2E8F0);

        float bodyTop = y + 50f;
        float bodyBot = y + h - 8f;
        float sy = bodyTop - settingsScroll;

        if (mod.getSettings().isEmpty()) {
            font.drawString(g, "Нет параметров", x + 14f, bodyTop, 13f, 0xFF64748B);
            return;
        }

        float totalH = 0f;
        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 32f
                    : (s instanceof Setting.SliderSetting) ? 40f : 50f;
            totalH += itemH;

            if (sy >= bodyTop - 4f && sy + itemH <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    font.drawString(g, s.getName(), x + 14f, sy + 4f, 12.5f, 0xFFE2E8F0);
                    float swW = 34f, swH = 17f;
                    float swX = x + w - swW - 14f;
                    Render2D.fillRoundedRect(g, swX, sy + 2.5f, swW, swH, 8.5f, bs.getValue() ? accent : 0xFF232334);
                    float knobR = 6f;
                    float knobCX = bs.getValue() ? swX + swW - 2.5f - knobR : swX + 2.5f + knobR;
                    Render2D.drawCircle(g, knobCX, sy + 2.5f + swH * 0.5f, knobR, 0xFFFFFFFF);
                } else if (s instanceof Setting.SliderSetting ss) {
                    String valStr = ss.getStep() >= 1.0
                            ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                            : String.format(Locale.ROOT, "%.2f", ss.getValue());
                    font.drawString(g, s.getName(), x + 14f, sy, 12.5f, 0xFFE2E8F0);
                    float valW = font.getWidth(valStr, 12f);
                    font.drawString(g, valStr, x + w - 14f - valW, sy, 12f, accent);

                    float trackX = x + 14f;
                    float trackY = sy + 19f;
                    float trackW = w - 28f;
                    float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));

                    Render2D.fillRoundedRect(g, trackX, trackY, trackW, 4.5f, 2.2f, 0xFF232334);
                    Render2D.fillRoundedRect(g, trackX, trackY, Math.max(4.5f, trackW * norm), 4.5f, 2.2f, accent);
                    Render2D.drawCircle(g, trackX + trackW * norm, trackY + 2.25f, 5.5f, 0xFFFFFFFF);
                } else if (s instanceof Setting.ModeSetting ms) {
                    font.drawString(g, s.getName(), x + 14f, sy, 12.5f, 0xFFE2E8F0);
                    Render2D.fillRoundedRect(g, x + 14f, sy + 17f, w - 28f, 24f, 7f, 0xFF141420);
                    Render2D.drawRoundedOutline(g, x + 14f, sy + 17f, w - 28f, 24f, 7f, 1f, Render2D.withAlpha(accent, 90));
                    font.drawCenteredString(g, "‹  " + ms.getValue() + "  ›", x + w * 0.5f, sy + 23f, 12f, 0xFFE2E8F0);
                } else if (s instanceof Setting.ColorSetting cs) {
                    font.drawString(g, s.getName(), x + 14f, sy, 12.5f, 0xFFE2E8F0);
                    int[] palette = Setting.ColorSetting.getPalette();
                    float swSize = 22f;
                    float sx = x + 14f;
                    for (int c : palette) {
                        boolean active = cs.getValue() == c;
                        Render2D.fillRoundedRect(g, sx, sy + 18f, swSize, swSize, 6f, c);
                        if (active) {
                            Render2D.drawRoundedOutline(g, sx - 2f, sy + 16f, swSize + 4f, swSize + 4f, 7f, 1.5f, 0xFFFFFFFF);
                        }
                        sx += swSize + 8f;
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

        if (popoverAnim > 0.7f && selectedModule != null && activeCategory != Category.PROFILES) {
            float popH = getPopoverH(selectedModule);
            float px = getPopoverX();
            float py = getPopoverY(popH);
            if (Render2D.isHovered(pmx, pmy, px, py, POPOVER_W, popH)) {
                if (Render2D.isHovered(pmx, pmy, px + POPOVER_W - 34f, py + 11f, 22f, 22f)) {
                    selectedModule = null;
                    return true;
                }
                handlePopoverClick(selectedModule, px, py, POPOVER_W, popH, pmx, pmy);
                return true;
            }
        }

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY();

        if (!Render2D.isHovered(pmx, pmy, wx, wy, winW, winH)) {
            if (selectedModule != null) {
                selectedModule = null;
                return true;
            }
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

        // Top Tabs
        MetelFontRenderer font = MetelFontRenderer.get();
        float tabX = wx + 22f;
        float tabY = wy + 19f;
        for (Category cat : Category.values()) {
            String label = cat.getDisplayName();
            float tw = font.getWidth(label, 14f);
            if (Render2D.isHovered(pmx, pmy, tabX - 4f, tabY - 6f, tw + 8f, 24f)) {
                activeCategory = cat;
                scrollOffset = 0f;
                selectedModule = null;
                return true;
            }
            tabX += tw + 24f;
        }

        // Theme gear
        float gearBtnX = wx + winW - 46f;
        float gearBtnY = wy + 13f;
        if (Render2D.isHovered(pmx, pmy, gearBtnX, gearBtnY, 30f, 30f)) {
            VisualModules.GuiThemeSettings themeMod = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
            if (themeMod != null) {
                selectedModule = (selectedModule == themeMod) ? null : themeMod;
                popoverAnchorX = gearBtnX - POPOVER_W + 30f;
                popoverAnchorY = gearBtnY + 36f;
                settingsScroll = 0f;
            }
            return true;
        }

        // Search
        float searchW = Math.min(185f, winW * 0.25f);
        float searchX = gearBtnX - searchW - 8f;
        float searchY = wy + 13f;
        searchFocused = Render2D.isHovered(pmx, pmy, searchX, searchY, searchW, 30f);

        float contentX = wx + 20f;
        float contentW = winW - 40f;
        float bodyY = wy + 56f;
        float bodyH = winH - 70f;

        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(pmx, pmy, contentX + 10f, bodyY + 10f, contentW - 146f, 32f);
            float saveBtnX = contentX + contentW - 126f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, bodyY + 10f, 116f, 32f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }
            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 64f;
            for (String name : profiles) {
                float loadX = contentX + contentW - 166f;
                if (Render2D.isHovered(pmx, pmy, loadX, py + 7f, 104f, 28f)) {
                    ModuleConfig.loadProfile(name);
                    return true;
                }
                float delX = contentX + contentW - 54f;
                if (Render2D.isHovered(pmx, pmy, delX, py + 7f, 44f, 28f)) {
                    ModuleConfig.deleteProfile(name);
                    return true;
                }
                py += 48f;
            }
            return true;
        } else {
            profileInputFocused = false;
        }

        List<Module> list = getFilteredModules();
        int cols = contentW > 450f ? 2 : 1;
        float gap = 10f;
        float cardW = (contentW - gap * (cols - 1)) / cols;
        float cardH = 50f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = contentX + col * (cardW + gap);
            float cy = bodyY + row * (cardH + gap) - scrollOffset;

            if (cy < bodyY - 4f || cy + cardH > bodyY + bodyH + 4f) continue;

            if (Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH)) {
                boolean clickedGear = !m.getSettings().isEmpty()
                        && Render2D.isHovered(pmx, pmy, cx + cardW - 76f, cy + 14f, 22f, 22f);
                if (button == 1 || clickedGear) {
                    if (selectedModule == m) {
                        selectedModule = null;
                    } else {
                        selectedModule = m;
                        popoverAnchorX = (float) pmx + 10f;
                        popoverAnchorY = (float) pmy - 12f;
                        settingsScroll = 0f;
                    }
                } else {
                    m.toggle();
                    ModuleConfig.saveDefault();
                }
                return true;
            }
        }

        selectedModule = null;
        return super.mouseClicked(event, doubleClick);
    }

    private void handlePopoverClick(Module mod, float x, float y, float w, float h, double pmx, double pmy) {
        float bodyTop = y + 50f;
        float bodyBot = y + h - 8f;
        float sy = bodyTop - settingsScroll;

        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 32f
                    : (s instanceof Setting.SliderSetting) ? 40f : 50f;
            if (sy >= bodyTop - 4f && sy + itemH <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    if (Render2D.isHovered(pmx, pmy, x + 10f, sy, w - 20f, 28f)) {
                        bs.toggle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.SliderSetting ss) {
                    float trackX = x + 14f;
                    float trackW = w - 28f;
                    if (Render2D.isHovered(pmx, pmy, trackX - 8f, sy + 10f, trackW + 16f, 24f)) {
                        draggingSlider = ss;
                        sliderTrackX = trackX;
                        sliderTrackW = trackW;
                        updateSlider(pmx);
                        return;
                    }
                } else if (s instanceof Setting.ModeSetting ms) {
                    if (Render2D.isHovered(pmx, pmy, x + 14f, sy + 17f, w - 28f, 24f)) {
                        ms.cycle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.ColorSetting cs) {
                    int[] palette = Setting.ColorSetting.getPalette();
                    float sx = x + 14f;
                    for (int c : palette) {
                        if (Render2D.isHovered(pmx, pmy, sx, sy + 18f, 22f, 22f)) {
                            cs.setValue(c);
                            ModuleConfig.saveDefault();
                            return;
                        }
                        sx += 30f;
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

        if (popoverAnim > 0.7f && selectedModule != null && activeCategory != Category.PROFILES) {
            float popH = getPopoverH(selectedModule);
            float px = getPopoverX();
            float py = getPopoverY(popH);
            if (Render2D.isHovered(pmx, pmy, px, py, POPOVER_W, popH)) {
                settingsScroll = Math.max(0f, Math.min(maxSettingsScroll, settingsScroll - (float) verticalAmount * 24f));
                return true;
            }
        }

        scrollOffset = Math.max(0f, Math.min(maxScroll, scrollOffset - (float) verticalAmount * 26f));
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
