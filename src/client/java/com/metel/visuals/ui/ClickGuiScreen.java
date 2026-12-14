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
 * Clean 3-pane studio ClickGUI (Sidebar + Module Grid + Built-in Inspector)
 * with 1:1 physical-pixel scissor clipping and live 3D hand / HUD editing.
 */
public class ClickGuiScreen extends Screen {
    private static final float MAX_WIN_W = 1020f;
    private static final float MAX_WIN_H = 620f;
    private static final float SIDEBAR_W = 172f;
    private static final float INSPECTOR_W = 252f;

    private Category activeCategory = Category.VISUALS;
    private Module selectedModule = null;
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
        openAnim = 0.15f;
        ensureSelectedModule();
    }

    @Override
    public void onClose() {
        HudLayout.setActiveHandEdit(0);
        ModuleConfig.saveDefault();
        super.onClose();
    }

    private void ensureSelectedModule() {
        if (activeCategory == Category.PROFILES) return;
        List<Module> list = getFilteredModules();
        if (selectedModule == null || (!list.contains(selectedModule)
                && !(selectedModule instanceof VisualModules.GuiThemeSettings))) {
            selectedModule = list.isEmpty() ? null : list.get(0);
            settingsScroll = 0f;
        }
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
        float avail = Math.max(540f, getPhysW() - 48f);
        return Math.min(avail, Math.min(MAX_WIN_W, Math.max(760f, getPhysW() * 0.66f)));
    }

    private float getWinH() {
        float avail = Math.max(360f, getPhysH() - 48f);
        return Math.min(avail, Math.min(MAX_WIN_H, Math.max(480f, getPhysH() * 0.68f)));
    }

    private float getWinX() {
        return (getPhysW() - getWinW()) * 0.5f;
    }

    private float getWinY() {
        return Math.max(20f, (getPhysH() - getWinH()) * 0.5f);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!MetelSecurity.isVerified()) {
            Minecraft.getInstance().setScreen(null);
            return;
        }

        ensureSelectedModule();

        float guiScale = getGuiScale();
        float physW = getPhysW();
        float physH = getPhysH();
        float pmx = mouseX * guiScale;
        float pmy = mouseY * guiScale;

        VisualModules.GuiThemeSettings theme = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
        boolean animEnabled = theme == null || theme.animations.getValue();
        int accent = theme != null ? theme.accentColor.getValue() : 0xFF38BDF8;
        int bgAlpha = theme != null ? Math.round(theme.bgOpacity.getValue().floatValue() * 2.52f) : 238;

        long nowNs = System.nanoTime();
        float dtSec = lastFrameNs == 0L ? 0.016f : Math.min(0.05f, (nowNs - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = nowNs;
        frameDeltaStep = Math.min(1f, 1f - (float) Math.exp(-dtSec * 18f));
        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, frameDeltaStep) : 1f;

        g.pose().pushMatrix();
        g.pose().scale(1f / guiScale, 1f / guiScale);

        // Subtle backdrop dim
        g.fill(0, 0, Math.round(physW), Math.round(physH), Render2D.withAlpha(0x040508, Math.round(95 * openAnim)));

        renderHudEditHints(g, guiScale, pmx, pmy, accent);

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 10f;

        // Outer shell: Midnight Graphite
        Render2D.fillRoundedRect(g, wx, wy, winW, winH, 10f, Render2D.withAlpha(0x0C0E14, bgAlpha));
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 10f, 1f, 0xFF1F2430);

        // Left Sidebar
        Render2D.fillRoundedRect(g, wx, wy, SIDEBAR_W, winH, 10f, Render2D.withAlpha(0x090B10, Math.min(255, bgAlpha + 8)));
        g.fill(Math.round(wx + SIDEBAR_W - 10f), Math.round(wy), Math.round(wx + SIDEBAR_W), Math.round(wy + winH),
                Render2D.withAlpha(0x090B10, Math.min(255, bgAlpha + 8)));
        g.fill(Math.round(wx + SIDEBAR_W - 1f), Math.round(wy + 1f), Math.round(wx + SIDEBAR_W), Math.round(wy + winH - 1f), 0xFF1A1E29);

        MetelFontRenderer font = MetelFontRenderer.get();
        renderSidebar(g, font, wx, wy, winH, pmx, pmy, accent);

        boolean showInspector = activeCategory != Category.PROFILES && winW >= 680f;
        float inspW = showInspector ? INSPECTOR_W : 0f;
        float mainX = wx + SIDEBAR_W;
        float mainW = winW - SIDEBAR_W - inspW;

        // Top Header inside Main Area
        float headerH = 48f;
        g.fill(Math.round(mainX), Math.round(wy + headerH), Math.round(mainX + mainW), Math.round(wy + headerH + 1f), 0xFF1A1E29);

        String catTitle = activeCategory.getDisplayName();
        font.drawString(g, catTitle, mainX + 18f, wy + 17f, 15f, 0xFFF1F5F9);

        // Search box
        float searchW = Math.min(200f, Math.max(115f, mainW * 0.38f));
        float searchX = mainX + mainW - searchW - 14f;
        float searchY = wy + 11f;
        Render2D.fillRoundedRect(g, searchX, searchY, searchW, 26f, 6f, 0xFF12151E);
        Render2D.drawRoundedOutline(g, searchX, searchY, searchW, 26f, 6f, 1f,
                searchFocused ? accent : 0xFF222836);
        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        font.drawRegular(g, font.trimRegularToWidth(searchLabel, searchW - 18f, 11.5f),
                searchX + 10f, searchY + 7f, 11.5f,
                searchQuery.isEmpty() && !searchFocused ? 0xFF525D73 : 0xFFE2E8F0);

        // Main Content Body
        float contentX = mainX + 14f;
        float contentW = mainW - 28f;
        float bodyY = wy + headerH + 12f;
        float bodyH = winH - headerH - 24f;

        if (activeCategory == Category.PROFILES) {
            renderProfilesView(g, font, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
        } else {
            int scX1 = Math.max(0, Math.round(contentX));
            int scY1 = Math.max(0, Math.round(bodyY));
            int scX2 = Math.max(scX1 + 1, Math.round(contentX + contentW + 10f));
            int scY2 = Math.max(scY1 + 1, Math.round(bodyY + bodyH));
            g.enableScissor(scX1, scY1, scX2, scY2);
            renderModulesGrid(g, font, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
            g.disableScissor();
        }

        // Right Inspector Pane
        if (showInspector) {
            float inspX = wx + winW - INSPECTOR_W;
            g.fill(Math.round(inspX), Math.round(wy + 1f), Math.round(inspX + 1f), Math.round(wy + winH - 1f), 0xFF1A1E29);
            renderInspector(g, font, inspX, wy, INSPECTOR_W, winH, pmx, pmy, accent);
        }

        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderSidebar(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winH,
                               float pmx, float pmy, int accent) {
        // Brand mark (clean geometric diamond) + METEL title
        float bx = wx + 18f;
        float by = wy + 16f;
        Render2D.fillRoundedRect(g, bx, by, 22f, 22f, 5f, accent);
        g.fill(Math.round(bx + 9f), Math.round(by + 5f), Math.round(bx + 13f), Math.round(by + 17f), 0xFF090B10);
        g.fill(Math.round(bx + 5f), Math.round(by + 9f), Math.round(bx + 17f), Math.round(by + 13f), 0xFF090B10);

        font.drawString(g, "METEL", bx + 30f, by + 2f, 14f, 0xFFF8FAFC);
        font.drawRegular(g, "1.21.11", bx + 30f, by + 16f, 9.5f, 0xFF64748B);

        g.fill(Math.round(wx + 14f), Math.round(wy + 52f), Math.round(wx + SIDEBAR_W - 14f), Math.round(wy + 53f), 0xFF1A1E29);

        float cy = wy + 64f;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category cat = cats[i];
            boolean active = cat == activeCategory && !(selectedModule instanceof VisualModules.GuiThemeSettings);
            boolean hov = Render2D.isHovered(pmx, pmy, wx + 10f, cy, SIDEBAR_W - 20f, 32f);

            if (active) {
                Render2D.fillRoundedRect(g, wx + 10f, cy, SIDEBAR_W - 20f, 32f, 6f, 0xFF151924);
                Render2D.fillRoundedRect(g, wx + 10f, cy + 7f, 3f, 18f, 1.5f, accent);
            } else if (hov) {
                Render2D.fillRoundedRect(g, wx + 10f, cy, SIDEBAR_W - 20f, 32f, 6f, 0xFF11141C);
            }

            int iconCol = active ? accent : (hov ? 0xFFCBD5E1 : 0xFF64748B);
            drawCategoryVectorIcon(g, i, wx + 22f, cy + 10f, iconCol);

            int textCol = active ? 0xFFF8FAFC : (hov ? 0xFFE2E8F0 : 0xFF8A95A8);
            font.drawString(g, cat.getDisplayName(), wx + 40f, cy + 9.5f, 12.5f, textCol);
            cy += 36f;
        }

        // Bottom Theme Button
        float ty = wy + winH - 46f;
        g.fill(Math.round(wx + 14f), Math.round(ty - 8f), Math.round(wx + SIDEBAR_W - 14f), Math.round(ty - 7f), 0xFF1A1E29);
        boolean themeActive = selectedModule instanceof VisualModules.GuiThemeSettings;
        boolean themeHov = Render2D.isHovered(pmx, pmy, wx + 10f, ty, SIDEBAR_W - 20f, 32f);
        if (themeActive) {
            Render2D.fillRoundedRect(g, wx + 10f, ty, SIDEBAR_W - 20f, 32f, 6f, 0xFF151924);
            Render2D.fillRoundedRect(g, wx + 10f, ty + 7f, 3f, 18f, 1.5f, accent);
        } else if (themeHov) {
            Render2D.fillRoundedRect(g, wx + 10f, ty, SIDEBAR_W - 20f, 32f, 6f, 0xFF11141C);
        }
        Render2D.drawCircle(g, wx + 27f, ty + 16f, 5f, themeActive ? accent : 0xFF64748B);
        Render2D.drawCircle(g, wx + 27f, ty + 16f, 2f, 0xFF090B10);
        font.drawString(g, "Тема GUI", wx + 40f, ty + 9.5f, 12.5f, themeActive ? 0xFFF8FAFC : 0xFF8A95A8);
    }

    private void drawCategoryVectorIcon(GuiGraphics g, int idx, float x, float y, int col) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        switch (idx) {
            case 0 -> { // Visuals: eye / diamond
                g.fill(ix + 2, iy + 5, ix + 10, iy + 7, col);
                g.fill(ix + 4, iy + 3, ix + 8, iy + 9, col);
            }
            case 1 -> { // Combat: crosshair
                g.fill(ix + 5, iy + 1, ix + 7, iy + 11, col);
                g.fill(ix + 1, iy + 5, ix + 11, iy + 7, col);
            }
            case 2 -> { // HUD: layout grid
                g.fill(ix + 1, iy + 1, ix + 5, iy + 5, col);
                g.fill(ix + 7, iy + 1, ix + 11, iy + 5, col);
                g.fill(ix + 1, iy + 7, ix + 11, iy + 11, col);
            }
            case 3 -> { // Utility: sliders
                g.fill(ix + 1, iy + 3, ix + 11, iy + 4, col);
                g.fill(ix + 7, iy + 2, ix + 9, iy + 5, col);
                g.fill(ix + 1, iy + 8, ix + 11, iy + 9, col);
                g.fill(ix + 3, iy + 7, ix + 5, iy + 10, col);
            }
            case 4 -> { // Cosmetics: crown / star
                g.fill(ix + 1, iy + 8, ix + 11, iy + 10, col);
                g.fill(ix + 2, iy + 4, ix + 4, iy + 8, col);
                g.fill(ix + 5, iy + 2, ix + 7, iy + 8, col);
                g.fill(ix + 8, iy + 4, ix + 10, iy + 8, col);
            }
            default -> { // Profiles: bookmark
                g.fill(ix + 2, iy + 1, ix + 10, iy + 10, col);
                g.fill(ix + 4, iy + 4, ix + 8, iy + 6, 0xFF090B10);
            }
        }
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                   float pmx, float pmy, int accent) {
        List<Module> list = getFilteredModules();
        int cols = w > 450f ? 2 : 1;
        float gap = 8f;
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

            if (cy + cardH < y - 4f || cy > y + h + 4f) continue;

            boolean hovered = Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH);
            boolean selected = selectedModule == m;
            m.stepAnimations(hovered, frameDeltaStep);

            int bg = selected ? 0xFF171B26 : (hovered ? 0xFF141822 : 0xFF11141C);
            int border = selected
                    ? Render2D.withAlpha(accent, 145)
                    : (m.isEnabled() ? Render2D.withAlpha(accent, 65) : 0xFF1E2330);

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 7f, bg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 7f, 1f, border);

            if (m.isEnabled()) {
                Render2D.fillRoundedRect(g, cx + 3f, cy + 10f, 2.5f, cardH - 20f, 1.25f, accent);
            }

            int titleCol = m.isEnabled() ? 0xFFF8FAFC : (hovered ? 0xFFE2E8F0 : 0xFF94A3B8);
            font.drawString(g, font.trimToWidth(m.getName(), cardW - 64f, 13f), cx + 12f, cy + 9f, 13f, titleCol);
            font.drawRegular(g, font.trimRegularToWidth(m.getDescription(), cardW - 64f, 10f), cx + 12f, cy + 27f, 10f, 0xFF5D6980);

            // Switch
            float swW = 30f, swH = 15f;
            float swX = cx + cardW - swW - 11f;
            float swY = cy + 17.5f;
            int trackCol = Render2D.lerpColor(0xFF232938, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 7.5f, trackCol);
            float knobR = 5.2f;
            float knobCX = swX + 2.3f + knobR + m.getToggleAnim() * (swW - swH);
            int knobCol = Render2D.lerpColor(0xFF8A95A8, 0xFFFFFFFF, m.getToggleAnim());
            Render2D.drawCircle(g, knobCX, swY + swH * 0.5f, knobR, knobCol);
        }

        if (maxScroll > 2f) {
            float barX = x + w + 5f;
            float barH = Math.max(32f, h * (h / totalH));
            float barY = y + (scrollOffset / maxScroll) * (h - barH);
            Render2D.fillRoundedRect(g, barX, y, 3f, h, 1.5f, 0xFF1A1E29);
            Render2D.fillRoundedRect(g, barX, barY, 3f, barH, 1.5f, Render2D.withAlpha(accent, 185));
        }
    }

    private void renderInspector(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                 float pmx, float pmy, int accent) {
        if (selectedModule == null) {
            font.drawRegular(g, "Выберите модуль", x + 18f, y + 24f, 12f, 0xFF64748B);
            return;
        }
        Module mod = selectedModule;

        // Inspector Header
        font.drawString(g, font.trimToWidth(mod.getName(), w - 84f, 14f), x + 16f, y + 16f, 14f, 0xFFF8FAFC);

        // Status Toggle Pill in Inspector
        if (!(mod instanceof VisualModules.GuiThemeSettings)) {
            float pillW = 54f, pillH = 20f;
            float pillX = x + w - pillW - 14f;
            float pillY = y + 13f;
            boolean on = mod.isEnabled();
            Render2D.fillRoundedRect(g, pillX, pillY, pillW, pillH, 10f, on ? accent : 0xFF1C212D);
            font.drawCenteredString(g, on ? "ВКЛ" : "ВЫКЛ", pillX + pillW * 0.5f, pillY + 5.5f, 9.5f,
                    on ? 0xFF090B10 : 0xFF94A3B8);
        }

        font.drawRegular(g, font.trimRegularToWidth(mod.getDescription(), w - 30f, 10f), x + 16f, y + 34f, 10f, 0xFF64748B);
        g.fill(Math.round(x + 14f), Math.round(y + 48f), Math.round(x + w - 14f), Math.round(y + 49f), 0xFF1A1E29);

        float bodyTop = y + 58f;
        float bodyBot = y + h - 14f;
        float sy = bodyTop - settingsScroll;

        if (mod.getSettings().isEmpty()) {
            font.drawRegular(g, "Нет параметров", x + 16f, bodyTop + 6f, 11.5f, 0xFF5D6980);
            return;
        }

        int scX1 = Math.max(0, Math.round(x + 2f));
        int scY1 = Math.max(0, Math.round(bodyTop));
        int scX2 = Math.max(scX1 + 1, Math.round(x + w - 2f));
        int scY2 = Math.max(scY1 + 1, Math.round(bodyBot));
        g.enableScissor(scX1, scY1, scX2, scY2);

        float totalH = 0f;
        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 28f
                    : (s instanceof Setting.SliderSetting) ? 35f
                    : (s instanceof Setting.ColorSetting && Setting.ColorSetting.getPalette().length > 7) ? 62f : 42f;
            totalH += itemH;

            if (sy + itemH >= bodyTop - 4f && sy <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    font.drawRegular(g, s.getName(), x + 16f, sy + 4f, 11.5f, 0xFFE2E8F0);
                    float swW = 28f, swH = 14f;
                    float swX = x + w - swW - 14f;
                    Render2D.fillRoundedRect(g, swX, sy + 3f, swW, swH, 7f, bs.getValue() ? accent : 0xFF232938);
                    float knobR = 4.8f;
                    float knobCX = bs.getValue() ? swX + swW - 2.2f - knobR : swX + 2.2f + knobR;
                    Render2D.drawCircle(g, knobCX, sy + 3f + swH * 0.5f, knobR, 0xFFFFFFFF);
                } else if (s instanceof Setting.SliderSetting ss) {
                    String valStr = ss.getStep() >= 1.0
                            ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                            : String.format(Locale.ROOT, "%.2f", ss.getValue());
                    font.drawRegular(g, s.getName(), x + 16f, sy, 11.5f, 0xFFE2E8F0);
                    float valW = font.getWidth(valStr, 11.5f);
                    font.drawString(g, valStr, x + w - 14f - valW, sy, 11.5f, accent);

                    float trackX = x + 16f;
                    float trackY = sy + 17f;
                    float trackW = w - 30f;
                    float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));

                    Render2D.fillRoundedRect(g, trackX, trackY, trackW, 4f, 2f, 0xFF232938);
                    Render2D.fillRoundedRect(g, trackX, trackY, Math.max(4f, trackW * norm), 4f, 2f, accent);
                    Render2D.drawCircle(g, trackX + trackW * norm, trackY + 2f, 4.8f, 0xFFFFFFFF);
                } else if (s instanceof Setting.ModeSetting ms) {
                    font.drawRegular(g, s.getName(), x + 16f, sy, 11f, 0xFF94A3B8);
                    Render2D.fillRoundedRect(g, x + 16f, sy + 15f, w - 30f, 22f, 6f, 0xFF141822);
                    Render2D.drawRoundedOutline(g, x + 16f, sy + 15f, w - 30f, 22f, 6f, 1f, 0xFF242A3A);
                    font.drawCenteredString(g, "‹  " + ms.getValue() + "  ›", x + w * 0.5f + 1f, sy + 20f, 11f, 0xFFF1F5F9);
                } else if (s instanceof Setting.ColorSetting cs) {
                    font.drawRegular(g, s.getName(), x + 16f, sy, 11f, 0xFF94A3B8);
                    int[] palette = Setting.ColorSetting.getPalette();
                    float dotR = 7f;
                    for (int ci = 0; ci < palette.length; ci++) {
                        int c = palette[ci];
                        int colIdx = ci % 7;
                        int rowIdx = ci / 7;
                        float cx = x + 16f + dotR + colIdx * 31f;
                        float cy = sy + 24f + rowIdx * 22f;
                        if (cs.getValue() == c) {
                            Render2D.drawCircle(g, cx, cy, dotR + 2.5f, 0xFFFFFFFF);
                            Render2D.drawCircle(g, cx, cy, dotR + 1.2f, 0xFF0E1118);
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

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                    float pmx, float pmy, int accent) {
        Render2D.fillRoundedRect(g, x, y, w, 50f, 7f, 0xFF11141C);
        Render2D.drawRoundedOutline(g, x, y, w, 50f, 7f, 1f, 0xFF1E2330);

        String inputDisplay = newProfileName + (profileInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        Render2D.fillRoundedRect(g, x + 10f, y + 9f, w - 144f, 32f, 6f, 0xFF0B0D12);
        Render2D.drawRoundedOutline(g, x + 10f, y + 9f, w - 144f, 32f, 6f, 1f, profileInputFocused ? accent : 0xFF222836);
        font.drawString(g, inputDisplay, x + 18f, y + 19f, 13f, 0xFFE2E8F0);

        float saveBtnX = x + w - 124f;
        boolean saveHov = Render2D.isHovered(pmx, pmy, saveBtnX, y + 9f, 114f, 32f);
        Render2D.fillRoundedRect(g, saveBtnX, y + 9f, 114f, 32f, 6f, saveHov ? accent : Render2D.withAlpha(accent, 215));
        font.drawCenteredString(g, "Сохранить", saveBtnX + 57f, y + 19f, 13f, 0xFF090B10);

        List<String> profiles = ModuleConfig.listProfiles();
        float listTop = y + 58f;
        float listH = Math.max(40f, h - 58f);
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
            Render2D.fillRoundedRect(g, x, py, w, 42f, 7f, 0xFF11141C);
            Render2D.drawRoundedOutline(g, x, py, w, 42f, 7f, 1f, 0xFF1E2330);
            font.drawString(g, name, x + 14f, py + 14f, 13.5f, 0xFFF8FAFC);

            float loadX = x + w - 164f;
            Render2D.fillRoundedRect(g, loadX, py + 7f, 102f, 28f, 6f, Render2D.withAlpha(accent, 195));
            font.drawCenteredString(g, "Загрузить", loadX + 51f, py + 15f, 12.5f, 0xFF090B10);

            float delX = x + w - 54f;
            Render2D.fillRoundedRect(g, delX, py + 7f, 44f, 28f, 6f, 0xB8EF4444);
            font.drawCenteredString(g, "✕", delX + 22f, py + 15f, 12.5f, 0xFFFFFFFF);
            py += 48f;
        }
        g.disableScissor();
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
                Render2D.drawRoundedOutline(g, px - 4f, py - 4f, pw + 8f, ph + 8f, 6f, 1.5f, accent);
            }
        }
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

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY();

        // Outside ClickGUI: HUD drag & 3D Hand editing
        if (!Render2D.isHovered(pmx, pmy, wx, wy, winW, winH)) {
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

        // Sidebar clicks
        if (pmx <= wx + SIDEBAR_W) {
            float cy = wy + 64f;
            for (Category cat : Category.values()) {
                if (Render2D.isHovered(pmx, pmy, wx + 10f, cy, SIDEBAR_W - 20f, 32f)) {
                    activeCategory = cat;
                    scrollOffset = 0f;
                    profilesScroll = 0f;
                    selectedModule = null;
                    ensureSelectedModule();
                    return true;
                }
                cy += 36f;
            }
            float ty = wy + winH - 46f;
            if (Render2D.isHovered(pmx, pmy, wx + 10f, ty, SIDEBAR_W - 20f, 32f)) {
                VisualModules.GuiThemeSettings themeMod = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
                if (themeMod != null) {
                    if (activeCategory == Category.PROFILES) {
                        activeCategory = Category.VISUALS;
                    }
                    selectedModule = themeMod;
                    settingsScroll = 0f;
                }
                return true;
            }
            return true;
        }

        boolean showInspector = activeCategory != Category.PROFILES && winW >= 680f;
        float inspW = showInspector ? INSPECTOR_W : 0f;
        float mainX = wx + SIDEBAR_W;
        float mainW = winW - SIDEBAR_W - inspW;

        // Inspector clicks
        if (showInspector && pmx >= wx + winW - INSPECTOR_W) {
            float inspX = wx + winW - INSPECTOR_W;
            handleInspectorClick(inspX, wy, INSPECTOR_W, winH, pmx, pmy);
            return true;
        }

        // Search box
        float searchW = Math.min(200f, Math.max(115f, mainW * 0.38f));
        float searchX = mainX + mainW - searchW - 14f;
        float searchY = wy + 11f;
        searchFocused = Render2D.isHovered(pmx, pmy, searchX, searchY, searchW, 26f);

        float contentX = mainX + 14f;
        float contentW = mainW - 28f;
        float bodyY = wy + 48f + 12f;
        float bodyH = winH - 48f - 24f;

        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(pmx, pmy, contentX + 10f, bodyY + 9f, contentW - 144f, 32f);
            float saveBtnX = contentX + contentW - 124f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, bodyY + 9f, 114f, 32f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }
            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 62f - profilesScroll;
            for (String name : profiles) {
                float loadX = contentX + contentW - 164f;
                if (Render2D.isHovered(pmx, pmy, loadX, py + 7f, 102f, 28f)) {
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
        float gap = 8f;
        float cardW = (contentW - gap * (cols - 1)) / cols;
        float cardH = 50f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = contentX + col * (cardW + gap);
            float cy = bodyY + row * (cardH + gap) - scrollOffset;
            if (cy + cardH < bodyY - 4f || cy > bodyY + bodyH + 4f) continue;

            if (Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH)) {
                float swW = 30f;
                float swX = cx + cardW - swW - 11f;
                boolean clickedSwitch = Render2D.isHovered(pmx, pmy, swX - 4f, cy + 8f, swW + 8f, 34f);
                if (button == 1 || clickedSwitch || m.getSettings().isEmpty()) {
                    m.toggle();
                    ModuleConfig.saveDefault();
                }
                selectedModule = m;
                settingsScroll = 0f;
                return true;
            }
        }
        return true;
    }

    private void handleInspectorClick(float x, float y, float w, float h, double pmx, double pmy) {
        if (selectedModule == null) return;
        Module mod = selectedModule;

        if (!(mod instanceof VisualModules.GuiThemeSettings)) {
            float pillW = 54f, pillH = 20f;
            float pillX = x + w - pillW - 14f;
            float pillY = y + 13f;
            if (Render2D.isHovered(pmx, pmy, pillX, pillY, pillW, pillH)) {
                mod.toggle();
                ModuleConfig.saveDefault();
                return;
            }
        }

        float bodyTop = y + 58f;
        float bodyBot = y + h - 14f;
        float sy = bodyTop - settingsScroll;

        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 28f
                    : (s instanceof Setting.SliderSetting) ? 35f
                    : (s instanceof Setting.ColorSetting && Setting.ColorSetting.getPalette().length > 7) ? 62f : 42f;
            if (sy + itemH >= bodyTop - 4f && sy <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    if (Render2D.isHovered(pmx, pmy, x + 12f, sy, w - 24f, 24f)) {
                        bs.toggle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.SliderSetting ss) {
                    float trackX = x + 16f;
                    float trackW = w - 30f;
                    if (Render2D.isHovered(pmx, pmy, trackX - 8f, sy + 8f, trackW + 16f, 22f)) {
                        draggingSlider = ss;
                        sliderTrackX = trackX;
                        sliderTrackW = trackW;
                        updateSlider(pmx);
                        return;
                    }
                } else if (s instanceof Setting.ModeSetting ms) {
                    if (Render2D.isHovered(pmx, pmy, x + 16f, sy + 15f, w - 30f, 22f)) {
                        ms.cycle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.ColorSetting cs) {
                    int[] palette = Setting.ColorSetting.getPalette();
                    float dotR = 7f;
                    for (int ci = 0; ci < palette.length; ci++) {
                        int c = palette[ci];
                        int colIdx = ci % 7;
                        int rowIdx = ci / 7;
                        float cx = x + 16f + dotR + colIdx * 31f;
                        float cy = sy + 24f + rowIdx * 22f;
                        if (Render2D.isHovered(pmx, pmy, cx - 10f, cy - 10f, 20f, 20f)) {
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

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY();

        boolean insideWin = Render2D.isHovered(pmx, pmy, wx, wy, winW, winH);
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
            return true;
        }

        boolean showInspector = activeCategory != Category.PROFILES && winW >= 680f;
        if (showInspector && pmx >= wx + winW - INSPECTOR_W) {
            settingsScroll = Math.max(0f, Math.min(maxSettingsScroll, settingsScroll - (float) verticalAmount * 24f));
            return true;
        }

        if (activeCategory == Category.PROFILES) {
            profilesScroll = Math.max(0f, Math.min(maxProfilesScroll, profilesScroll - (float) verticalAmount * 24f));
            return true;
        }

        scrollOffset = Math.max(0f, Math.min(maxScroll, scrollOffset - (float) verticalAmount * 28f));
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
