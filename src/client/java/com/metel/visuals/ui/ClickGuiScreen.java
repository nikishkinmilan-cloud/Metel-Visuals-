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
    private static final float MAX_WIN_W = 1040f;
    private static final float MAX_WIN_H = 660f;
    private static final float POPOVER_W = 224f;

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
    private float profilesScroll = 0f;
    private float maxProfilesScroll = 0f;

    private String searchQuery = "";
    private boolean searchFocused = false;
    private long lastFrameNs = 0L;
    private float frameDeltaStep = 0.25f;
    private Category cachedCat = null;
    private String cachedQuery = null;
    private List<Module> cachedModules = null;
    private String newProfileName = "WinterPvP";
    private boolean profileInputFocused = false;

    private Setting.SliderSetting draggingSlider = null;
    private float sliderTrackX = 0f;
    private float sliderTrackW = 0f;

    private String draggingHudId = null;
    private float hudDragOffsetX = 0f;
    private float hudDragOffsetY = 0f;
    private boolean draggingHand = false;
    private int draggingHandButton = 0;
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
        float avail = Math.max(460f, getPhysW() - 48f);
        return Math.min(avail, Math.min(MAX_WIN_W, Math.max(660f, getPhysW() * 0.64f)));
    }

    private float getWinH() {
        float avail = Math.max(300f, getPhysH() - 48f);
        return Math.min(avail, Math.min(MAX_WIN_H, Math.max(440f, getPhysH() * 0.68f)));
    }

    private float getWinX() {
        return (getPhysW() - getWinW()) * 0.5f;
    }

    private float getWinY() {
        return Math.max(20f, (getPhysH() - getWinH()) * 0.5f);
    }

    private float getPopoverH(Module mod) {
        if (mod == null || mod.getSettings().isEmpty()) return 72f;
        float h = 42f;
        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.BooleanSetting) h += 24f;
            else if (s instanceof Setting.SliderSetting) h += 31f;
            else if (s instanceof Setting.ColorSetting) h += Setting.ColorSetting.getPalette().length > 7 ? 56f : 38f;
            else h += 38f;
        }
        return Math.min(340f, h + 8f);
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

        long nowNs = System.nanoTime();
        float dtSec = lastFrameNs == 0L ? 0.016f : Math.min(0.05f, (nowNs - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = nowNs;
        frameDeltaStep = Math.min(1f, 1f - (float) Math.exp(-dtSec * 18f));
        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, frameDeltaStep) : 1f;
        float targetPop = (selectedModule != null && activeCategory != Category.PROFILES) ? 1f : 0f;
        popoverAnim = animEnabled ? Render2D.lerp(popoverAnim, targetPop, frameDeltaStep) : targetPop;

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
        Render2D.fillRoundedGradientVertical(g, wx, wy, winW, winH, 12f,
                Render2D.withAlpha(0x0A0A10, bgAlpha),
                Render2D.withAlpha(0x0E0E16, bgAlpha));
        Render2D.fillRoundedRect(g, wx + winW * 0.34f, wy, winW * 0.32f, 1.5f, 1f, Render2D.withAlpha(accent, 140));
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 12f, 1f, 0x14FFFFFF);

        MetelFontRenderer font = MetelFontRenderer.get();

        // Top Tabs (adaptive sizing so tabs never collide with Search)
        float tabFont = winW < 540f ? 11.0f : 12.5f;
        float tabGap = winW < 540f ? 13f : 18f;
        float tabX = wx + 18f;
        float tabY = wy + 16f;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category cat = cats[i];
            String label = cat.getDisplayName();
            float tw = font.getWidth(label, tabFont);
            boolean active = cat == activeCategory;
            boolean hov = Render2D.isHovered(pmx, pmy, tabX - 7f, tabY - 4f, tw + 14f, 21f);

            if (active) {
                Render2D.fillRoundedRect(g, tabX - 7f, tabY - 4f, tw + 14f, 21f, 10.5f, Render2D.withAlpha(accent, 36));
                Render2D.drawRoundedOutline(g, tabX - 7f, tabY - 4f, tw + 14f, 21f, 10.5f, 1f, Render2D.withAlpha(accent, 95));
            } else if (hov) {
                Render2D.fillRoundedRect(g, tabX - 7f, tabY - 4f, tw + 14f, 21f, 10.5f, 0x10FFFFFF);
            }
            int col = active ? 0xFFF8FAFC : (hov ? 0xFFCBD5E1 : 0xFF64748B);
            font.drawString(g, label, tabX, tabY + (12.5f - tabFont) * 0.4f, tabFont, col);
            tabX += tw + 8f;
            if (i < cats.length - 1) {
                font.drawRegular(g, "/", tabX, tabY, 11.5f, 0xFF334155);
                tabX += tabGap - 8f;
            }
        }

        // Theme Gear Button (clean circular pill, no square)
        float gearBtnX = wx + winW - 40f;
        float gearBtnY = wy + 11f;
        boolean themeHov = Render2D.isHovered(pmx, pmy, gearBtnX, gearBtnY, 24f, 24f);
        if (themeHov) {
            Render2D.drawCircle(g, gearBtnX + 12f, gearBtnY + 12f, 11.5f, 0x18FFFFFF);
        }
        font.drawCenteredString(g, "⚙", gearBtnX + 12f, gearBtnY + 6f, 12f, themeHov ? accent : 0xFF94A3B8);

        // Search Input (capped to remaining space after tabs)
        float maxAvailSearch = Math.max(88f, gearBtnX - tabX - 16f);
        float searchW = Math.min(156f, Math.min(winW * 0.24f, maxAvailSearch));
        float searchX = gearBtnX - searchW - 7f;
        float searchY = wy + 11f;
        Render2D.fillRoundedRect(g, searchX, searchY, searchW, 24f, 12f, 0xFF11111A);
        Render2D.drawRoundedOutline(g, searchX, searchY, searchW, 24f, 12f, 1f,
                searchFocused ? Render2D.withAlpha(accent, 175) : 0x10FFFFFF);

        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        font.drawRegular(g, font.trimRegularToWidth(searchLabel, searchW - 16f, 11.5f),
                searchX + 9f, searchY + 6f, 11.5f,
                searchQuery.isEmpty() && !searchFocused ? 0xFF475569 : 0xFFE2E8F0);

        // Body
        float contentX = wx + 16f;
        float contentW = winW - 32f;
        float bodyY = wy + 46f;
        float bodyH = winH - 58f;

        if (activeCategory == Category.PROFILES) {
            renderProfilesView(g, font, guiScale, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
        } else {
            int scX1 = Math.max(0, Math.round(contentX));
            int scY1 = Math.max(0, Math.round(bodyY));
            int scX2 = Math.max(scX1 + 1, Math.round(contentX + contentW + 12f));
            int scY2 = Math.max(scY1 + 1, Math.round(bodyY + bodyH));
            g.enableScissor(scX1, scY1, scX2, scY2);
            renderModulesGrid(g, font, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
            g.disableScissor();
        }

        // Compact Floating Settings Popover
        if (popoverAnim > 0.04f && selectedModule != null && activeCategory != Category.PROFILES) {
            float popH = getPopoverH(selectedModule);
            float px = getPopoverX();
            float py = getPopoverY(popH) + (1f - popoverAnim) * 8f;
            renderCompactPopover(g, font, guiScale, selectedModule, px, py, POPOVER_W, popH, pmx, pmy, accent, bgAlpha);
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
        int cols = w > 760f ? 3 : (w > 420f ? 2 : 1);
        float gap = 9f;
        float cardW = (w - gap * (cols - 1)) / cols;
        float cardH = 46f;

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
            m.stepAnimations(hovered, frameDeltaStep);

            int baseBg = Render2D.lerpColor(0xFF11111A, 0xFF161522, m.getToggleAnim());
            int cardBg = Render2D.lerpColor(baseBg, 0xFF1B1A2A, m.getHoverAnim() * 0.45f);
            int borderCol = m.isEnabled()
                    ? Render2D.withAlpha(accent, 70)
                    : (hovered ? 0x1EFFFFFF : 0x0AFFFFFF);

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 8f, cardBg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 8f, 1f, borderCol);
            if (m.isEnabled()) {
                Render2D.fillRoundedRect(g, cx + 3.5f, cy + 9f, 2.5f, cardH - 18f, 1.25f, accent);
            }

            int titleCol = m.isEnabled() ? 0xFFF8FAFC : (hovered ? 0xFFCBD5E1 : 0xFF7B879B);
            String title = font.trimToWidth(m.getName(), cardW - 88f, 12.5f);
            font.drawString(g, title, cx + 12f, cy + 8f, 12.5f, titleCol);

            String desc = font.trimRegularToWidth(m.getDescription(), cardW - 88f, 10f);
            font.drawRegular(g, desc, cx + 12f, cy + 23.5f, 10f, 0xFF526074);

            if (!m.getSettings().isEmpty()) {
                float gx = cx + cardW - 65f;
                float gy = cy + 12f;
                boolean gearHov = Render2D.isHovered(pmx, pmy, gx, gy, 18f, 18f);
                boolean gearSel = selectedModule == m;
                if (gearHov || gearSel) {
                    Render2D.drawCircle(g, gx + 9f, gy + 9f, 8.5f, gearSel ? Render2D.withAlpha(accent, 50) : 0x14FFFFFF);
                }
                font.drawCenteredString(g, "⚙", gx + 9f, gy + 3.5f, 11f, gearSel ? accent : (gearHov ? 0xFFF8FAFC : 0xFF475569));
            }

            float swW = 30f;
            float swH = 15f;
            float swX = cx + cardW - swW - 11f;
            float swY = cy + 13.5f;
            int trackCol = Render2D.lerpColor(0xFF20202E, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 7.5f, trackCol);
            float knobR = 5.2f;
            float knobCX = swX + 2.3f + knobR + m.getToggleAnim() * (swW - swH);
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

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float guiScale, float x, float y, float w, float h,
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
        float listTop = y + 60f;
        float listH = Math.max(40f, h - 60f);
        float totalH = profiles.size() * 48f;
        maxProfilesScroll = Math.max(0f, totalH - listH);
        if (profilesScroll > maxProfilesScroll) profilesScroll = maxProfilesScroll;

        int scX1 = Math.max(0, Math.round(x));
        int scY1 = Math.max(0, Math.round(listTop));
        int scX2 = Math.max(scX1 + 1, Math.round(x + w));
        int scY2 = Math.max(scY1 + 1, Math.round(listTop + listH));
        g.enableScissor(scX1, scY1, scX2, scY2);

        float py = listTop + 4f - profilesScroll;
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
        g.disableScissor();
    }

    private void renderCompactPopover(GuiGraphics g, MetelFontRenderer font, float guiScale, Module mod, float x, float y, float w, float h,
                                      float pmx, float pmy, int accent, int bgAlpha) {
        // Subtle shadow + compact obsidian popover (no squares)
        Render2D.fillRoundedRect(g, x + 2f, y + 3f, w, h, 11f, 0x70000000);
        Render2D.fillRoundedGradientVertical(g, x, y, w, h, 11f,
                Render2D.withAlpha(0x0E0E17, Math.min(252, bgAlpha + 18)),
                Render2D.withAlpha(0x13121E, Math.min(252, bgAlpha + 18)));
        Render2D.drawRoundedOutline(g, x, y, w, h, 11f, 1f, Render2D.withAlpha(accent, 110));

        font.drawString(g, font.trimToWidth(mod.getName(), w - 38f, 12f), x + 11f, y + 9f, 12f, 0xFFF8FAFC);
        font.drawRegular(g, "Настройки", x + 11f, y + 23f, 9.5f, accent);

        boolean closeHov = Render2D.isHovered(pmx, pmy, x + w - 26f, y + 8f, 18f, 18f);
        if (closeHov) {
            Render2D.drawCircle(g, x + w - 17f, y + 17f, 8.5f, 0x1CFFFFFF);
        }
        font.drawCenteredString(g, "✕", x + w - 17f, y + 12f, 9.5f, closeHov ? 0xFFFFFFFF : 0xFF94A3B8);

        float bodyTop = y + 38f;
        float bodyBot = y + h - 7f;
        float sy = bodyTop - settingsScroll;

        if (mod.getSettings().isEmpty()) {
            font.drawRegular(g, "Нет параметров", x + 11f, bodyTop, 11f, 0xFF64748B);
            return;
        }

        int pScX1 = Math.max(0, Math.round(x + 2f));
        int pScY1 = Math.max(0, Math.round(bodyTop));
        int pScX2 = Math.max(pScX1 + 1, Math.round(x + w - 2f));
        int pScY2 = Math.max(pScY1 + 1, Math.round(bodyBot));
        g.enableScissor(pScX1, pScY1, pScX2, pScY2);

        float totalH = 0f;
        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 24f
                    : (s instanceof Setting.SliderSetting) ? 31f
                    : (s instanceof Setting.ColorSetting && Setting.ColorSetting.getPalette().length > 7) ? 56f : 38f;
            totalH += itemH;

            if (sy + itemH >= bodyTop - 2f && sy <= bodyBot + 2f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    font.drawRegular(g, s.getName(), x + 11f, sy + 2.5f, 10.5f, 0xFFE2E8F0);
                    float swW = 26f, swH = 13f;
                    float swX = x + w - swW - 11f;
                    Render2D.fillRoundedRect(g, swX, sy + 2f, swW, swH, 6.5f, bs.getValue() ? accent : 0xFF20202E);
                    float knobR = 4.5f;
                    float knobCX = bs.getValue() ? swX + swW - 2f - knobR : swX + 2f + knobR;
                    Render2D.drawCircle(g, knobCX, sy + 2f + swH * 0.5f, knobR, 0xFFFFFFFF);
                } else if (s instanceof Setting.SliderSetting ss) {
                    String valStr = ss.getStep() >= 1.0
                            ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                            : String.format(Locale.ROOT, "%.2f", ss.getValue());
                    font.drawRegular(g, s.getName(), x + 11f, sy, 10.5f, 0xFFE2E8F0);
                    float valW = font.getWidth(valStr, 10.5f);
                    font.drawString(g, valStr, x + w - 11f - valW, sy, 10.5f, accent);

                    float trackX = x + 11f;
                    float trackY = sy + 15f;
                    float trackW = w - 22f;
                    float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));

                    Render2D.fillRoundedRect(g, trackX, trackY, trackW, 3.5f, 1.75f, 0xFF20202E);
                    Render2D.fillRoundedRect(g, trackX, trackY, Math.max(3.5f, trackW * norm), 3.5f, 1.75f, accent);
                    Render2D.drawCircle(g, trackX + trackW * norm, trackY + 1.75f, 4.2f, 0xFFFFFFFF);
                } else if (s instanceof Setting.ModeSetting ms) {
                    font.drawRegular(g, s.getName(), x + 11f, sy, 10.5f, 0xFFE2E8F0);
                    Render2D.fillRoundedRect(g, x + 11f, sy + 14f, w - 22f, 19f, 9.5f, 0xFF141420);
                    Render2D.drawRoundedOutline(g, x + 11f, sy + 14f, w - 22f, 19f, 9.5f, 1f, Render2D.withAlpha(accent, 85));
                    font.drawCenteredString(g, "‹  " + ms.getValue() + "  ›", x + w * 0.5f, sy + 18.5f, 10.5f, 0xFFE2E8F0);
                } else if (s instanceof Setting.ColorSetting cs) {
                    font.drawRegular(g, s.getName(), x + 11f, sy, 10.5f, 0xFFE2E8F0);
                    int[] palette = Setting.ColorSetting.getPalette();
                    float dotR = 6.5f;
                    for (int ci = 0; ci < palette.length; ci++) {
                        int c = palette[ci];
                        int colIdx = ci % 7;
                        int rowIdx = ci / 7;
                        float cx = x + 12f + dotR + colIdx * 23f;
                        float cy = sy + 22f + rowIdx * 20f;
                        boolean active = cs.getValue() == c;
                        if (active) {
                            Render2D.drawCircle(g, cx, cy, dotR + 2.2f, 0xFFFFFFFF);
                            Render2D.drawCircle(g, cx, cy, dotR + 1.0f, 0xFF0E0E17);
                        }
                        Render2D.drawCircle(g, cx, cy, dotR, c);
                    }
                }
            }
            sy += itemH;
        }
        g.disableScissor();
        maxSettingsScroll = Math.max(0f, totalH - (bodyBot - bodyTop));
        if (settingsScroll > maxSettingsScroll) settingsScroll = maxSettingsScroll;
    }

    private List<Module> getFilteredModules() {
        if (cachedModules != null && cachedCat == activeCategory && searchQuery.equals(cachedQuery)) {
            return cachedModules;
        }
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<Module> all = q.isEmpty()
                ? ModuleManager.get().getByCategory(activeCategory)
                : ModuleManager.get().getModules();
        if (q.isEmpty()) {
            cachedModules = all;
        } else {
            cachedModules = all.stream()
                    .filter(m -> m.getName().toLowerCase(Locale.ROOT).contains(q)
                            || m.getDescription().toLowerCase(Locale.ROOT).contains(q))
                    .toList();
        }
        cachedCat = activeCategory;
        cachedQuery = searchQuery;
        return cachedModules;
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
                if (Render2D.isHovered(pmx, pmy, px + POPOVER_W - 26f, py + 8f, 18f, 18f)) {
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
            if (button == 1 && HudLayout.getActiveHandEdit() == 0) {
                VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
                if (ch != null && ch.isEnabled()) {
                    HudLayout.setActiveHandEdit(nx >= 0.5 ? 1 : 2);
                }
            }
            int handSel = button == 0 ? HudLayout.handleHandDoubleClick(nx, ny) : HudLayout.getActiveHandEdit();
            if (handSel != 0 || HudLayout.getActiveHandEdit() != 0) {
                draggingHand = true;
                draggingHandButton = button;
                prevHandDragX = nx;
                prevHandDragY = ny;
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        // Top Tabs (1:1 with rendered pill geometry)
        MetelFontRenderer font = MetelFontRenderer.get();
        float tabFont = winW < 540f ? 11.0f : 12.5f;
        float tabGap = winW < 540f ? 13f : 18f;
        float tabX = wx + 18f;
        float tabY = wy + 16f;
        for (Category cat : Category.values()) {
            String label = cat.getDisplayName();
            float tw = font.getWidth(label, tabFont);
            if (Render2D.isHovered(pmx, pmy, tabX - 7f, tabY - 4f, tw + 14f, 21f)) {
                activeCategory = cat;
                scrollOffset = 0f;
                profilesScroll = 0f;
                selectedModule = null;
                return true;
            }
            tabX += tw + tabGap;
        }

        // Theme gear
        float gearBtnX = wx + winW - 40f;
        float gearBtnY = wy + 11f;
        if (Render2D.isHovered(pmx, pmy, gearBtnX, gearBtnY, 24f, 24f)) {
            VisualModules.GuiThemeSettings themeMod = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
            if (themeMod != null) {
                selectedModule = (selectedModule == themeMod) ? null : themeMod;
                popoverAnchorX = gearBtnX - POPOVER_W + 24f;
                popoverAnchorY = gearBtnY + 30f;
                settingsScroll = 0f;
            }
            return true;
        }

        // Search
        float maxAvailSearch = Math.max(88f, gearBtnX - tabX - 16f);
        float searchW = Math.min(156f, Math.min(winW * 0.24f, maxAvailSearch));
        float searchX = gearBtnX - searchW - 7f;
        float searchY = wy + 11f;
        searchFocused = Render2D.isHovered(pmx, pmy, searchX, searchY, searchW, 24f);

        float contentX = wx + 16f;
        float contentW = winW - 32f;
        float bodyY = wy + 46f;
        float bodyH = winH - 58f;

        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(pmx, pmy, contentX + 10f, bodyY + 10f, contentW - 146f, 32f);
            float saveBtnX = contentX + contentW - 126f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, bodyY + 10f, 116f, 32f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }
            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 64f - profilesScroll;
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
        int cols = contentW > 760f ? 3 : (contentW > 420f ? 2 : 1);
        float gap = 9f;
        float cardW = (contentW - gap * (cols - 1)) / cols;
        float cardH = 46f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = contentX + col * (cardW + gap);
            float cy = bodyY + row * (cardH + gap) - scrollOffset;

            if (cy < bodyY - 4f || cy + cardH > bodyY + bodyH + 4f) continue;

            if (Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH)) {
                boolean clickedGear = !m.getSettings().isEmpty()
                        && Render2D.isHovered(pmx, pmy, cx + cardW - 65f, cy + 12f, 18f, 18f);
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
        float bodyTop = y + 38f;
        float bodyBot = y + h - 7f;
        float sy = bodyTop - settingsScroll;

        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 24f
                    : (s instanceof Setting.SliderSetting) ? 31f
                    : (s instanceof Setting.ColorSetting && Setting.ColorSetting.getPalette().length > 7) ? 56f : 38f;
            if (sy + itemH >= bodyTop - 2f && sy <= bodyBot + 2f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    if (Render2D.isHovered(pmx, pmy, x + 8f, sy, w - 16f, 22f)) {
                        bs.toggle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.SliderSetting ss) {
                    float trackX = x + 11f;
                    float trackW = w - 22f;
                    if (Render2D.isHovered(pmx, pmy, trackX - 8f, sy + 6f, trackW + 16f, 20f)) {
                        draggingSlider = ss;
                        sliderTrackX = trackX;
                        sliderTrackW = trackW;
                        updateSlider(pmx);
                        return;
                    }
                } else if (s instanceof Setting.ModeSetting ms) {
                    if (Render2D.isHovered(pmx, pmy, x + 11f, sy + 14f, w - 22f, 19f)) {
                        ms.cycle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.ColorSetting cs) {
                    int[] palette = Setting.ColorSetting.getPalette();
                    float dotR = 6.5f;
                    for (int ci = 0; ci < palette.length; ci++) {
                        int c = palette[ci];
                        int colIdx = ci % 7;
                        int rowIdx = ci / 7;
                        float cx = x + 12f + dotR + colIdx * 23f;
                        float cy = sy + 22f + rowIdx * 20f;
                        if (Render2D.isHovered(pmx, pmy, cx - 9f, cy - 9f, 18f, 18f)) {
                            cs.setValue(c);
                            ModuleConfig.saveDefault();
                            return;
                        }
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
            if (draggingHandButton == 1) {
                HudLayout.rotateActiveHand(nx - prevHandDragX, ny - prevHandDragY);
            } else {
                HudLayout.dragActiveHand(nx - prevHandDragX, ny - prevHandDragY);
            }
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

        if (popoverAnim > 0.7f && selectedModule != null && activeCategory != Category.PROFILES) {
            float popH = getPopoverH(selectedModule);
            float px = getPopoverX();
            float py = getPopoverY(popH);
            if (Render2D.isHovered(pmx, pmy, px, py, POPOVER_W, popH)) {
                settingsScroll = Math.max(0f, Math.min(maxSettingsScroll, settingsScroll - (float) verticalAmount * 24f));
                return true;
            }
        }

        boolean insideWin = Render2D.isHovered(pmx, pmy, getWinX(), getWinY(), getWinW(), getWinH());
        if (!insideWin) {
            if (HudLayout.getActiveHandEdit() == 0) {
                VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
                if (ch != null && ch.isEnabled()) {
                    double nx = pmx / Math.max(1f, getPhysW());
                    HudLayout.setActiveHandEdit(nx >= 0.5 ? 1 : 2);
                }
            }
            if (HudLayout.getActiveHandEdit() != 0) {
                HudLayout.scaleActiveHand(verticalAmount);
                ModuleConfig.saveDefault();
                return true;
            }
        }

        if (activeCategory == Category.PROFILES) {
            profilesScroll = Math.max(0f, Math.min(maxProfilesScroll, profilesScroll - (float) verticalAmount * 24f));
            return true;
        }

        scrollOffset = Math.max(0f, Math.min(maxScroll, scrollOffset - (float) verticalAmount * 26f));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_R && HudLayout.getActiveHandEdit() != 0) {
            HudLayout.resetActiveHand();
            ModuleConfig.saveDefault();
            return true;
        }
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
