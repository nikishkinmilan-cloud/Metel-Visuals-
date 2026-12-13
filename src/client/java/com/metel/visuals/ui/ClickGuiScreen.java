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
 * Compact, sleek winter ClickGUI (470x295) for Metel Visuals.
 */
public class ClickGuiScreen extends Screen {
    private static final float WIN_W = 470f;
    private static final float WIN_H = 295f;
    private static final float SIDEBAR_W = 114f;
    private static final float SETTINGS_W = 172f;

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
        openAnim = 0.1f;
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

        openAnim = animEnabled ? Render2D.lerp(openAnim, 1f, 0.25f) : 1f;
        float targetSlide = (selectedModule != null && activeCategory != Category.PROFILES) ? 1f : 0f;
        settingsSlideAnim = animEnabled ? Render2D.lerp(settingsSlideAnim, targetSlide, 0.25f) : targetSlide;

        g.fill(0, 0, this.width, this.height, Render2D.withAlpha(0x040914, Math.round(125 * openAnim)));

        VisualModules.SnowfallEffect snow = ModuleManager.get().getModule(VisualModules.SnowfallEffect.class);
        if (snow == null || snow.isEnabled()) {
            int count = snow != null ? snow.density.getValue().intValue() : 55;
            Render2D.renderSnowfall(g, this.width, this.height, count, openAnim);
        }

        float wx = getWinX();
        float wy = getWinY() + (1f - openAnim) * 10f;

        Render2D.fillRoundedGradientVertical(g, wx, wy, WIN_W, WIN_H, 11f,
                Render2D.withAlpha(0x0B1324, bgAlpha),
                Render2D.withAlpha(0x0F1C34, bgAlpha));
        Render2D.drawRoundedOutline(g, wx, wy, WIN_W, WIN_H, 11f, 1f, Render2D.withAlpha(accent, 125));

        // Compact Left Sidebar
        Render2D.fillRoundedRect(g, wx + 6f, wy + 6f, SIDEBAR_W - 6f, WIN_H - 12f, 9f, 0xB8080F1E);
        Render2D.drawRoundedOutline(g, wx + 6f, wy + 6f, SIDEBAR_W - 6f, WIN_H - 12f, 9f, 1f, Render2D.withAlpha(0xBAE6FD, 30));

        MetelFontRenderer font = MetelFontRenderer.get();
        font.drawStringWithShadow(g, "❄ METEL", wx + 15f, wy + 15f, 12.5f, 0xFFF0F9FF);
        font.drawString(g, "1.21.11 VISUALS", wx + 15f, wy + 30f, 7.5f, Render2D.withAlpha(accent, 210));

        float catY = wy + 48f;
        for (Category cat : Category.values()) {
            boolean active = cat == activeCategory;
            boolean hov = Render2D.isHovered(mouseX, mouseY, wx + 11f, catY, SIDEBAR_W - 16f, 24f);

            int btnBg = active
                    ? Render2D.withAlpha(accent, 55)
                    : (hov ? Render2D.withAlpha(0xE0F2FE, 18) : 0x00000000);
            if (((btnBg >>> 24) & 0xFF) > 0) {
                Render2D.fillRoundedRect(g, wx + 11f, catY, SIDEBAR_W - 16f, 24f, 6f, btnBg);
            }
            if (active) {
                Render2D.fillRoundedRect(g, wx + 13f, catY + 5f, 2.5f, 14f, 1.2f, accent);
            }

            int textCol = active ? 0xFFF0F9FF : (hov ? 0xFFBAE6FD : 0xFF94A3B8);
            font.drawString(g, cat.getIcon() + " " + cat.getDisplayName(), wx + 20f, catY + 7f, 9.5f, textCol);
            catY += 28f;
        }

        font.drawString(g, "ПКМ — настройки", wx + 14f, wy + WIN_H - 22f, 7.5f, 0xFF64748B);

        // Search Bar
        float contentX = wx + SIDEBAR_W + 8f;
        float slideW = SETTINGS_W * settingsSlideAnim;
        float contentW = WIN_W - SIDEBAR_W - 16f - (slideW > 2f ? slideW + 6f : 0f);

        Render2D.fillRoundedRect(g, contentX, wy + 8f, contentW, 21f, 6f, 0xB0080F1E);
        Render2D.drawRoundedOutline(g, contentX, wy + 8f, contentW, 21f, 6f, 1f,
                searchFocused ? accent : Render2D.withAlpha(0xBAE6FD, 40));

        String searchLabel = searchQuery.isEmpty() && !searchFocused
                ? "Поиск..."
                : searchQuery + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        font.drawString(g, searchLabel, contentX + 9f, wy + 14f, 9f, searchQuery.isEmpty() && !searchFocused ? 0xFF64748B : 0xFFE0F2FE);

        float bodyY = wy + 36f;
        float bodyH = WIN_H - 44f;
        g.enableScissor(Math.round(contentX), Math.round(bodyY), Math.round(contentX + contentW), Math.round(bodyY + bodyH));

        if (activeCategory == Category.PROFILES) {
            renderProfilesView(g, font, contentX, bodyY, contentW, mouseX, mouseY, accent);
        } else {
            renderModulesGrid(g, font, contentX, bodyY, contentW, mouseX, mouseY, accent);
        }

        g.disableScissor();

        if (settingsSlideAnim > 0.02f && selectedModule != null) {
            float panelX = wx + WIN_W - 8f - SETTINGS_W * settingsSlideAnim;
            float panelY = wy + 8f;
            float panelH = WIN_H - 16f;

            g.enableScissor(Math.round(wx + SIDEBAR_W), Math.round(wy), Math.round(wx + WIN_W), Math.round(wy + WIN_H));
            renderSettingsPanel(g, font, selectedModule, panelX, panelY, SETTINGS_W, panelH, mouseX, mouseY, accent);
            g.disableScissor();
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, int mouseX, int mouseY, int accent) {
        List<Module> list = getFilteredModules();
        int cols = w > 240f ? 2 : 1;
        float gap = 6f;
        float cardW = (w - gap * (cols - 1)) / cols;
        float cardH = 48f;

        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = x + col * (cardW + gap);
            float cy = y + row * (cardH + gap) - scrollOffset;

            boolean hovered = Render2D.isHovered(mouseX, mouseY, cx, cy, cardW, cardH);
            m.stepAnimations(hovered, 0.25f);

            int cardBg = Render2D.lerpColor(0xC00A1426, 0xD811223E, Math.max(m.getHoverAnim() * 0.5f, m.getToggleAnim() * 0.65f));
            int borderCol = m.isEnabled()
                    ? Render2D.withAlpha(accent, 175)
                    : Render2D.withAlpha(0xBAE6FD, hovered ? 80 : 35);

            Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 8f, cardBg);
            Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 8f, 1f, borderCol);

            // Icon pill
            int iconBg = m.isEnabled() ? Render2D.withAlpha(accent, 55) : 0x80101D33;
            Render2D.fillRoundedRect(g, cx + 7f, cy + 7f, 18f, 18f, 5f, iconBg);
            font.drawCenteredString(g, m.getIcon(), cx + 16f, cy + 11.5f, 9f, m.isEnabled() ? accent : 0xFF94A3B8);

            // Title & Description
            String title = font.trimToWidth(m.getName(), cardW - 66f, 9.5f);
            font.drawStringWithShadow(g, title, cx + 30f, cy + 9f, 9.5f, 0xFFF0F9FF);

            String desc = font.trimToWidth(m.getDescription(), cardW - 16f, 7.5f);
            font.drawString(g, desc, cx + 8f, cy + 32f, 7.5f, 0xFF94A3B8);

            // Toggle Switch
            float swW = 24f;
            float swH = 12f;
            float swX = cx + cardW - swW - 7f;
            float swY = cy + 10f;
            int trackCol = Render2D.lerpColor(0xFF1E293B, accent, m.getToggleAnim());
            Render2D.fillRoundedRect(g, swX, swY, swW, swH, 6f, trackCol);
            float knobX = swX + 1.5f + m.getToggleAnim() * (swW - swH);
            Render2D.drawCircle(g, knobX + (swH - 3f) * 0.5f, swY + swH * 0.5f, (swH - 3f) * 0.5f, 0xFFFFFFFF);
        }
    }

    private void renderProfilesView(GuiGraphics g, MetelFontRenderer font, float x, float y, float w, int mouseX, int mouseY, int accent) {
        Render2D.fillRoundedRect(g, x, y, w, 38f, 8f, 0xC00A1426);
        Render2D.drawRoundedOutline(g, x, y, w, 38f, 8f, 1f, Render2D.withAlpha(accent, 90));

        String inputDisplay = newProfileName + (profileInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        Render2D.fillRoundedRect(g, x + 8f, y + 10f, w - 94f, 18f, 5f, 0xB0070D19);
        Render2D.drawRoundedOutline(g, x + 8f, y + 10f, w - 94f, 18f, 5f, 1f,
                profileInputFocused ? accent : Render2D.withAlpha(0xBAE6FD, 45));
        font.drawString(g, inputDisplay, x + 13f, y + 14.5f, 8.5f, 0xFFE0F2FE);

        float saveBtnX = x + w - 78f;
        boolean saveHov = Render2D.isHovered(mouseX, mouseY, saveBtnX, y + 10f, 70f, 18f);
        Render2D.fillRoundedRect(g, saveBtnX, y + 10f, 70f, 18f, 5f, saveHov ? accent : Render2D.withAlpha(accent, 190));
        font.drawCenteredString(g, "Сохранить", saveBtnX + 35f, y + 14.5f, 8.5f, 0xFF071120);

        List<String> profiles = ModuleConfig.listProfiles();
        float py = y + 46f;
        for (String name : profiles) {
            Render2D.fillRoundedRect(g, x, py, w, 28f, 7f, 0xB80A1426);
            Render2D.drawRoundedOutline(g, x, py, w, 28f, 7f, 1f, Render2D.withAlpha(0xBAE6FD, 40));
            font.drawStringWithShadow(g, "★ " + name, x + 10f, py + 9f, 9.5f, 0xFFF0F9FF);

            float loadX = x + w - 108f;
            Render2D.fillRoundedRect(g, loadX, py + 5f, 62f, 18f, 5f, Render2D.withAlpha(accent, 140));
            font.drawCenteredString(g, "Загрузить", loadX + 31f, py + 9.5f, 8.5f, 0xFFF0F9FF);

            float delX = x + w - 40f;
            Render2D.fillRoundedRect(g, delX, py + 5f, 32f, 18f, 5f, 0x90EF4444);
            font.drawCenteredString(g, "✕", delX + 16f, py + 9.5f, 8.5f, 0xFFFFFFFF);

            py += 34f;
        }
    }

    private void renderSettingsPanel(GuiGraphics g, MetelFontRenderer font, Module mod, float x, float y, float w, float h, int mouseX, int mouseY, int accent) {
        Render2D.fillRoundedGradientVertical(g, x, y, w, h, 9f, 0xEA0A1324, 0xEA0E1B33);
        Render2D.drawRoundedOutline(g, x, y, w, h, 9f, 1f, Render2D.withAlpha(accent, 130));

        font.drawStringWithShadow(g, font.trimToWidth(mod.getName(), w - 36f, 10.5f), x + 10f, y + 10f, 10.5f, 0xFFF0F9FF);
        font.drawString(g, "Настройки", x + 10f, y + 23f, 7.5f, Render2D.withAlpha(accent, 200));

        boolean closeHov = Render2D.isHovered(mouseX, mouseY, x + w - 24f, y + 9f, 15f, 15f);
        Render2D.fillRoundedRect(g, x + w - 24f, y + 9f, 15f, 15f, 4f, closeHov ? 0x80BAE6FD : 0x35BAE6FD);
        font.drawCenteredString(g, "✕", x + w - 16.5f, y + 12f, 8f, 0xFFE0F2FE);

        float sy = y + 40f;
        if (mod.getSettings().isEmpty()) {
            font.drawString(g, "Нет параметров", x + 10f, sy, 8.5f, 0xFF64748B);
            return;
        }

        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.BooleanSetting bs) {
                font.drawString(g, s.getName(), x + 10f, sy + 3f, 8.8f, 0xFFE0F2FE);
                float swW = 24f, swH = 12f;
                float swX = x + w - swW - 10f;
                Render2D.fillRoundedRect(g, swX, sy + 2f, swW, swH, 6f, bs.getValue() ? accent : 0xFF1E293B);
                float knobX = bs.getValue() ? swX + swW - swH + 1.5f : swX + 1.5f;
                Render2D.drawCircle(g, knobX + 4.5f, sy + 8f, 4.5f, 0xFFFFFFFF);
                sy += 24f;
            } else if (s instanceof Setting.SliderSetting ss) {
                String valStr = ss.getStep() >= 1.0
                        ? String.format(Locale.ROOT, "%.0f", ss.getValue())
                        : String.format(Locale.ROOT, "%.2f", ss.getValue());
                font.drawString(g, s.getName(), x + 10f, sy, 8.8f, 0xFFE0F2FE);
                float valW = font.getWidth(valStr, 8.5f);
                font.drawString(g, valStr, x + w - 10f - valW, sy, 8.5f, accent);

                float trackX = x + 10f;
                float trackY = sy + 13f;
                float trackW = w - 20f;
                float norm = (float) ((ss.getValue() - ss.getMin()) / (ss.getMax() - ss.getMin()));

                Render2D.fillRoundedRect(g, trackX, trackY, trackW, 4f, 2f, 0xFF1E293B);
                Render2D.fillRoundedRect(g, trackX, trackY, Math.max(4f, trackW * norm), 4f, 2f, accent);
                Render2D.drawCircle(g, trackX + trackW * norm, trackY + 2f, 4f, 0xFFFFFFFF);
                sy += 28f;
            } else if (s instanceof Setting.ModeSetting ms) {
                font.drawString(g, s.getName(), x + 10f, sy, 8.8f, 0xFFE0F2FE);
                Render2D.fillRoundedRect(g, x + 10f, sy + 12f, w - 20f, 17f, 5f, 0xB0070D19);
                Render2D.drawRoundedOutline(g, x + 10f, sy + 12f, w - 20f, 17f, 5f, 1f, Render2D.withAlpha(accent, 90));
                font.drawCenteredString(g, ms.getValue(), x + w * 0.5f, sy + 16f, 8.5f, 0xFFE0F2FE);
                sy += 36f;
            } else if (s instanceof Setting.ColorSetting cs) {
                font.drawString(g, s.getName(), x + 10f, sy, 8.8f, 0xFFE0F2FE);
                int[] palette = Setting.ColorSetting.getPalette();
                float swSize = 15f;
                float sx = x + 10f;
                for (int c : palette) {
                    boolean active = cs.getValue() == c;
                    Render2D.fillRoundedRect(g, sx, sy + 13f, swSize, swSize, 4f, c);
                    if (active) {
                        Render2D.drawRoundedOutline(g, sx - 1f, sy + 12f, swSize + 2f, swSize + 2f, 5f, 1.2f, 0xFFFFFFFF);
                    }
                    sx += swSize + 5f;
                }
                sy += 36f;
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
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();

        float wx = getWinX();
        float wy = getWinY();

        if (settingsSlideAnim > 0.7f && selectedModule != null) {
            float panelX = wx + WIN_W - 8f - SETTINGS_W * settingsSlideAnim;
            float panelY = wy + 8f;
            float panelH = WIN_H - 16f;
            if (Render2D.isHovered(mouseX, mouseY, panelX, panelY, SETTINGS_W, panelH)) {
                if (Render2D.isHovered(mouseX, mouseY, panelX + SETTINGS_W - 24f, panelY + 9f, 15f, 15f)) {
                    selectedModule = null;
                    return true;
                }
                handleSettingsClick(selectedModule, panelX, panelY, SETTINGS_W, mouseX, mouseY);
                return true;
            }
        }

        float catY = wy + 48f;
        for (Category cat : Category.values()) {
            if (Render2D.isHovered(mouseX, mouseY, wx + 11f, catY, SIDEBAR_W - 16f, 24f)) {
                activeCategory = cat;
                scrollOffset = 0f;
                if (cat == Category.PROFILES) {
                    selectedModule = null;
                }
                return true;
            }
            catY += 28f;
        }

        float contentX = wx + SIDEBAR_W + 8f;
        float slideW = SETTINGS_W * settingsSlideAnim;
        float contentW = WIN_W - SIDEBAR_W - 16f - (slideW > 2f ? slideW + 6f : 0f);

        searchFocused = Render2D.isHovered(mouseX, mouseY, contentX, wy + 8f, contentW, 21f);

        float bodyY = wy + 36f;
        if (activeCategory == Category.PROFILES) {
            profileInputFocused = Render2D.isHovered(mouseX, mouseY, contentX + 8f, bodyY + 10f, contentW - 94f, 18f);

            float saveBtnX = contentX + contentW - 78f;
            if (Render2D.isHovered(mouseX, mouseY, saveBtnX, bodyY + 10f, 70f, 18f)) {
                ModuleConfig.saveProfile(newProfileName);
                return true;
            }

            List<String> profiles = ModuleConfig.listProfiles();
            float py = bodyY + 46f;
            for (String name : profiles) {
                float loadX = contentX + contentW - 108f;
                if (Render2D.isHovered(mouseX, mouseY, loadX, py + 5f, 62f, 18f)) {
                    ModuleConfig.loadProfile(name);
                    return true;
                }
                float delX = contentX + contentW - 40f;
                if (Render2D.isHovered(mouseX, mouseY, delX, py + 5f, 32f, 18f)) {
                    ModuleConfig.deleteProfile(name);
                    return true;
                }
                py += 34f;
            }
            return true;
        } else {
            profileInputFocused = false;
        }

        List<Module> list = getFilteredModules();
        int cols = contentW > 240f ? 2 : 1;
        float gap = 6f;
        float cardW = (contentW - gap * (cols - 1)) / cols;
        float cardH = 48f;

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
        float sy = y + 40f;
        for (Setting<?> s : mod.getSettings()) {
            if (s instanceof Setting.BooleanSetting bs) {
                if (Render2D.isHovered(mouseX, mouseY, x + 8f, sy, w - 16f, 22f)) {
                    bs.toggle();
                    ModuleConfig.saveDefault();
                    return;
                }
                sy += 24f;
            } else if (s instanceof Setting.SliderSetting ss) {
                float trackX = x + 10f;
                float trackW = w - 20f;
                if (Render2D.isHovered(mouseX, mouseY, trackX - 4f, sy + 8f, trackW + 8f, 16f)) {
                    draggingSlider = ss;
                    sliderTrackX = trackX;
                    sliderTrackW = trackW;
                    updateSlider(mouseX);
                    return;
                }
                sy += 28f;
            } else if (s instanceof Setting.ModeSetting ms) {
                if (Render2D.isHovered(mouseX, mouseY, x + 10f, sy + 12f, w - 20f, 17f)) {
                    ms.cycle();
                    ModuleConfig.saveDefault();
                    return;
                }
                sy += 36f;
            } else if (s instanceof Setting.ColorSetting cs) {
                int[] palette = Setting.ColorSetting.getPalette();
                float sx = x + 10f;
                for (int c : palette) {
                    if (Render2D.isHovered(mouseX, mouseY, sx, sy + 13f, 15f, 15f)) {
                        cs.setValue(c);
                        ModuleConfig.saveDefault();
                        return;
                    }
                    sx += 20f;
                }
                sy += 36f;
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
        scrollOffset = Math.max(0f, scrollOffset - (float) verticalAmount * 16f);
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
