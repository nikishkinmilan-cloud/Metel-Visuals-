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

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Smooth, layered 3-pane ClickGUI with interpolated scrolling, gliding sidebar indicator,
 * soft elevation shadow, and built-in settings inspector.
 */
public class ClickGuiScreen extends Screen {
    private static final float MAX_WIN_W = 1020f;
    private static final float MAX_WIN_H = 620f;
    private static final float SIDEBAR_W = 180f;
    private static final float INSPECTOR_W = 260f;

    private Category activeCategory = Category.VISUALS;
    private Module selectedModule = null;
    private float openAnim = 0f;
    private float catTransition = 1f;
    private float sidebarPillY = -1f;

    private float scrollOffset = 0f;
    private float targetScrollOffset = 0f;
    private float maxScroll = 0f;

    private float settingsScroll = 0f;
    private float targetSettingsScroll = 0f;
    private float maxSettingsScroll = 0f;

    private float profilesScroll = 0f;
    private float targetProfilesScroll = 0f;
    private float maxProfilesScroll = 0f;

    private String searchQuery = "";
    private boolean searchFocused = false;
    private long lastFrameNs = 0L;
    private float frameDeltaStep = 0.25f;
    private float scrollDeltaStep = 0.35f;

    private Category cachedCat = null;
    private String cachedQuery = null;
    private List<Module> cachedModules = null;
    private String newProfileName = "WinterPvP";
    private boolean profileInputFocused = false;

    private final Map<Setting.BooleanSetting, Float> boolAnims = new IdentityHashMap<>();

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
        openAnim = 0.05f;
        catTransition = 0.2f;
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
            targetSettingsScroll = 0f;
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
        float avail = Math.max(560f, getPhysW() - 48f);
        return Math.min(avail, Math.min(MAX_WIN_W, Math.max(780f, getPhysW() * 0.66f)));
    }

    private float getWinH() {
        float avail = Math.max(380f, getPhysH() - 48f);
        return Math.min(avail, Math.min(MAX_WIN_H, Math.max(490f, getPhysH() * 0.68f)));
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
        frameDeltaStep = animEnabled ? Math.min(1f, 1f - (float) Math.exp(-dtSec * 16f)) : 1f;
        scrollDeltaStep = animEnabled ? Math.min(1f, 1f - (float) Math.exp(-dtSec * 22f)) : 1f;

        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, frameDeltaStep) : 1f;
        catTransition = animEnabled ? Render2D.lerp(catTransition, 1f, frameDeltaStep) : 1f;

        scrollOffset = Render2D.lerp(scrollOffset, targetScrollOffset, scrollDeltaStep);
        settingsScroll = Render2D.lerp(settingsScroll, targetSettingsScroll, scrollDeltaStep);
        profilesScroll = Render2D.lerp(profilesScroll, targetProfilesScroll, scrollDeltaStep);

        g.pose().pushMatrix();
        g.pose().scale(1f / guiScale, 1f / guiScale);

        // Soft background dim
        g.fill(0, 0, Math.round(physW), Math.round(physH), Render2D.withAlpha(0x030407, Math.round(105 * openAnim)));

        renderHudEditHints(g, guiScale, pmx, pmy, accent);

        float winW = getWinW();
        float winH = getWinH();
        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 14f;

        // Soft layered elevation shadow
        Render2D.drawSoftShadow(g, wx, wy, winW, winH, 12f, 5, Math.round(68 * openAnim));

        // Main window shell
        Render2D.fillRoundedRect(g, wx, wy, winW, winH, 12f, Render2D.withAlpha(0x0C0E14, bgAlpha));
        // Subtle top specular highlight
        Render2D.fillRoundedRect(g, wx + 24f, wy + 1f, winW - 48f, 1f, 0.5f, 0x1AFFFFFF);
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 12f, 1f, 0xFF1E2432);

        // Left Sidebar surface
        Render2D.fillRoundedRect(g, wx, wy, SIDEBAR_W, winH, 12f, Render2D.withAlpha(0x090B10, Math.min(255, bgAlpha + 10)));
        g.fill(Math.round(wx + SIDEBAR_W - 12f), Math.round(wy), Math.round(wx + SIDEBAR_W), Math.round(wy + winH),
                Render2D.withAlpha(0x090B10, Math.min(255, bgAlpha + 10)));
        g.fill(Math.round(wx + SIDEBAR_W - 1f), Math.round(wy + 1f), Math.round(wx + SIDEBAR_W), Math.round(wy + winH - 1f), 0xFF1A1F2C);

        MetelFontRenderer font = MetelFontRenderer.get();
        renderSidebar(g, font, wx, wy, winH, pmx, pmy, accent);

        boolean showInspector = activeCategory != Category.PROFILES && winW >= 700f;
        float inspW = showInspector ? INSPECTOR_W : 0f;
        float mainX = wx + SIDEBAR_W;
        float mainW = winW - SIDEBAR_W - inspW;

        // Top Header inside Main Area
        float headerH = 52f;
        g.fill(Math.round(mainX), Math.round(wy + headerH), Math.round(mainX + mainW), Math.round(wy + headerH + 1f), 0xFF1A1F2C);

        float slideY = (1f - catTransition) * 6f;
        String catTitle = (selectedModule instanceof VisualModules.GuiThemeSettings)
                ? activeCategory.getDisplayName()
                : activeCategory.getDisplayName();
        font.drawString(g, catTitle, mainX + 20f, wy + 18f, 15.5f, 0xFFF8FAFC);

        int enabledCount = (int) getFilteredModules().stream().filter(Module::isEnabled).count();
        String countText = activeCategory == Category.PROFILES
                ? ModuleConfig.listProfiles().size() + " проф."
                : enabledCount + " / " + getFilteredModules().size();
        float titleW = font.getWidth(catTitle, 15.5f);
        float badgeX = mainX + 28f + titleW;
        float badgeW = font.getWidth(countText, 10f) + 14f;
        Render2D.fillRoundedRect(g, badgeX, wy + 16.5f, badgeW, 19f, 9.5f, 0xFF141822);
        Render2D.drawRoundedOutline(g, badgeX, wy + 16.5f, badgeW, 19f, 9.5f, 1f, 0xFF222938);
        font.drawCenteredString(g, countText, badgeX + badgeW * 0.5f, wy + 21f, 10f, 0xFF7D899E);

        // Search box
        float searchW = Math.min(210f, Math.max(120f, mainW * 0.38f));
        float searchX = mainX + mainW - searchW - 16f;
        float searchY = wy + 12f;
        boolean searchHov = Render2D.isHovered(pmx, pmy, searchX, searchY, searchW, 28f);
        Render2D.fillRoundedRect(g, searchX, searchY, searchW, 28f, 8f, 0xFF121620);
        Render2D.drawRoundedOutline(g, searchX, searchY, searchW, 28f, 8f, 1f,
                searchFocused ? accent : (searchHov ? 0xFF2B3345 : 0xFF1E2432));
        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск модулей..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        float maxTextW = searchQuery.isEmpty() ? (searchW - 20f) : (searchW - 36f);
        font.drawRegular(g, font.trimRegularToWidth(searchLabel, maxTextW, 11.5f),
                searchX + 11f, searchY + 8f, 11.5f,
                searchQuery.isEmpty() && !searchFocused ? 0xFF566278 : 0xFFE2E8F0);
        if (!searchQuery.isEmpty()) {
            boolean clearHov = Render2D.isHovered(pmx, pmy, searchX + searchW - 24f, searchY + 4f, 20f, 20f);
            font.drawCenteredString(g, "✕", searchX + searchW - 14f, searchY + 8.5f, 10f, clearHov ? 0xFFF8FAFC : 0xFF64748B);
        }

        // Main Content Body
        float contentX = mainX + 16f;
        float contentW = mainW - 32f;
        float bodyY = wy + headerH + 14f + slideY;
        float bodyH = winH - headerH - 28f;

        if (activeCategory == Category.PROFILES) {
            renderProfilesView(g, font, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
        } else {
            int scX1 = Math.max(0, Math.round(contentX));
            int scY1 = Math.max(0, Math.round(wy + headerH + 10f));
            int scX2 = Math.max(scX1 + 1, Math.round(contentX + contentW + 12f));
            int scY2 = Math.max(scY1 + 1, Math.round(wy + winH - 12f));
            g.enableScissor(scX1, scY1, scX2, scY2);
            renderModulesGrid(g, font, contentX, bodyY, contentW, bodyH, pmx, pmy, accent);
            g.disableScissor();
        }

        // Right Inspector Pane
        if (showInspector) {
            float inspX = wx + winW - INSPECTOR_W;
            Render2D.fillRoundedRect(g, inspX, wy, INSPECTOR_W, winH, 12f, Render2D.withAlpha(0x0E1119, Math.min(255, bgAlpha + 4)));
            g.fill(Math.round(inspX), Math.round(wy), Math.round(inspX + 12f), Math.round(wy + winH),
                    Render2D.withAlpha(0x0E1119, Math.min(255, bgAlpha + 4)));
            g.fill(Math.round(inspX), Math.round(wy + 1f), Math.round(inspX + 1f), Math.round(wy + winH - 1f), 0xFF1A1F2C);
            renderInspector(g, font, inspX, wy, INSPECTOR_W, winH, pmx, pmy, accent);
        }

        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderSidebar(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winH,
                               float pmx, float pmy, int accent) {
        // Clean brand header
        float bx = wx + 18f;
        float by = wy + 16f;
        Render2D.fillRoundedRect(g, bx, by, 24f, 24f, 6f, Render2D.withAlpha(accent, 32));
        Render2D.drawRoundedOutline(g, bx, by, 24f, 24f, 6f, 1f, Render2D.withAlpha(accent, 140));
        Render2D.drawCircle(g, bx + 12f, by + 12f, 4.2f, accent);

        font.drawString(g, "METEL", bx + 32f, by + 2f, 14.5f, 0xFFF8FAFC);
        font.drawRegular(g, "Visuals 1.21.11", bx + 32f, by + 17f, 9.5f, 0xFF64748B);

        g.fill(Math.round(wx + 16f), Math.round(wy + 52f), Math.round(wx + SIDEBAR_W - 16f), Math.round(wy + 53f), 0xFF1A1F2C);

        Category[] cats = Category.values();
        float startY = wy + 66f;
        float stepY = 38f;
        float themeY = wy + winH - 48f;

        boolean themeSelected = selectedModule instanceof VisualModules.GuiThemeSettings;
        float targetPillY = themeSelected ? themeY : (startY + activeCategory.ordinal() * stepY);
        if (sidebarPillY < 0f) {
            sidebarPillY = targetPillY;
        } else {
            sidebarPillY = Render2D.lerp(sidebarPillY, targetPillY, scrollDeltaStep);
        }

        // Gliding active pill behind sidebar items
        Render2D.fillRoundedRect(g, wx + 12f, sidebarPillY, SIDEBAR_W - 24f, 32f, 7f, 0xFF151A26);
        Render2D.drawRoundedOutline(g, wx + 12f, sidebarPillY, SIDEBAR_W - 24f, 32f, 7f, 1f, 0xFF222A3B);
        Render2D.fillRoundedRect(g, wx + 12f, sidebarPillY + 7f, 3f, 18f, 1.5f, accent);

        for (int i = 0; i < cats.length; i++) {
            Category cat = cats[i];
            float cy = startY + i * stepY;
            boolean active = !themeSelected && cat == activeCategory;
            boolean hov = Render2D.isHovered(pmx, pmy, wx + 12f, cy, SIDEBAR_W - 24f, 32f);

            if (!active && hov) {
                Render2D.fillRoundedRect(g, wx + 12f, cy, SIDEBAR_W - 24f, 32f, 7f, 0x0CFFFFFF);
            }

            int iconCol = active ? accent : (hov ? 0xFFCBD5E1 : 0xFF64748B);
            drawCategoryVectorIcon(g, i, wx + 25f, cy + 10f, iconCol);

            int textCol = active ? 0xFFF8FAFC : (hov ? 0xFFE2E8F0 : 0xFF8894A8);
            font.drawString(g, cat.getDisplayName(), wx + 45f, cy + 9.5f, 12.5f, textCol);
        }

        // Bottom Theme Button
        g.fill(Math.round(wx + 16f), Math.round(themeY - 10f), Math.round(wx + SIDEBAR_W - 16f), Math.round(themeY - 9f), 0xFF1A1F2C);
        boolean themeHov = Render2D.isHovered(pmx, pmy, wx + 12f, themeY, SIDEBAR_W - 24f, 32f);
        if (!themeSelected && themeHov) {
            Render2D.fillRoundedRect(g, wx + 12f, themeY, SIDEBAR_W - 24f, 32f, 7f, 0x0CFFFFFF);
        }
        Render2D.drawCircle(g, wx + 31f, themeY + 16f, 5f, themeSelected ? accent : (themeHov ? 0xFFCBD5E1 : 0xFF64748B));
        Render2D.drawCircle(g, wx + 31f, themeY + 16f, 2f, 0xFF090B10);
        font.drawString(g, "Тема GUI", wx + 45f, themeY + 9.5f, 12.5f, themeSelected ? 0xFFF8FAFC : (themeHov ? 0xFFE2E8F0 : 0xFF8894A8));
    }

    private void drawCategoryVectorIcon(GuiGraphics g, int idx, float x, float y, int col) {
        switch (idx) {
            case 0 -> { // Visuals: eye ring
                Render2D.drawRoundedOutline(g, x, y + 2f, 12f, 8f, 4f, 1.3f, col);
                Render2D.drawCircle(g, x + 6f, y + 6f, 2f, col);
            }
            case 1 -> { // Combat: crosshair ring
                Render2D.drawRoundedOutline(g, x + 1f, y + 1f, 10f, 10f, 5f, 1.2f, col);
                Render2D.drawCircle(g, x + 6f, y + 6f, 1.8f, col);
            }
            case 2 -> { // HUD: clean 2-tile grid
                Render2D.fillRoundedRect(g, x + 1f, y + 1f, 4.5f, 4.5f, 1.2f, col);
                Render2D.fillRoundedRect(g, x + 6.5f, y + 1f, 4.5f, 4.5f, 1.2f, col);
                Render2D.fillRoundedRect(g, x + 1f, y + 6.5f, 10f, 4.5f, 1.2f, col);
            }
            case 3 -> { // Utility: two sleek slider bars
                Render2D.fillRoundedRect(g, x + 1f, y + 3f, 10f, 1.6f, 0.8f, col);
                Render2D.drawCircle(g, x + 8.5f, y + 3.8f, 2.1f, col);
                Render2D.fillRoundedRect(g, x + 1f, y + 8f, 10f, 1.6f, 0.8f, col);
                Render2D.drawCircle(g, x + 3.5f, y + 8.8f, 2.1f, col);
            }
            case 4 -> { // Cosmetics: sleek halo/ring
                Render2D.drawRoundedOutline(g, x + 0.5f, y + 3.5f, 11f, 5f, 2.5f, 1.4f, col);
                Render2D.drawCircle(g, x + 6f, y + 2f, 1.4f, col);
            }
            default -> { // Profiles: bookmark card
                Render2D.drawRoundedOutline(g, x + 2f, y + 1f, 8f, 10f, 2f, 1.3f, col);
                Render2D.fillRoundedRect(g, x + 4f, y + 4f, 4f, 1.5f, 0.7f, col);
            }
        }
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                   float pmx, float pmy, int accent) {
        List<Module> list = getFilteredModules();
        if (list.isEmpty()) {
            font.drawCenteredString(g, "Ничего не найдено", x + w * 0.5f, y + h * 0.42f, 13f, 0xFF64748B);
            maxScroll = 0f;
            targetScrollOffset = 0f;
            return;
        }

        int cols = w > 450f ? 2 : 1;
        float gap = 10f;
        float cardW = (w - gap * (cols - 1)) / cols;
        float cardH = 54f;

        int totalRows = (int) Math.ceil(list.size() / (double) cols);
        float totalH = totalRows * cardH + Math.max(0, totalRows - 1) * gap;
        maxScroll = Math.max(0f, totalH - h);
        if (targetScrollOffset > maxScroll) targetScrollOffset = maxScroll;
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = x + col * (cardW + gap);
            float cy = y + row * (cardH + gap) - scrollOffset;

            if (cy + cardH < y - 6f || cy > y + h + 6f) continue;

            boolean hovered = Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH);
            boolean selected = selectedModule == m;
            m.stepAnimations(hovered, frameDeltaStep);

            int baseBg = Render2D.lerpColor(0xFF10131C, 0xFF151926, m.getToggleAnim() * 0.7f);
            int cardBg = Render2D.lerpColor(baseBg, 0xFF191E2D, m.getHoverAnim() * 0.55f);
            if (selected) {
                cardBg = Render2D.lerpColor(cardBg, 0xFF1B2131, 0.6f);
            }

            int border = selected
                    ? Render2D.withAlpha(accent, 155)
                    : Render2D.lerpColor(0xFF1C2130, Render2D.withAlpha(accent, 75), m.getToggleAnim());

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 8f, cardBg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 8f, 1f, border);

            if (m.getToggleAnim() > 0.05f) {
                Render2D.fillRoundedRect(g, cx + 3.5f, cy + 12f, 2.5f, cardH - 24f, 1.25f,
                        Render2D.withAlpha(accent, Math.round(255 * m.getToggleAnim())));
            }

            int titleCol = Render2D.lerpColor(0xFF94A3B8, 0xFFF8FAFC, Math.max(m.getToggleAnim(), m.getHoverAnim() * 0.65f));
            font.drawString(g, font.trimToWidth(m.getName(), cardW - 68f, 13f), cx + 13f, cy + 10.5f, 13f, titleCol);
            font.drawRegular(g, font.trimRegularToWidth(m.getDescription(), cardW - 68f, 10f), cx + 13f, cy + 29.5f, 10f, 0xFF5D6A82);

            // Smooth Switch with subtle halo when active
            float swW = 32f, swH = 16f;
            float swX = cx + cardW - swW - 12f;
            float swY = cy + 19f;
            if (m.getToggleAnim() > 0.1f) {
                Render2D.fillRoundedRect(g, swX - 2f, swY - 2f, swW + 4f, swH + 4f, 10f,
                        Render2D.withAlpha(accent, Math.round(32 * m.getToggleAnim())));
            }
            int trackCol = Render2D.lerpColor(0xFF212736, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 8f, trackCol);
            float knobR = 5.5f;
            float knobCX = swX + 2.5f + knobR + m.getToggleAnim() * (swW - swH);
            int knobCol = Render2D.lerpColor(0xFF8A96AB, 0xFFFFFFFF, m.getToggleAnim());
            Render2D.drawCircle(g, knobCX, swY + swH * 0.5f, knobR, knobCol);
        }

        if (maxScroll > 2f) {
            float barX = x + w + 6f;
            float barH = Math.max(36f, h * (h / totalH));
            float barY = y + (scrollOffset / maxScroll) * (h - barH);
            Render2D.fillRoundedRect(g, barX, y, 3f, h, 1.5f, 0xFF171B26);
            Render2D.fillRoundedRect(g, barX, barY, 3f, barH, 1.5f, Render2D.withAlpha(accent, 195));
        }
    }

    private void renderInspector(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                 float pmx, float pmy, int accent) {
        if (selectedModule == null) {
            font.drawCenteredString(g, "Выберите модуль", x + w * 0.5f, y + h * 0.45f, 12f, 0xFF64748B);
            return;
        }
        Module mod = selectedModule;

        // Header
        font.drawString(g, font.trimToWidth(mod.getName(), w - 88f, 14f), x + 16f, y + 17f, 14f, 0xFFF8FAFC);

        if (!(mod instanceof VisualModules.GuiThemeSettings)) {
            float pillW = 54f, pillH = 21f;
            float pillX = x + w - pillW - 14f;
            float pillY = y + 14f;
            boolean on = mod.isEnabled();
            boolean pillHov = Render2D.isHovered(pmx, pmy, pillX, pillY, pillW, pillH);
            int pillBg = on ? accent : (pillHov ? 0xFF242B3B : 0xFF1B202E);
            Render2D.fillRoundedRect(g, pillX, pillY, pillW, pillH, 10.5f, pillBg);
            font.drawCenteredString(g, on ? "ВКЛ" : "ВЫКЛ", pillX + pillW * 0.5f, pillY + 6f, 9.5f,
                    on ? 0xFF090B10 : 0xFF94A3B8);
        }

        font.drawRegular(g, font.trimRegularToWidth(mod.getDescription(), w - 32f, 10f), x + 16f, y + 36f, 10f, 0xFF64748B);
        g.fill(Math.round(x + 14f), Math.round(y + 52f), Math.round(x + w - 14f), Math.round(y + 53f), 0xFF1A1F2C);

        float bodyTop = y + 62f;
        float bodyBot = y + h - 14f;
        float sy = bodyTop - settingsScroll;

        if (mod.getSettings().isEmpty()) {
            font.drawRegular(g, "У модуля нет параметров", x + 16f, bodyTop + 8f, 11.5f, 0xFF5D6A82);
            return;
        }

        int scX1 = Math.max(0, Math.round(x + 2f));
        int scY1 = Math.max(0, Math.round(bodyTop));
        int scX2 = Math.max(scX1 + 1, Math.round(x + w - 2f));
        int scY2 = Math.max(scY1 + 1, Math.round(bodyBot));
        g.enableScissor(scX1, scY1, scX2, scY2);

        float totalH = 0f;
        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 30f
                    : (s instanceof Setting.SliderSetting) ? 38f
                    : (s instanceof Setting.ColorSetting && Setting.ColorSetting.getPalette().length > 6) ? 72f : 44f;
            totalH += itemH;

            if (sy + itemH >= bodyTop - 4f && sy <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    boolean rowHov = Render2D.isHovered(pmx, pmy, x + 12f, sy, w - 24f, 26f);
                    float anim = boolAnims.getOrDefault(bs, bs.getValue() ? 1f : 0f);
                    anim = Render2D.lerp(anim, bs.getValue() ? 1f : 0f, frameDeltaStep);
                    boolAnims.put(bs, anim);

                    font.drawRegular(g, s.getName(), x + 16f, sy + 5f, 11.5f, rowHov ? 0xFFF8FAFC : 0xFFE2E8F0);
                    float swW = 28f, swH = 14f;
                    float swX = x + w - swW - 14f;
                    Render2D.fillRoundedRect(g, swX, sy + 4f, swW, swH, 7f, Render2D.lerpColor(0xFF212736, accent, anim));
                    float knobR = 4.8f;
                    float knobCX = swX + 2.2f + knobR + anim * (swW - swH);
                    Render2D.drawCircle(g, knobCX, sy + 4f + swH * 0.5f, knobR, 0xFFFFFFFF);
                } else if (s instanceof Setting.SliderSetting ss) {
                    String valStr = ss.getStep() >= 1.0
                            ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                            : String.format(Locale.ROOT, "%.2f", ss.getValue());
                    font.drawRegular(g, s.getName(), x + 16f, sy, 11.5f, 0xFFE2E8F0);
                    float valW = font.getWidth(valStr, 11.5f);
                    font.drawString(g, valStr, x + w - 14f - valW, sy, 11.5f, accent);

                    float trackX = x + 16f;
                    float trackY = sy + 18f;
                    float trackW = w - 32f;
                    float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));
                    boolean hov = draggingSlider == ss || Render2D.isHovered(pmx, pmy, trackX - 8f, sy + 8f, trackW + 16f, 22f);

                    Render2D.fillRoundedRect(g, trackX, trackY, trackW, 4.5f, 2.25f, 0xFF212736);
                    Render2D.fillRoundedRect(g, trackX, trackY, Math.max(4.5f, trackW * norm), 4.5f, 2.25f, accent);
                    float kx = trackX + trackW * norm;
                    float ky = trackY + 2.25f;
                    if (hov) {
                        Render2D.drawCircle(g, kx, ky, 8f, Render2D.withAlpha(accent, 65));
                    }
                    Render2D.drawCircle(g, kx, ky, hov ? 5.6f : 4.8f, 0xFFFFFFFF);
                } else if (s instanceof Setting.ModeSetting ms) {
                    font.drawRegular(g, s.getName(), x + 16f, sy, 11f, 0xFF94A3B8);
                    float boxX = x + 16f, boxY = sy + 16f, boxW = w - 32f, boxH = 23f;
                    boolean hov = Render2D.isHovered(pmx, pmy, boxX, boxY, boxW, boxH);
                    Render2D.fillRoundedRect(g, boxX, boxY, boxW, boxH, 7f, hov ? 0xFF181D2B : 0xFF131722);
                    Render2D.drawRoundedOutline(g, boxX, boxY, boxW, boxH, 7f, 1f, hov ? 0xFF2C3448 : 0xFF202636);
                    font.drawString(g, "‹", boxX + 10f, boxY + 6f, 11f, 0xFF64748B);
                    font.drawCenteredString(g, ms.getValue(), boxX + boxW * 0.5f, boxY + 6f, 11f, 0xFFF1F5F9);
                    font.drawString(g, "›", boxX + boxW - 15f, boxY + 6f, 11f, 0xFF64748B);
                } else if (s instanceof Setting.ColorSetting cs) {
                    font.drawRegular(g, s.getName(), x + 16f, sy, 11f, 0xFF94A3B8);
                    int[] palette = Setting.ColorSetting.getPalette();
                    float swSz = 22f;
                    float gapX = 11f;
                    for (int ci = 0; ci < palette.length; ci++) {
                        int c = palette[ci];
                        int colIdx = ci % 6;
                        int rowIdx = ci / 6;
                        float sx = x + 16f + colIdx * (swSz + gapX);
                        float cy = sy + 18f + rowIdx * 26f;
                        if (cs.getValue() == c) {
                            Render2D.drawRoundedOutline(g, sx - 2.5f, cy - 2.5f, swSz + 5f, swSz + 5f, 7f, 1.5f, 0xFFFFFFFF);
                        }
                        Render2D.fillRoundedRect(g, sx, cy, swSz, swSz, 5.5f, c);
                    }
                }
            }
            sy += itemH;
        }
        g.disableScissor();
        maxSettingsScroll = Math.max(0f, totalH - (bodyBot - bodyTop));
        if (targetSettingsScroll > maxSettingsScroll) targetSettingsScroll = maxSettingsScroll;
        if (settingsScroll > maxSettingsScroll) settingsScroll = maxSettingsScroll;
    }

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h,
                                    float pmx, float pmy, int accent) {
        Render2D.fillRoundedRect(g, x, y, w, 52f, 8f, 0xFF10131C);
        Render2D.drawRoundedOutline(g, x, y, w, 52f, 8f, 1f, 0xFF1E2432);

        String inputDisplay = newProfileName + (profileInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        Render2D.fillRoundedRect(g, x + 10f, y + 10f, w - 144f, 32f, 7f, 0xFF0A0C12);
        Render2D.drawRoundedOutline(g, x + 10f, y + 10f, w - 144f, 32f, 7f, 1f, profileInputFocused ? accent : 0xFF202636);
        font.drawString(g, inputDisplay, x + 18f, y + 20f, 13f, 0xFFE2E8F0);

        float saveBtnX = x + w - 124f;
        boolean saveHov = Render2D.isHovered(pmx, pmy, saveBtnX, y + 10f, 114f, 32f);
        Render2D.fillRoundedRect(g, saveBtnX, y + 10f, 114f, 32f, 7f, saveHov ? accent : Render2D.withAlpha(accent, 215));
        font.drawCenteredString(g, "Сохранить", saveBtnX + 57f, y + 20f, 13f, 0xFF090B10);

        List<String> profiles = ModuleConfig.listProfiles();
        float listTop = y + 60f;
        float listH = Math.max(40f, h - 60f);
        float totalH = profiles.size() * 50f;
        maxProfilesScroll = Math.max(0f, totalH - listH);
        if (targetProfilesScroll > maxProfilesScroll) targetProfilesScroll = maxProfilesScroll;
        if (profilesScroll > maxProfilesScroll) profilesScroll = maxProfilesScroll;

        int scX1 = Math.max(0, Math.round(x));
        int scY1 = Math.max(0, Math.round(listTop));
        int scX2 = Math.max(scX1 + 1, Math.round(x + w));
        int scY2 = Math.max(scY1 + 1, Math.round(listTop + listH));
        g.enableScissor(scX1, scY1, scX2, scY2);

        float py = listTop + 4f - profilesScroll;
        for (String name : profiles) {
            Render2D.fillRoundedRect(g, x, py, w, 42f, 8f, 0xFF10131C);
            Render2D.drawRoundedOutline(g, x, py, w, 42f, 8f, 1f, 0xFF1E2432);
            font.drawString(g, name, x + 14f, py + 14f, 13.5f, 0xFFF8FAFC);

            float loadX = x + w - 164f;
            boolean loadHov = Render2D.isHovered(pmx, pmy, loadX, py + 7f, 102f, 28f);
            Render2D.fillRoundedRect(g, loadX, py + 7f, 102f, 28f, 6f, loadHov ? accent : Render2D.withAlpha(accent, 200));
            font.drawCenteredString(g, "Загрузить", loadX + 51f, py + 15f, 12.5f, 0xFF090B10);

            float delX = x + w - 54f;
            boolean delHov = Render2D.isHovered(pmx, pmy, delX, py + 7f, 44f, 28f);
            Render2D.fillRoundedRect(g, delX, py + 7f, 44f, 28f, 6f, delHov ? 0xFFEF4444 : 0xB8EF4444);
            font.drawCenteredString(g, "✕", delX + 22f, py + 15f, 12.5f, 0xFFFFFFFF);
            py += 50f;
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
            float startY = wy + 66f;
            float stepY = 38f;
            Category[] cats = Category.values();
            for (int i = 0; i < cats.length; i++) {
                float cy = startY + i * stepY;
                if (Render2D.isHovered(pmx, pmy, wx + 12f, cy, SIDEBAR_W - 24f, 32f)) {
                    if (activeCategory != cats[i] || selectedModule instanceof VisualModules.GuiThemeSettings) {
                        catTransition = 0.25f;
                    }
                    activeCategory = cats[i];
                    scrollOffset = 0f;
                    targetScrollOffset = 0f;
                    profilesScroll = 0f;
                    targetProfilesScroll = 0f;
                    selectedModule = null;
                    ensureSelectedModule();
                    return true;
                }
            }
            float themeY = wy + winH - 48f;
            if (Render2D.isHovered(pmx, pmy, wx + 12f, themeY, SIDEBAR_W - 24f, 32f)) {
                VisualModules.GuiThemeSettings themeMod = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
                if (themeMod != null) {
                    if (activeCategory == Category.PROFILES) {
                        activeCategory = Category.VISUALS;
                    }
                    selectedModule = themeMod;
                    settingsScroll = 0f;
                    targetSettingsScroll = 0f;
                }
                return true;
            }
            return true;
        }

        boolean showInspector = activeCategory != Category.PROFILES && winW >= 700f;
        float inspW = showInspector ? INSPECTOR_W : 0f;
        float mainX = wx + SIDEBAR_W;
        float mainW = winW - SIDEBAR_W - inspW;

        if (showInspector && pmx >= wx + winW - INSPECTOR_W) {
            handleInspectorClick(wx + winW - INSPECTOR_W, wy, INSPECTOR_W, winH, pmx, pmy);
            return true;
        }

        // Search box + clear button
        float searchW = Math.min(210f, Math.max(120f, mainW * 0.38f));
        float searchX = mainX + mainW - searchW - 16f;
        float searchY = wy + 12f;
        if (!searchQuery.isEmpty() && Render2D.isHovered(pmx, pmy, searchX + searchW - 24f, searchY + 4f, 20f, 20f)) {
            searchQuery = "";
            scrollOffset = 0f;
            targetScrollOffset = 0f;
            searchFocused = true;
            return true;
        }
        searchFocused = Render2D.isHovered(pmx, pmy, searchX, searchY, searchW, 28f);

        float contentX = mainX + 16f;
        float contentW = mainW - 32f;
        float bodyY = wy + 52f + 14f;
        float bodyH = winH - 52f - 28f;

        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(pmx, pmy, contentX + 10f, bodyY + 10f, contentW - 144f, 32f);
            float saveBtnX = contentX + contentW - 124f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, bodyY + 10f, 114f, 32f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }
            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 64f - profilesScroll;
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
                py += 50f;
            }
            return true;
        } else {
            profileInputFocused = false;
        }

        List<Module> list = getFilteredModules();
        int cols = contentW > 450f ? 2 : 1;
        float gap = 10f;
        float cardW = (contentW - gap * (cols - 1)) / cols;
        float cardH = 54f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = contentX + col * (cardW + gap);
            float cy = bodyY + row * (cardH + gap) - scrollOffset;
            if (cy + cardH < bodyY - 6f || cy > bodyY + bodyH + 6f) continue;

            if (Render2D.isHovered(pmx, pmy, cx, cy, cardW, cardH)) {
                float swW = 32f;
                float swX = cx + cardW - swW - 12f;
                boolean clickedSwitch = Render2D.isHovered(pmx, pmy, swX - 4f, cy + 10f, swW + 8f, 34f);
                if (button == 1 || clickedSwitch || m.getSettings().isEmpty()) {
                    m.toggle();
                    ModuleConfig.saveDefault();
                }
                if (selectedModule != m) {
                    settingsScroll = 0f;
                    targetSettingsScroll = 0f;
                }
                selectedModule = m;
                return true;
            }
        }
        return true;
    }

    private void handleInspectorClick(float x, float y, float w, float h, double pmx, double pmy) {
        if (selectedModule == null) return;
        Module mod = selectedModule;

        if (!(mod instanceof VisualModules.GuiThemeSettings)) {
            float pillW = 54f, pillH = 21f;
            float pillX = x + w - pillW - 14f;
            float pillY = y + 14f;
            if (Render2D.isHovered(pmx, pmy, pillX, pillY, pillW, pillH)) {
                mod.toggle();
                ModuleConfig.saveDefault();
                return;
            }
        }

        float bodyTop = y + 62f;
        float bodyBot = y + h - 14f;
        float sy = bodyTop - settingsScroll;

        for (Setting<?> s : mod.getSettings()) {
            float itemH = (s instanceof Setting.BooleanSetting) ? 30f
                    : (s instanceof Setting.SliderSetting) ? 38f
                    : (s instanceof Setting.ColorSetting && Setting.ColorSetting.getPalette().length > 6) ? 72f : 44f;
            if (sy + itemH >= bodyTop - 4f && sy <= bodyBot + 4f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    if (Render2D.isHovered(pmx, pmy, x + 12f, sy, w - 24f, 26f)) {
                        bs.toggle();
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.SliderSetting ss) {
                    float trackX = x + 16f;
                    float trackW = w - 32f;
                    if (Render2D.isHovered(pmx, pmy, trackX - 8f, sy + 8f, trackW + 16f, 22f)) {
                        draggingSlider = ss;
                        sliderTrackX = trackX;
                        sliderTrackW = trackW;
                        updateSlider(pmx);
                        return;
                    }
                } else if (s instanceof Setting.ModeSetting ms) {
                    float boxX = x + 16f, boxY = sy + 16f, boxW = w - 32f, boxH = 23f;
                    if (Render2D.isHovered(pmx, pmy, boxX, boxY, boxW, boxH)) {
                        if (pmx < boxX + boxW * 0.35f) {
                            ms.cycleBackward();
                        } else {
                            ms.cycle();
                        }
                        ModuleConfig.saveDefault();
                        return;
                    }
                } else if (s instanceof Setting.ColorSetting cs) {
                    int[] palette = Setting.ColorSetting.getPalette();
                    float swSz = 22f;
                    float gapX = 11f;
                    for (int ci = 0; ci < palette.length; ci++) {
                        int c = palette[ci];
                        int colIdx = ci % 6;
                        int rowIdx = ci / 6;
                        float sx = x + 16f + colIdx * (swSz + gapX);
                        float cy = sy + 18f + rowIdx * 26f;
                        if (Render2D.isHovered(pmx, pmy, sx - 3f, cy - 3f, swSz + 6f, swSz + 6f)) {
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

        boolean showInspector = activeCategory != Category.PROFILES && winW >= 700f;
        if (showInspector && pmx >= wx + winW - INSPECTOR_W) {
            targetSettingsScroll = Math.max(0f, Math.min(maxSettingsScroll, targetSettingsScroll - (float) verticalAmount * 34f));
            return true;
        }

        if (activeCategory == Category.PROFILES) {
            targetProfilesScroll = Math.max(0f, Math.min(maxProfilesScroll, targetProfilesScroll - (float) verticalAmount * 34f));
            return true;
        }

        targetScrollOffset = Math.max(0f, Math.min(maxScroll, targetScrollOffset - (float) verticalAmount * 42f));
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
