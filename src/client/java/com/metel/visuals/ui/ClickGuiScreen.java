package com.metel.visuals.ui;

import com.metel.visuals.config.ModuleConfig;
import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.Category;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.Setting;
import com.metel.visuals.module.impl.VisualModules;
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
 * Premium winter ClickGUI for Metel Visuals:
 * - Rounded glass-ice panels (zero sharp corners)
 * - Left category sidebar (Visuals / HUD / Effects / Misc / Профили)
 * - Center 2-column module card grid (icon, title, description, animated toggle)
 * - Right slide-out module settings panel (boolean, slider, mode, color swatches)
 */
public class ClickGuiScreen extends Screen {
    private static final float WIN_W = 660f;
    private static final float WIN_H = 400f;
    private static final float SIDEBAR_W = 148f;
    private static final float SETTINGS_W = 215f;

    private Category activeCategory = Category.VISUALS;
    private Module selectedModule = null;
    private float settingsSlideAnim = 0f;
    private float openAnim = 0f;
    private float scrollOffset = 0f;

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
        openAnim = 0.05f;
    }

    @Override
    public void onClose() {
        ModuleConfig.saveDefault();
        super.onClose();
    }

    private float getWinX() {
        return (this.width - WIN_W) * 0.5f;
    }

    private float getWinY() {
        return (this.height - WIN_H) * 0.5f;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        VisualModules.GuiThemeSettings theme = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
        boolean animEnabled = theme == null || theme.animations.getValue();
        int accent = theme != null ? theme.accentColor.getValue() : 0xFF38BDF8;
        int bgAlpha = theme != null ? Math.round(theme.bgOpacity.getValue().floatValue() * 2.4f) : 215;

        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, 0.22f) : 1f;
        float targetSlide = (selectedModule != null && activeCategory != Category.PROFILES) ? 1f : 0f;
        settingsSlideAnim = animEnabled ? Render2D.lerp(settingsSlideAnim, targetSlide, 0.24f) : targetSlide;

        // Dim backdrop + snowfall
        g.fill(0, 0, this.width, this.height, Render2D.withAlpha(0x040914, Math.round(145 * openAnim)));

        VisualModules.SnowfallEffect snow = ModuleManager.get().getModule(VisualModules.SnowfallEffect.class);
        if (snow == null || snow.isEnabled()) {
            int count = snow != null ? snow.density.getValue().intValue() : 65;
            Render2D.renderSnowfall(g, this.width, this.height, count, openAnim);
        }

        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 14f;

        // Main window container
        Render2D.fillRoundedGradientVertical(g, wx, wy, WIN_W, WIN_H, 14f,
                Render2D.withAlpha(0x0B1324, bgAlpha),
                Render2D.withAlpha(0x0F1C34, bgAlpha));
        Render2D.drawRoundedOutline(g, wx, wy, WIN_W, WIN_H, 14f, 1.2f, Render2D.withAlpha(accent, 115));

        // Left Sidebar
        Render2D.fillRoundedRect(g, wx + 8f, wy + 8f, SIDEBAR_W - 8f, WIN_H - 16f, 11f, 0xB8080F1E);
        Render2D.drawRoundedOutline(g, wx + 8f, wy + 8f, SIDEBAR_W - 8f, WIN_H - 16f, 11f, 1f, Render2D.withAlpha(0xBAE6FD, 35));

        MetelFontRenderer font = MetelFontRenderer.get();

        // Brand Header
        font.drawStringWithShadow(g, "❄ METEL", wx + 22f, wy + 22f, 16f, 0xFFF0F9FF);
        font.drawString(g, "VISUALS 1.21.11", wx + 22f, wy + 40f, 9f, Render2D.withAlpha(accent, 210));

        // Category Buttons
        float catY = wy + 68f;
        for (Category cat : Category.values()) {
            boolean active = cat == activeCategory;
            boolean hov = Render2D.isHovered(mouseX, mouseY, wx + 16f, catY, SIDEBAR_W - 24f, 30f);

            int btnBg = active
                    ? Render2D.withAlpha(accent, 55)
                    : (hov ? Render2D.withAlpha(0xE0F2FE, 20) : 0x00000000);
            if (((btnBg >>> 24) & 0xFF) > 0) {
                Render2D.fillRoundedRect(g, wx + 16f, catY, SIDEBAR_W - 24f, 30f, 8f, btnBg);
            }
            if (active) {
                Render2D.drawRoundedOutline(g, wx + 16f, catY, SIDEBAR_W - 24f, 30f, 8f, 1f, Render2D.withAlpha(accent, 170));
                Render2D.fillRoundedRect(g, wx + 19f, catY + 7f, 3f, 16f, 1.5f, accent);
            }

            int textCol = active ? 0xFFF0F9FF : (hov ? 0xFFBAE6FD : 0xFF94A3B8);
            font.drawString(g, cat.getIcon() + "  " + cat.getDisplayName(), wx + 28f, catY + 9f, 11f, textCol);
            catY += 36f;
        }

        // Footer hint in sidebar
        font.drawString(g, "ПКМ по карточке —", wx + 20f, wy + WIN_H - 36f, 8.5f, 0xFF64748B);
        font.drawString(g, "открыть настройки", wx + 20f, wy + WIN_H - 25f, 8.5f, 0xFF64748B);

        // Top Search Bar in Content Area
        float contentX = wx + SIDEBAR_W + 12f;
        float slideW = SETTINGS_W * settingsSlideAnim;
        float contentW = WIN_W - SIDEBAR_W - 24f - (slideW > 2f ? slideW + 8f : 0f);

        float searchH = 26f;
        Render2D.fillRoundedRect(g, contentX, wy + 12f, contentW, searchH, 8f, 0xB0080F1E);
        Render2D.drawRoundedOutline(g, contentX, wy + 12f, contentW, searchH, 8f, 1f,
                searchFocused ? accent : Render2D.withAlpha(0xBAE6FD, 45));

        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск модулей..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        int searchCol = searchQuery.isEmpty() && !searchFocused ? 0xFF64748B : 0xFFE0F2FE;
        font.drawString(g, searchLabel, contentX + 12f, wy + 19f, 10.5f, searchCol);

        // Main Content Area (Modules Grid OR Profiles)
        float bodyY = wy + 48f;
        float bodyH = WIN_H - 60f;
        g.enableScissor(Math.round(contentX), Math.round(bodyY), Math.round(contentX + contentW), Math.round(bodyY + bodyH));

        if (activeCategory == Category.PROFILES) {
            renderProfilesView(g, font, contentX, bodyY, contentW, bodyH, mouseX, mouseY, accent);
        } else {
            renderModulesGrid(g, font, contentX, bodyY, contentW, bodyH, mouseX, mouseY, accent);
        }

        g.disableScissor();

        // Right Slide-Out Settings Panel
        if (settingsSlideAnim > 0.02f && selectedModule != null) {
            float panelW = SETTINGS_W;
            float panelX = wx + WIN_W - 12f - panelW * settingsSlideAnim;
            float panelY = wy + 12f;
            float panelH = WIN_H - 24f;

            g.enableScissor(Math.round(wx + SIDEBAR_W), Math.round(wy), Math.round(wx + WIN_W), Math.round(wy + WIN_H));
            renderSettingsPanel(g, font, selectedModule, panelX, panelY, panelW, panelH, mouseX, mouseY, accent);
            g.disableScissor();
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h, int mouseX, int mouseY, int accent) {
        List<Module> list = getFilteredModules();
        int cols = w > 340f ? 2 : 1;
        float gap = 10f;
        float cardW = (w - gap * (cols - 1)) / cols;
        float cardH = 68f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = x + col * (cardW + gap);
            float cy = y + row * (cardH + gap) - scrollOffset;

            boolean hovered = Render2D.isHovered(mouseX, mouseY, cx, cy, cardW, cardH);
            m.stepAnimations(hovered, 0.22f);

            int cardBg = Render2D.lerpColor(0xC00A1426, 0xD811223E, Math.max(m.getHoverAnim() * 0.5f, m.getToggleAnim() * 0.65f));
            int borderCol = m.isEnabled()
                    ? Render2D.withAlpha(accent, 175)
                    : Render2D.withAlpha(0xBAE6FD, hovered ? 85 : 38);

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 10f, cardBg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 10f, 1f, borderCol);

            // Icon pill
            int iconBg = m.isEnabled() ? Render2D.withAlpha(accent, 55) : 0x80101D33;
            Render2D.fillRoundedRect(g, cx + 10f, cy + 11f, 24f, 24f, 7f, iconBg);
            font.drawCenteredString(g, m.getIcon(), cx + 22f, cy + 17f, 11.5f, m.isEnabled() ? accent : 0xFF94A3B8);

            // Title & Description
            String title = font.trimToWidth(m.getName(), cardW - 92f, 11.5f);
            font.drawStringWithShadow(g, title, cx + 42f, cy + 13f, 11.5f, 0xFFF0F9FF);

            String desc = font.trimToWidth(m.getDescription(), cardW - 22f, 8.8f);
            font.drawString(g, desc, cx + 11f, cy + 44f, 8.8f, 0xFF94A3B8);

            // Toggle Switch (top right of card)
            float swW = 30f;
            float swH = 15f;
            float swX = cx + cardW - swW - 10f;
            float swY = cy + 14f;
            int trackCol = Render2D.lerpColor(0xFF1E293B, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 7.5f, trackCol);
            float knobX = swX + 2f + m.getToggleAnim() * (swW - swH);
            Render2D.drawCircle(g, knobX + (swH - 4f) * 0.5f, swY + swH * 0.5f, (swH - 4f) * 0.5f, 0xFFFFFFFF);
        }
    }

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, float h, int mouseX, int mouseY, int accent) {
        // Create profile bar
        Render2D.fillRoundedRect(g, x, y, w, 46f, 10f, 0xC00A1426);
        Render2D.drawRoundedOutline(g, x, y, w, 46f, 10f, 1f, Render2D.withAlpha(accent, 90));

        font.drawString(g, "Новый профиль:", x + 12f, y + 8f, 9f, 0xFF94A3B8);
        String inputDisplay = newProfileName + (profileInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        Render2D.fillRoundedRect(g, x + 12f, y + 20f, w - 120f, 20f, 6f, 0xB0070D19);
        Render2D.drawRoundedOutline(g, x + 12f, y + 20f, w - 120f, 20f, 6f, 1f,
                profileInputFocused ? accent : Render2D.withAlpha(0xBAE6FD, 45));
        font.drawString(g, inputDisplay, x + 18f, y + 25f, 10f, 0xFFE0F2FE);

        float saveBtnX = x + w - 98f;
        boolean saveHov = Render2D.isHovered(mouseX, mouseY, saveBtnX, y + 20f, 86f, 20f);
        Render2D.fillRoundedRect(g, saveBtnX, y + 20f, 86f, 20f, 6f, saveHov ? accent : Render2D.withAlpha(accent, 190));
        font.drawCenteredString(g, "Сохранить", saveBtnX + 43f, y + 25f, 10f, 0xFF071120);

        // List saved profiles
        List<String> profiles = ModuleConfig.listProfiles();
        float py = y + 58f;
        for (String name : profiles) {
            Render2D.fillRoundedRect(g, x, py, w, 36f, 9f, 0xB80A1426);
            Render2D.drawRoundedOutline(g, x, py, w, 36f, 9f, 1f, Render2D.withAlpha(0xBAE6FD, 45));
            font.drawStringWithShadow(g, "★  " + name, x + 14f, py + 12f, 11f, 0xFFF0F9FF);

            float loadX = x + w - 140f;
            boolean loadHov = Render2D.isHovered(mouseX, mouseY, loadX, py + 8f, 74f, 20f);
            Render2D.fillRoundedRect(g, loadX, py + 8f, 74f, 20f, 6f, loadHov ? Render2D.withAlpha(accent, 210) : Render2D.withAlpha(accent, 120));
            font.drawCenteredString(g, "Загрузить", loadX + 37f, py + 13f, 9.5f, 0xFFF0F9FF);

            float delX = x + w - 58f;
            boolean delHov = Render2D.isHovered(mouseX, mouseY, delX, py + 8f, 46f, 20f);
            Render2D.fillRoundedRect(g, delX, py + 8f, 46f, 20f, 6f, delHov ? 0xD0EF4444 : 0x80EF4444);
            font.drawCenteredString(g, "✕", delX + 23f, py + 13f, 9.5f, 0xFFFFFFFF);

            py += 44f;
        }
    }

    private void renderSettingsPanel(GuiGraphics g, MetelFontRenderer font, Module mod, float x, float y, float w, float h, int mouseX, int mouseY, int accent) {
        Render2D.fillRoundedGradientVertical(g, x, y, w, h, 11f, 0xE80A1324, 0xE80E1B33);
        Render2D.drawRoundedOutline(g, x, y, w, h, 11f, 1f, Render2D.withAlpha(accent, 130));

        // Header + Close button
        font.drawStringWithShadow(g, font.trimToWidth(mod.getName(), w - 46f, 12.5f), x + 14f, y + 14f, 12.5f, 0xFFF0F9FF);
        font.drawString(g, "Настройки модуля", x + 14f, y + 30f, 8.8f, Render2D.withAlpha(accent, 200));

        boolean closeHov = Render2D.isHovered(mouseX, mouseY, x + w - 30f, y + 12f, 18f, 18f);
        Render2D.fillRoundedRect(g, x + w - 30f, y + 12f, 18f, 18f, 5f, closeHov ? 0x80BAE6FD : 0x35BAE6FD);
        font.drawCenteredString(g, "✕", x + w - 21f, y + 16f, 9.5f, 0xFFE0F2FE);

        float sy = y + 52f;
        if (mod.getSettings().isEmpty()) {
            font.drawString(g, "Нет доп. параметров", x + 14f, sy, 10f, 0xFF64748B);
            return;
        }

        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.BooleanSetting bs) {
                font.drawString(g, s.getName(), x + 14f, sy + 4f, 10f, 0xFFE0F2FE);
                float swW = 28f, swH = 14f;
                float swX = x + w - swW - 14f;
                int track = bs.getValue() ? accent : 0xFF1E293B;
                Render2D.fillRoundedRect(g, swX, sy + 2f, swW, swH, 7f, track);
                float knobX = bs.getValue() ? swX + swW - swH + 2f : swX + 2f;
                Render2D.drawCircle(g, knobX + 5f, sy + 9f, 5f, 0xFFFFFFFF);
                sy += 30f;
            } else if (s instanceof Setting.SliderSetting ss) {
                String valStr = ss.getStep() >= 1.0
                        ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                        : String.format(Locale.ROOT, "%.2f", ss.getValue());
                font.drawString(g, s.getName(), x + 14f, sy, 10f, 0xFFE0F2FE);
                float valW = font.getWidth(valStr, 9.5f);
                font.drawString(g, valStr, x + w - 14f - valW, sy, 9.5f, accent);

                float trackX = x + 14f;
                float trackY = sy + 16f;
                float trackW = w - 28f;
                float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));

                Render2D.fillRoundedRect(g, trackX, trackY, trackW, 5f, 2.5f, 0xFF1E293B);
                Render2D.fillRoundedRect(g, trackX, trackY, Math.max(5f, trackW * norm), 5f, 2.5f, accent);
                Render2D.drawCircle(g, trackX + trackW * norm, trackY + 2.5f, 5f, 0xFFFFFFFF);
                sy += 34f;
            } else if (s instanceof Setting.ModeSetting ms) {
                font.drawString(g, s.getName(), x + 14f, sy, 10f, 0xFFE0F2FE);
                Render2D.fillRoundedRect(g, x + 14f, sy + 15f, w - 28f, 20f, 6f, 0xB0070D19);
                Render2D.drawRoundedOutline(g, x + 14f, sy + 15f, w - 28f, 20f, 6f, 1f, Render2D.withAlpha(accent, 90));
                font.drawCenteredString(g, ms.getValue(), x + w * 0.5f, sy + 20f, 9.5f, 0xFFE0F2FE);
                sy += 44f;
            } else if (s instanceof Setting.ColorSetting cs) {
                font.drawString(g, s.getName(), x + 14f, sy, 10f, 0xFFE0F2FE);
                int[] palette = Setting.ColorSetting.getPalette();
                float swSize = 18f;
                float sx = x + 14f;
                for (int c : palette) {
                    boolean active = cs.getValue() == c;
                    Render2D.fillRoundedRect(g, sx, sy + 16f, swSize, swSize, 5f, c);
                    if (active) {
                        Render2D.drawRoundedOutline(g, sx - 1f, sy + 15f, swSize + 2f, swSize + 2f, 6f, 1.5f, 0xFFFFFFFF);
                    }
                    sx += swSize + 6f;
                }
                sy += 44f;
            }
        }
    }

    private List<Module> getFilteredModules() {
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<Module> base = q.isEmpty()
                ? ModuleManager.get().getByCategory(activeCategory)
                : ModuleManager.get().getModules().stream()
                .filter(m -> m.getName().toLowerCase(Locale.ROOT).contains(q)
                        || m.getDescription().toLowerCase(Locale.ROOT).contains(q))
                .toList();
        return base;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();

        float wx = getWinX();
        float wy = getWinY();

        // Check right settings panel clicks first
        if (settingsSlideAnim > 0.7f && selectedModule != null) {
            float panelX = wx + WIN_W - 12f - SETTINGS_W * settingsSlideAnim;
            float panelY = wy + 12f;
            float panelH = WIN_H - 24f;
            if (Render2D.isHovered(mouseX, mouseY, panelX, panelY, SETTINGS_W, panelH)) {
                if (Render2D.isHovered(mouseX, mouseY, panelX + SETTINGS_W - 30f, panelY + 12f, 18f, 18f)) {
                    selectedModule = null;
                    return true;
                }
                handleSettingsClick(selectedModule, panelX, panelY, SETTINGS_W, mouseX, mouseY);
                return true;
            }
        }

        // Sidebar category clicks
        float catY = wy + 68f;
        for (Category cat : Category.values()) {
            if (Render2D.isHovered(mouseX, mouseY, wx + 16f, catY, SIDEBAR_W - 24f, 30f)) {
                activeCategory = cat;
                scrollOffset = 0f;
                if (cat == Category.PROFILES) {
                    selectedModule = null;
                }
                return true;
            }
            catY += 36f;
        }

        float contentX = wx + SIDEBAR_W + 12f;
        float slideW = SETTINGS_W * settingsSlideAnim;
        float contentW = WIN_W - SIDEBAR_W - 24f - (slideW > 2f ? slideW + 8f : 0f);

        // Search focus
        searchFocused = Render2D.isHovered(mouseX, mouseY, contentX, wy + 12f, contentW, 26f);

        float bodyY = wy + 48f;
        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(mouseX, mouseY, contentX + 12f, bodyY + 20f, contentW - 120f, 20f);

            float saveBtnX = contentX + contentW - 98f;
            if (Render2D.isHovered(mouseX, mouseY, saveBtnX, bodyY + 20f, 86f, 20f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }

            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 58f;
            for (String name : profiles) {
                float loadX = contentX + contentW - 140f;
                if (Render2D.isHovered(mouseX, mouseY, loadX, py + 8f, 74f, 20f)) {
                    ModuleConfig.loadProfile(name);
                    return true;
                }
                float delX = contentX + contentW - 58f;
                if (Render2D.isHovered(mouseX, mouseY, delX, py + 8f, 46f, 20f)) {
                    ModuleConfig.deleteProfile(name);
                    return true;
                }
                py += 44f;
            }
            return true;
        } else {
            profileInputFocused = false;
        }

        // Module cards clicks
        List<Module> list = getFilteredModules();
        int cols = contentW > 340f ? 2 : 1;
        float gap = 10f;
        float cardW = (contentW - gap * (cols - 1)) / cols;
        float cardH = 68f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = contentX + col * (cardW + gap);
            float cy = bodyY + row * (cardH + gap) - scrollOffset;

            if (Render2D.isHovered(mouseX, mouseY, cx, cy, cardW, cardH)) {
                if (button == 1) {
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

    private void handleSettingsClick(Module mod, float x, float y, float w, double mouseX, double mouseY) {
        float sy = y + 52f;
        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.BooleanSetting bs) {
                if (Render2D.isHovered(mouseX, mouseY, x + 10f, sy, w - 20f, 26f)) {
                    bs.toggle();
                    ModuleConfig.saveDefault();
                    return;
                }
                sy += 30f;
            } else if (s instanceof Setting.SliderSetting ss) {
                float trackX = x + 14f;
                float trackW = w - 28f;
                if (Render2D.isHovered(mouseX, mouseY, trackX - 4f, sy + 10f, trackW + 8f, 18f)) {
                    draggingSlider = ss;
                    sliderTrackX = trackX;
                    sliderTrackW = trackW;
                    updateSlider(mouseX);
                    return;
                }
                sy += 34f;
            } else if (s instanceof Setting.ModeSetting ms) {
                if (Render2D.isHovered(mouseX, mouseY, x + 14f, sy + 15f, w - 28f, 20f)) {
                    ms.cycle();
                    ModuleConfig.saveDefault();
                    return;
                }
                sy += 44f;
            } else if (s instanceof Setting.ColorSetting cs) {
                int[] palette = Setting.ColorSetting.getPalette();
                float sx = x + 14f;
                for (int c : palette) {
                    if (Render2D.isHovered(mouseX, mouseY, sx, sy + 16f, 18f, 18f)) {
                        cs.setValue(c);
                        ModuleConfig.saveDefault();
                        return;
                    }
                    sx += 24f;
                }
                sy += 44f;
            }
        }
    }

    private void updateSlider(double mouseX) {
        if (draggingSlider == null || sliderTrackW <= 0f) return;
        double norm = Math.max(0.0, Math.min(1.0, (mouseX - sliderTrackX) / sliderTrackW));
        double val = draggingSlider.getMin() + norm * (draggingSlider.getMax() - draggingSlider.getMin());
        draggingSlider.setValue(val);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingSlider != null) {
            updateSlider(event.x());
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
        scrollOffset = Math.max(0f, scrollOffset - (float) verticalAmount * 18f);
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
