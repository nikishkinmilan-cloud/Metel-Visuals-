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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Metel Visuals ClickGUI matching the 2-column card layout:
 * Slim left navigation sidebar (Visuals, HUD, Effects, Misc, Профили),
 * Search bar, 2-column module cards with cyan toggle pills,
 * expandable settings drawer on RMB / chevron click (with keybind & preview trigger).
 */
public class ClickGuiScreen extends Screen {
    private static final Identifier METEL_LOGO = Identifier.fromNamespaceAndPath("metel", "textures/gui/metel_logo.png");
    private static final int BG_WIN = 0xE20A1322;
    private static final int BG_SIDEBAR = 0xF208101E;
    private static final int BG_CARD = 0xD9101E33;
    private static final int BG_CARD_HOVER = 0xEA152742;
    private static final int BG_DRAWER = 0xF00C1829;
    private static final int BORDER = 0x337DD3FC;
    private static final int ACCENT = 0xFF38BDF8;
    private static final int ACCENT_DARK = 0xFF0EA5E9;
    private static final int TEXT_MAIN = 0xFFF0F9FF;
    private static final int TEXT_MUTED = 0xFF94A3B8;

    private Category activeCategory = Category.VISUALS;
    private Module expandedModule = null;
    private Module bindingModule = null;
    private Setting.SliderSetting draggingSlider = null;
    private float dragSliderX = 0f;
    private float dragSliderW = 1f;

    private String searchQuery = "";
    private boolean searchFocused = false;
    private float scrollY = 0f;
    private float maxScroll = 0f;
    private float openAnim = 0f;
    private long lastFrameNs = 0L;

    public ClickGuiScreen() {
        super(Component.literal("Metel Visuals"));
    }

    @Override
    protected void init() {
        super.init();
        openAnim = 0.1f;
        lastFrameNs = System.nanoTime();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        ModuleConfig.saveDefault();
        super.onClose();
    }

    private float getGuiScale() {
        return (float) Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
    }

    private float[] getWindowRect(float pw, float ph) {
        float w = Math.min(900f, pw * 0.84f);
        float h = Math.min(510f, ph * 0.74f);
        float x = (pw - w) * 0.5f;
        float y = (ph - h - 54f) * 0.5f;
        return new float[]{x, y, w, h};
    }

    private float[] getDockRect(float pw, float wy, float wh) {
        float tabW = 104f;
        float pad = 10f;
        int count = Category.MENU_TABS.length;
        float dw = count * tabW + (count - 1) * 6f + pad * 2f;
        float dh = 46f;
        float dx = (pw - dw) * 0.5f;
        float dy = wy + wh + 14f;
        return new float[]{dx, dy, dw, dh, tabW};
    }

    private List<Module> getFilteredModules() {
        String q = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<Module> list = new ArrayList<>();
        for (Module m : ModuleManager.get().getModules()) {
            if (!q.isEmpty()) {
                if (m.getName().toLowerCase(Locale.ROOT).contains(q)
                        || m.getDescription().toLowerCase(Locale.ROOT).contains(q)) {
                    list.add(m);
                }
            } else if (m.getCategory() == activeCategory) {
                list.add(m);
            }
        }
        return list;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float scale = getGuiScale();
        float pw = Minecraft.getInstance().getWindow().getWidth();
        float ph = Minecraft.getInstance().getWindow().getHeight();
        float mx = mouseX * scale;
        float my = mouseY * scale;

        long nowNs = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016f : Math.min(0.05f, (nowNs - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = nowNs;
        float step = Math.min(1f, 1f - (float) Math.exp(-dt * 14f));
        openAnim = Render2D.lerp(openAnim, 1f, step);

        VisualModules.GuiThemeSettings theme = ModuleManager.get().getModule(VisualModules.GuiThemeSettings.class);
        int bgDim = theme != null ? Math.round(theme.bgOpacity.getValue().floatValue() * 1.4f) : 100;

        g.pose().pushMatrix();
        g.pose().scale(1f / scale, 1f / scale);

        // Backdrop dim
        g.fill(0, 0, Math.round(pw), Math.round(ph), Render2D.withAlpha(0x020612, bgDim));

        float[] win = getWindowRect(pw, ph);
        float wx = win[0];
        float wy = win[1] + (1f - openAnim) * 18f;
        float ww = win[2];
        float wh = win[3];
        // Window ambient shadow & frosted body
        Render2D.drawSoftShadow(g, wx, wy, ww, wh, 16f, 6, 175);
        Render2D.fillRoundedRect(g, wx, wy, ww, wh, 16f, BG_WIN);
        Render2D.drawRoundedOutline(g, wx, wy, ww, wh, 16f, 1.3f, 0x4D7DD3FC);

        MetelFontRenderer mf = MetelFontRenderer.get();

        // Compact Top Header Bar (Logo + Category Title + User Badge + Search + Close)
        g.blit(RenderPipelines.GUI_TEXTURED, METEL_LOGO, Math.round(wx + 16f), Math.round(wy + 10f), 0f, 0f, 68, 41, 640, 387, 640, 387);
        float rx = wx + 22f;
        float rw = ww - 44f;
        mf.drawString(g, activeCategory.getDisplayName(), wx + 92f, wy + 15f, 18.5f, TEXT_MAIN);
        mf.drawString(g, activeCategory == Category.PROFILES
                ? "Сохранение и загрузка конфигов"
                : "ЛКМ — вкл/выкл • ПКМ — настройки", wx + 92f, wy + 36f, 11.5f, 0xFFB8CBE0);

        // User pill badge
        String nick = Minecraft.getInstance().getUser().getName();
        float ubW = mf.getWidth(nick, 11.5f) + 46f;
        float ubX = wx + ww - 36f - 12f - 196f - 12f - ubW;
        float ubY = wy + 18f;
        Render2D.fillRoundedRect(g, ubX, ubY, ubW, 28f, 14f, 0xAA0E1A2E);
        Render2D.drawRoundedOutline(g, ubX, ubY, ubW, 28f, 14f, 1f, 0x337DD3FC);
        Render2D.fillRoundedRect(g, ubX + 5f, ubY + 4f, 20f, 20f, 10f, 0xFF0EA5E9);
        mf.drawCenteredString(g, nick.isEmpty() ? "M" : nick.substring(0, 1).toUpperCase(), ubX + 15f, ubY + 8.5f, 10.5f, 0xFFFFFFFF);
        mf.drawString(g, nick, ubX + 31f, ubY + 8.5f, 11.5f, 0xFFE0F2FE);

        // Search Bar
        float sbW = 196f;
        float sbX = wx + ww - 36f - 12f - sbW;
        float sbY = wy + 18f;
        Render2D.fillRoundedRect(g, sbX, sbY, sbW, 28f, 14f, 0xBB0A1322);
        Render2D.drawRoundedOutline(g, sbX, sbY, sbW, 28f, 14f, 1f, searchFocused ? ACCENT : BORDER);
        String searchDisp = searchQuery.isEmpty() && !searchFocused ? "Поиск..." : searchQuery + (searchFocused ? "|" : "");
        mf.drawString(g, searchDisp, sbX + 12f, sbY + 8f, 12f, searchQuery.isEmpty() ? 0xFFB8CBE0 : TEXT_MAIN);

        // Close button top-right
        float cx = wx + ww - 38f;
        float cy = wy + 18f;
        boolean closeHover = mx >= cx && mx <= cx + 28f && my >= cy && my <= cy + 28f;
        Render2D.fillRoundedRect(g, cx, cy, 28f, 28f, 14f, closeHover ? 0xCCF43F5E : 0x66162844);
        mf.drawCenteredString(g, "×", cx + 14f, cy + 6.5f, 15f, 0xFFFFFFFF);

        // Subtle divider line below header
        g.fill(Math.round(rx), Math.round(wy + 58f), Math.round(rx + rw), Math.round(wy + 59f), 0x227DD3FC);

        // Content area (full spacious width)
        float contentY = wy + 68f;
        float contentH = wh - 80f;
        g.enableScissor(Math.round(rx - 4), Math.round(contentY), Math.round(rx + rw + 4), Math.round(contentY + contentH));

        if (activeCategory == Category.PROFILES) {
            renderProfilesTab(g, mf, rx, contentY, rw, mx, my);
        } else {
            renderModulesGrid(g, mf, rx, contentY, rw, contentH, mx, my, step);
        }

        g.disableScissor();

        // Pulse-style floating bottom-centered category dock
        float[] dock = getDockRect(pw, wy, wh);
        float dx = dock[0], dy = dock[1], dw = dock[2], dh = dock[3], tabW = dock[4];
        Render2D.drawSoftShadow(g, dx, dy, dw, dh, 23f, 5, 165);
        Render2D.fillRoundedRect(g, dx, dy, dw, dh, 23f, 0xE6081120);
        Render2D.drawRoundedOutline(g, dx, dy, dw, dh, 23f, 1.2f, 0x4D7DD3FC);

        float tx = dx + 10f;
        for (Category cat : Category.MENU_TABS) {
            boolean active = (cat == activeCategory);
            boolean hover = mx >= tx && mx <= tx + tabW && my >= dy + 6f && my <= dy + dh - 6f;
            if (active) {
                Render2D.drawGlow(g, tx + tabW * 0.5f, dy + dh * 0.5f, 34f, 0x4038BDF8);
                Render2D.fillRoundedRect(g, tx, dy + 6f, tabW, dh - 12f, 17f, 0xCC0EA5E9);
                Render2D.drawRoundedOutline(g, tx, dy + 6f, tabW, dh - 12f, 17f, 1f, 0x99BAE6FD);
            } else if (hover) {
                Render2D.fillRoundedRect(g, tx, dy + 6f, tabW, dh - 12f, 17f, 0x2A38BDF8);
            }
            mf.drawCenteredString(g, cat.getIcon() + " " + cat.getDisplayName(),
                    tx + tabW * 0.5f, dy + 17f, 12f, active ? 0xFFFFFFFF : TEXT_MUTED);
            tx += tabW + 6f;
        }

        // Handle slider drag
        if (draggingSlider != null) {
            double norm = Math.max(0.0, Math.min(1.0, (mx - dragSliderX) / Math.max(1f, dragSliderW)));
            double val = draggingSlider.getMin() + norm * (draggingSlider.getMax() - draggingSlider.getMin());
            draggingSlider.setValue(val);
        }

        g.pose().popMatrix();
    }

    private void renderModulesGrid(GuiGraphics g, MetelFontRenderer mf, float rx, float contentY, float rw, float contentH, float mx, float my, float step) {
        List<Module> modules = getFilteredModules();
        float gap = 12f;
        float cardW = (rw - gap) * 0.5f;
        float cardH = 42f;
        float yCursor = contentY - scrollY;

        int i = 0;
        while (i < modules.size()) {
            Module left = modules.get(i);
            Module right = (i + 1 < modules.size()) ? modules.get(i + 1) : null;

            drawModuleCard(g, mf, left, rx, yCursor, cardW, cardH, mx, my, step);
            if (right != null) {
                drawModuleCard(g, mf, right, rx + cardW + gap, yCursor, cardW, cardH, mx, my, step);
            }
            yCursor += cardH + 8f;

            // Draw expanded settings drawer across full width right below this row
            if (expandedModule != null && (expandedModule == left || expandedModule == right)) {
                float drawerH = computeDrawerHeight(expandedModule);
                drawSettingsDrawer(g, mf, expandedModule, rx, yCursor, rw, drawerH, mx, my);
                yCursor += drawerH + 12f;
            }
            i += 2;
        }

        float totalH = (yCursor + scrollY) - contentY;
        maxScroll = Math.max(0f, totalH - contentH);
        scrollY = Math.max(0f, Math.min(scrollY, maxScroll));
    }

    private void drawModuleCard(GuiGraphics g, MetelFontRenderer mf, Module m, float x, float y, float w, float h, float mx, float my, float step) {
        boolean hover = mx >= x && mx <= x + w && my >= y && my <= y + h;
        m.stepAnimations(hover, step);
        boolean exp = (expandedModule == m);

        Render2D.fillRoundedRect(g, x, y, w, h, 10f, hover ? BG_CARD_HOVER : BG_CARD);
        Render2D.drawRoundedOutline(g, x, y, w, h, 10f, 1f, exp ? ACCENT : (m.isEnabled() ? 0x4438BDF8 : 0x227DD3FC));

        if (m.isEnabled()) {
            Render2D.fillRoundedRect(g, x + 5f, y + 11f, 2.5f, h - 22f, 1.5f, ACCENT);
        }

        mf.drawString(g, m.getIcon() + "  " + m.getName(), x + 14f, y + 14f, 13f, m.isEnabled() ? 0xFFFFFFFF : 0xFFCBD5E1);

        // Chevron button for settings
        float chevX = x + w - 70f;
        mf.drawCenteredString(g, exp ? "▲" : "▼", chevX, y + 14.5f, 10.5f, exp ? ACCENT : 0xFFA4B8CF);

        // Toggle pill
        float swW = 38f;
        float swH = 20f;
        float swX = x + w - swW - 14f;
        float swY = y + (h - swH) * 0.5f;
        int pillBg = Render2D.lerpColor(0xFF1F2E46, ACCENT_DARK, m.getToggleAnim());
        if (m.getToggleAnim() > 0.05f) {
            Render2D.drawGlow(g, swX + swW * 0.5f, swY + swH * 0.5f, 22f, Render2D.withAlpha(0x38BDF8, Math.round(70 * m.getToggleAnim())));
        }
        Render2D.fillRoundedRect(g, swX, swY, swW, swH, 10f, pillBg);
        float knobX = swX + 3f + m.getToggleAnim() * (swW - 20f);
        Render2D.fillRoundedRect(g, knobX, swY + 3f, 14f, 14f, 7f, 0xFFFFFFFF);
    }

    private float computeDrawerHeight(Module m) {
        int rows = m.getSettings().size() + 1; // +1 for keybind row
        if (m instanceof VisualModules.KillEffect) rows += 1; // +1 for "Показать эффект"
        return 36f + rows * 28f;
    }

    private void drawSettingsDrawer(GuiGraphics g, MetelFontRenderer mf, Module m, float x, float y, float w, float h, float mx, float my) {
        Render2D.fillRoundedRect(g, x, y, w, h, 10f, BG_DRAWER);
        Render2D.drawRoundedOutline(g, x, y, w, h, 10f, 1f, 0x5538BDF8);
        mf.drawString(g, "Настройки: " + m.getName(), x + 14f, y + 10f, 12f, 0xFF7DD3FC);

        float sy = y + 32f;
        for (Setting<?> s : m.getSettings()) {
            mf.drawString(g, s.getName(), x + 16f, sy + 5f, 11.5f, TEXT_MAIN);

            float rightX = x + w - 210f;
            float rightW = 194f;
            if (s instanceof Setting.BooleanSetting bs) {
                float tw = 34f;
                float tx = x + w - tw - 16f;
                Render2D.fillRoundedRect(g, tx, sy + 2f, tw, 18f, 9f, bs.getValue() ? ACCENT_DARK : 0xFF1E2D45);
                float kx = bs.getValue() ? tx + tw - 15f : tx + 3f;
                Render2D.fillRoundedRect(g, kx, sy + 5f, 12f, 12f, 6f, 0xFFFFFFFF);
            } else if (s instanceof Setting.ModeSetting ms) {
                Render2D.fillRoundedRect(g, rightX, sy + 1f, rightW, 20f, 6f, 0xFF162740);
                Render2D.drawRoundedOutline(g, rightX, sy + 1f, rightW, 20f, 6f, 1f, 0x4438BDF8);
                mf.drawCenteredString(g, "<  " + ms.getValue() + "  >", rightX + rightW * 0.5f, sy + 5.5f, 10.5f, 0xFFE0F2FE);
            } else if (s instanceof Setting.SliderSetting ss) {
                double norm = (ss.getValue() - ss.getMin()) / Math.max(0.0001, ss.getMax() - ss.getMin());
                float barW = rightW - 52f;
                float barY = sy + 9f;
                Render2D.fillRoundedRect(g, rightX, barY, barW, 5f, 2.5f, 0xFF1E2F49);
                Render2D.fillRoundedRect(g, rightX, barY, (float) (barW * norm), 5f, 2.5f, ACCENT);
                float kx = rightX + (float) (barW * norm) - 5f;
                Render2D.fillRoundedRect(g, kx, barY - 3.5f, 12f, 12f, 6f, 0xFFFFFFFF);
                String valStr = String.format(Locale.ROOT, ss.getStep() >= 1.0 ? "%.0f" : "%.2f", ss.getValue());
                mf.drawString(g, valStr, rightX + barW + 8f, sy + 5f, 10.5f, 0xFF7DD3FC);
            } else if (s instanceof Setting.ColorSetting cs) {
                int[] pal = Setting.ColorSetting.getPalette();
                float sx = rightX;
                for (int c : pal) {
                    boolean sel = cs.getValue() == c;
                    Render2D.fillRoundedRect(g, sx, sy + 4f, 13f, 13f, 4f, c);
                    if (sel) Render2D.drawRoundedOutline(g, sx - 1.5f, sy + 2.5f, 16f, 16f, 4f, 1.2f, 0xFFFFFFFF);
                    sx += 16f;
                }
            }
            sy += 28f;
        }

        // Keybind row
        mf.drawString(g, "Бинд (клавиша)", x + 16f, sy + 5f, 11.5f, TEXT_MUTED);
        float bx = x + w - 160f;
        String bindTxt = (bindingModule == m) ? "Нажмите клавишу..."
                : (m.getKeyBind() > 0 ? keyName(m.getKeyBind()) : "Нет");
        Render2D.fillRoundedRect(g, bx, sy + 1f, 144f, 20f, 6f, bindingModule == m ? ACCENT_DARK : 0xFF162740);
        mf.drawCenteredString(g, bindTxt, bx + 72f, sy + 5.5f, 10.5f, 0xFFFFFFFF);
        sy += 28f;

        // "Показать эффект" button for KillEffects
        if (m instanceof VisualModules.KillEffect) {
            float px = x + 16f;
            float pw = 180f;
            boolean ph = mx >= px && mx <= px + pw && my >= sy && my <= sy + 22f;
            Render2D.fillRoundedRect(g, px, sy, pw, 22f, 6f, ph ? ACCENT : ACCENT_DARK);
            mf.drawCenteredString(g, "★ Показать эффект", px + pw * 0.5f, sy + 5.5f, 11f, 0xFFFFFFFF);
        }
    }

    private void renderProfilesTab(GuiGraphics g, MetelFontRenderer mf, float rx, float y, float rw, float mx, float my) {
        // Save current button
        Render2D.fillRoundedRect(g, rx, y, 220f, 34f, 8f, ACCENT_DARK);
        mf.drawCenteredString(g, "+ Сохранить текущий профиль", rx + 110f, y + 11f, 12f, 0xFFFFFFFF);
        y += 46f;

        List<String> profiles = ModuleConfig.listProfiles();
        for (String name : profiles) {
            Render2D.fillRoundedRect(g, rx, y, rw, 40f, 9f, BG_CARD);
            Render2D.drawRoundedOutline(g, rx, y, rw, 40f, 9f, 1f, BORDER);
            mf.drawString(g, "★  " + name, rx + 14f, y + 13f, 13f, TEXT_MAIN);

            float loadX = rx + rw - 178f;
            Render2D.fillRoundedRect(g, loadX, y + 8f, 84f, 24f, 6f, ACCENT_DARK);
            mf.drawCenteredString(g, "Загрузить", loadX + 42f, y + 14.5f, 11f, 0xFFFFFFFF);

            float delX = rx + rw - 86f;
            Render2D.fillRoundedRect(g, delX, y + 8f, 74f, 24f, 6f, 0x66EF4444);
            mf.drawCenteredString(g, "Удалить", delX + 37f, y + 14.5f, 11f, 0xFFFCA5A5);
            y += 48f;
        }
    }

    private String keyName(int key) {
        String n = GLFW.glfwGetKeyName(key, 0);
        if (n != null && !n.isEmpty()) return n.toUpperCase(Locale.ROOT);
        return "KEY " + key;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float scale = getGuiScale();
        float pw = Minecraft.getInstance().getWindow().getWidth();
        float ph = Minecraft.getInstance().getWindow().getHeight();
        float mx = (float) event.x() * scale;
        float my = (float) event.y() * scale;
        int btn = event.button();

        float[] win = getWindowRect(pw, ph);
        float wx = win[0];
        float wy = win[1];
        float ww = win[2];
        float wh = win[3];
        // Close button
        float cx = wx + ww - 38f;
        float cy = wy + 18f;
        if (mx >= cx && mx <= cx + 28f && my >= cy && my <= cy + 28f) {
            onClose();
            return true;
        }

        // Bottom dock category clicks
        float[] dock = getDockRect(pw, wy, wh);
        float dx = dock[0], dy = dock[1], dh = dock[3], tabW = dock[4];
        float tx = dx + 10f;
        for (Category cat : Category.MENU_TABS) {
            if (mx >= tx && mx <= tx + tabW && my >= dy + 6f && my <= dy + dh - 6f) {
                activeCategory = cat;
                expandedModule = null;
                bindingModule = null;
                scrollY = 0f;
                return true;
            }
            tx += tabW + 6f;
        }

        // Search box focus
        float rx = wx + 22f;
        float rw = ww - 44f;
        float sbW = 196f;
        float sbX = wx + ww - 36f - 12f - sbW;
        float sbY = wy + 18f;
        searchFocused = (mx >= sbX && mx <= sbX + sbW && my >= sbY && my <= sbY + 28f);

        float contentY = wy + 68f;
        if (activeCategory == Category.PROFILES) {
            float py = contentY;
            if (mx >= rx && mx <= rx + 220f && my >= py && my <= py + 34f) {
                String pname = "Config_" + (ModuleConfig.listProfiles().size() + 1);
                ModuleConfig.saveProfile(pname);
                NotificationManager.push("Профиль сохранён: " + pname, true);
                return true;
            }
            py += 46f;
            for (String name : ModuleConfig.listProfiles()) {
                float loadX = rx + rw - 178f;
                float delX = rx + rw - 86f;
                if (mx >= loadX && mx <= loadX + 84f && my >= py + 8f && my <= py + 32f) {
                    ModuleConfig.loadProfile(name);
                    NotificationManager.push("Загружен: " + name, true);
                    return true;
                }
                if (mx >= delX && mx <= delX + 74f && my >= py + 8f && my <= py + 32f) {
                    ModuleConfig.deleteProfile(name);
                    return true;
                }
                py += 48f;
            }
            return true;
        }

        // Module grid clicks
        List<Module> modules = getFilteredModules();
        float gap = 12f;
        float cardW = (rw - gap) * 0.5f;
        float cardH = 42f;
        float yCursor = contentY - scrollY;

        int i = 0;
        while (i < modules.size()) {
            Module left = modules.get(i);
            Module right = (i + 1 < modules.size()) ? modules.get(i + 1) : null;

            if (handleCardClick(left, rx, yCursor, cardW, cardH, mx, my, btn)) return true;
            if (right != null && handleCardClick(right, rx + cardW + gap, yCursor, cardW, cardH, mx, my, btn)) return true;

            yCursor += cardH + 8f;
            if (expandedModule != null && (expandedModule == left || expandedModule == right)) {
                float drawerH = computeDrawerHeight(expandedModule);
                if (handleDrawerClick(expandedModule, rx, yCursor, rw, mx, my, btn)) return true;
                yCursor += drawerH + 12f;
            }
            i += 2;
        }

        return super.mouseClicked(event, doubleClick);
    }

    private boolean handleCardClick(Module m, float x, float y, float w, float h, float mx, float my, int btn) {
        if (mx < x || mx > x + w || my < y || my > y + h) return false;
        float chevX = x + w - 82f;
        float swX = x + w - 58f;
        if (btn == 1 || (mx >= chevX && mx < swX)) {
            expandedModule = (expandedModule == m) ? null : m;
            bindingModule = null;
        } else {
            m.toggle();
            ModuleConfig.saveDefault();
        }
        return true;
    }

    private boolean handleDrawerClick(Module m, float x, float y, float w, float mx, float my, int btn) {
        float sy = y + 32f;
        float rightX = x + w - 210f;
        float rightW = 194f;

        for (Setting<?> s : m.getSettings()) {
            if (my >= sy && my <= sy + 24f) {
                if (s instanceof Setting.BooleanSetting bs) {
                    bs.toggle();
                    ModuleConfig.saveDefault();
                    return true;
                } else if (s instanceof Setting.ModeSetting ms && mx >= rightX && mx <= rightX + rightW) {
                    if (btn == 1) ms.cycleBackward();
                    else ms.cycle();
                    ModuleConfig.saveDefault();
                    return true;
                } else if (s instanceof Setting.SliderSetting ss) {
                    float barW = rightW - 52f;
                    if (mx >= rightX - 6f && mx <= rightX + barW + 6f) {
                        draggingSlider = ss;
                        dragSliderX = rightX;
                        dragSliderW = barW;
                        double norm = Math.max(0.0, Math.min(1.0, (mx - rightX) / barW));
                        ss.setValue(ss.getMin() + norm * (ss.getMax() - ss.getMin()));
                        return true;
                    }
                } else if (s instanceof Setting.ColorSetting cs) {
                    int[] pal = Setting.ColorSetting.getPalette();
                    float sx = rightX;
                    for (int c : pal) {
                        if (mx >= sx && mx <= sx + 15f) {
                            cs.setValue(c);
                            ModuleConfig.saveDefault();
                            return true;
                        }
                        sx += 16f;
                    }
                }
            }
            sy += 28f;
        }

        // Keybind click
        float bx = x + w - 160f;
        if (mx >= bx && mx <= bx + 144f && my >= sy && my <= sy + 22f) {
            if (btn == 1) {
                m.setKeyBind(-1);
                bindingModule = null;
                ModuleConfig.saveDefault();
            } else {
                bindingModule = (bindingModule == m) ? null : m;
            }
            return true;
        }
        sy += 28f;

        // KillEffect preview trigger
        if (m instanceof VisualModules.KillEffect) {
            float px = x + 16f;
            if (mx >= px && mx <= px + 180f && my >= sy && my <= sy + 22f) {
                WorldVisualsRenderer.triggerShahedDemo();
                NotificationManager.push("Показ эффекта убийства", true);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider != null) {
            draggingSlider = null;
            ModuleConfig.saveDefault();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scrollY = Math.max(0f, Math.min(maxScroll, scrollY - (float) (verticalAmount * 28.0)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (bindingModule != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) {
                bindingModule.setKeyBind(-1);
            } else {
                bindingModule.setKeyBind(key);
            }
            bindingModule = null;
            ModuleConfig.saveDefault();
            return true;
        }
        if (searchFocused && key == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
            searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (searchFocused && event.codepoint() >= 32) {
            searchQuery += Character.toString(event.codepoint());
            scrollY = 0f;
            return true;
        }
        return super.charTyped(event);
    }
}
