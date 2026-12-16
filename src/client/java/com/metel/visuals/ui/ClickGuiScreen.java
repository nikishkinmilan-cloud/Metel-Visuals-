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
import java.util.Map;

/**
 * Winter purple Metel Visuals ClickGUI with 2-column visual cards,
 * module settings inspector, and live Wardrobe ("Примерочная").
 */
public class ClickGuiScreen extends Screen {
    private static final float MAX_WIN_W = 1120f;
    private static final float MAX_WIN_H = 640f;
    private static final float SIDEBAR_W = 176f;
    private static final float RIGHT_W = 268f;

    private static final String[] NAV_LABELS = {
            "Визуалы", "HUD", "Эффекты", "Интерфейс", "Профили", "Настройки"
    };

    private static final String[] WARDROBE_NAMES = {
            "Metel Violet", "Frost Hoodie", "Royal Crown", "Ice Ninja", "Crimson Night"
    };
    private static final int[] WARDROBE_HOODIE = {
            0xFF0E0B1D, 0xFFF1F5F9, 0xFF14111C, 0xFF14223B, 0xFF1C1018
    };
    private static final int[] WARDROBE_ACCENT = {
            0xFF0EA5E9, 0xFF38BDF8, 0xFFFACC15, 0xFF6366F1, 0xFFEF4444
    };
    private static final int[] WARDROBE_EYES = {
            0xFF38BDF8, 0xFF38BDF8, 0xFF7DD3FC, 0xFF60A5FA, 0xFFEF4444
    };

    private static int appliedWardrobeIdx = 0;
    private int previewWardrobeIdx = appliedWardrobeIdx;
    private long appliedToastUntilMs = 0L;

    private int activeNavIdx = 0; // 0=Визуалы, 1=HUD, 2=Эффекты, 3=Интерфейс, 4=Профили, 5=Настройки
    private boolean rightShowsSettings = false;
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
    private float frameDeltaStep = 0.25f;
    private String newProfileName = "WinterPvP";
    private boolean profileInputFocused = false;

    private final Map<Setting.BooleanSetting, Float> boolAnims = new IdentityHashMap<>();
    private Setting.SliderSetting draggingSlider = null;
    private float sliderTrackX = 0f;
    private float sliderTrackW = 0f;

    public ClickGuiScreen() {
        super(Component.literal("Metel Visuals"));
    }

    public static int getAppliedWardrobeIdx() {
        return appliedWardrobeIdx;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        openAnim = 0.08f;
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
        return Math.min(avail, Math.min(MAX_WIN_W, Math.max(900f, getPhysW() * 0.74f)));
    }

    private float getWinH() {
        float avail = Math.max(440f, getPhysH() - 40f);
        return Math.min(avail, Math.min(MAX_WIN_H, Math.max(540f, getPhysH() * 0.74f)));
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
            // Визуалы: show TargetEsp and all non-theme modules
            for (Module m : all) {
                if (!(m instanceof VisualModules.GuiThemeSettings)) {
                    out.add(m);
                }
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
            frameDeltaStep = (float) Math.min(0.85, 1.0 - Math.exp(-15.0 * dtSec));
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
        g.fill(0, 0, physW, physH, Render2D.withAlpha(0x060412, Math.round(165 * openAnim)));

        float wx = getWinX();
        float wy = getWinY();
        float winW = getWinW();
        float winH = getWinH();

        // Outer purple glow & window shell
        Render2D.drawSoftShadow(g, wx, wy, winW, winH, 20f, 8, Math.round(130 * openAnim));
        Render2D.fillRoundedGradientVertical(g, wx, wy, winW, winH, 20f,
                Render2D.withAlpha(0x0B1528, Math.round(244 * openAnim)),
                Render2D.withAlpha(0x060C1A, Math.round(248 * openAnim)));
        Render2D.drawRoundedOutline(g, wx, wy, winW, winH, 20f, 1.5f,
                Render2D.withAlpha(0x38BDF8, Math.round(135 * openAnim)));

        // Subtle falling snow inside window
        g.enableScissor(Math.round(wx), Math.round(wy), Math.round(wx + winW), Math.round(wy + winH));
        Render2D.renderSnowfall(g, physW, physH, 24, 0.32f * openAnim);
        g.disableScissor();

        MetelFontRenderer font = MetelFontRenderer.get();

        // Top-right window buttons (- and x)
        float closeX = wx + winW - 36f;
        float minX = closeX - 28f;
        float ctrlY = wy + 16f;
        boolean minHov = Render2D.isHovered(pmx, pmy, minX, ctrlY, 22f, 22f);
        boolean closeHov = Render2D.isHovered(pmx, pmy, closeX, ctrlY, 22f, 22f);
        Render2D.fillRoundedRect(g, minX, ctrlY, 22f, 22f, 11f, minHov ? 0x5538BDF8 : 0x3322194A);
        Render2D.fillRoundedRect(g, closeX, ctrlY, 22f, 22f, 11f, closeHov ? 0xCCEF4444 : 0x3322194A);
        font.drawCenteredString(g, "—", minX + 11f, ctrlY + 4f, 13.3f, 0xFFE2E8F0);
        font.drawCenteredString(g, "✕", closeX + 11f, ctrlY + 4f, 13.3f, 0xFFE2E8F0);

        renderSidebar(g, font, wx, wy, winH, pmx, pmy);
        renderCenterPanel(g, font, wx, wy, winW, winH, pmx, pmy);
        renderRightPanel(g, font, wx, wy, winW, winH, pmx, pmy);

        g.pose().popMatrix();
    }

    private void renderSidebar(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winH, double pmx, double pmy) {
        // Sidebar glass background
        Render2D.fillRoundedRect(g, wx + 8f, wy + 8f, SIDEBAR_W - 12f, winH - 16f, 16f, 0x990A1324);
        Render2D.drawRoundedOutline(g, wx + 8f, wy + 8f, SIDEBAR_W - 12f, winH - 16f, 16f, 1f, 0x3338BDF8);

        // Brand logo
        float bx = wx + 22f;
        float by = wy + 22f;
        Render2D.fillRoundedRect(g, bx, by, 34f, 34f, 10f, 0x440EA5E9);
        Render2D.drawRoundedOutline(g, bx, by, 34f, 34f, 10f, 1f, 0x887DD3FC);
        font.drawCenteredString(g, "❄", bx + 17f, by + 6f, 17.9f, 0xFFE0F2FE);
        font.drawString(g, "Metel", bx + 42f, by + 2f, 15.6f, 0xFFF8FAFC, false);
        font.drawString(g, "Visuals", bx + 42f, by + 17f, 15.0f, 0xFF7DD3FC, false);

        // Nav items
        float navY = wy + 78f;
        float itemH = 38f;
        float itemGap = 6f;
        float targetPillY = navY + activeNavIdx * (itemH + itemGap);
        sidebarPillY = (sidebarPillY < 0f) ? targetPillY : Render2D.lerp(sidebarPillY, targetPillY, frameDeltaStep * 1.4f);

        Render2D.fillRoundedGradientVertical(g, wx + 18f, sidebarPillY, SIDEBAR_W - 32f, itemH, 11f, 0xEE0EA5E9, 0xCC1D4ED8);
        Render2D.drawRoundedOutline(g, wx + 18f, sidebarPillY, SIDEBAR_W - 32f, itemH, 11f, 1f, 0xAABAE6FD);

        String[] icons = {"◉", "◆", "✦", "▣", "★", "⚙"};
        for (int i = 0; i < NAV_LABELS.length; i++) {
            float iy = navY + i * (itemH + itemGap);
            boolean active = (i == activeNavIdx);
            boolean hov = Render2D.isHovered(pmx, pmy, wx + 18f, iy, SIDEBAR_W - 32f, itemH);
            if (!active && hov) {
                Render2D.fillRoundedRect(g, wx + 18f, iy, SIDEBAR_W - 32f, itemH, 11f, 0x2A38BDF8);
            }
            int col = active ? 0xFFFFFFFF : (hov ? 0xFFE0F2FE : 0xFF94A3B8);
            font.drawString(g, icons[i], wx + 29f, iy + 11f, 0.85f, col, false);
            font.drawString(g, NAV_LABELS[i], wx + 50f, iy + 11f, 0.86f, col, false);
        }

        // Bottom snowy mountain art inside sidebar
        float artY = wy + winH - 92f;
        Render2D.fillRoundedGradientVertical(g, wx + 12f, artY, SIDEBAR_W - 20f, 80f, 12f, 0x000A1428, 0xAA0E294B);
        font.drawCenteredString(g, "❄  ▲  ▲  ❄", wx + SIDEBAR_W * 0.5f, artY + 34f, 16.1f, 0x667DD3FC);
        font.drawCenteredString(g, "Зимний клиент 1.21.11", wx + SIDEBAR_W * 0.5f, artY + 56f, 11.1f, 0xAA94A3B8);
    }

    private void renderCenterPanel(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winW, float winH, double pmx, double pmy) {
        float cx = wx + SIDEBAR_W + 10f;
        float cw = winW - SIDEBAR_W - RIGHT_W - 24f;
        float cy = wy + 18f;

        font.drawString(g, NAV_LABELS[activeNavIdx], cx + 4f, cy + 4f, 21.8f, 0xFFF8FAFC, false);
        font.drawString(g, "ЛКМ — вкл/выкл  •  ПКМ или > — выбор стиля и настройки", cx + 4f, cy + 28f, 12.2f, 0xFF94A3B8, false);

        // Theme toggle pill at top-right of center
        float togX = cx + cw - 52f;
        float togY = cy + 10f;
        Render2D.fillRoundedRect(g, togX, togY, 44f, 22f, 11f, 0x660F1E38);
        Render2D.drawRoundedOutline(g, togX, togY, 44f, 22f, 11f, 1f, 0x8838BDF8);
        Render2D.drawCircle(g, togX + 12f, togY + 11f, 7f, 0xFFE0F2FE);

        float listY = cy + 54f;
        float listH = winH - 86f;

        if (activeNavIdx == 4) {
            renderProfilesTab(g, font, cx, listY, cw, listH, pmx, pmy);
            return;
        }

        List<Module> modules = getNavModules();
        g.enableScissor(Math.round(cx), Math.round(listY), Math.round(cx + cw), Math.round(listY + listH));

        int cols = 2;
        float gap = 12f;
        float cardW = (cw - gap) * 0.5f;
        float cardH = 74f;
        int rows = (modules.size() + 1) / 2;
        float totalH = rows * (cardH + gap);
        maxScroll = Math.max(0f, totalH - listH);
        targetScrollOffset = Math.max(0f, Math.min(maxScroll, targetScrollOffset));

        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            int col = i % cols;
            int row = i / cols;
            float mx = cx + col * (cardW + gap);
            float my = listY + row * (cardH + gap) - scrollOffset;

            if (my + cardH < listY || my > listY + listH) continue;

            boolean enabled = m.isEnabled();
            boolean selected = (m == selectedModule && rightShowsSettings);
            boolean hov = Render2D.isHovered(pmx, pmy, mx, my, cardW, cardH);

            int bgTop = enabled ? 0xCC0F274A : (hov ? 0xBB0D1D38 : 0xAA0A162C);
            int bgBot = enabled ? 0xCC091832 : 0xAA071020;
            Render2D.fillRoundedGradientVertical(g, mx, my, cardW, cardH, 14f, bgTop, bgBot);
            int borderCol = selected ? 0xFF38BDF8 : (enabled ? 0xAA38BDF8 : (hov ? 0x667DD3FC : 0x331E3A5F));
            Render2D.drawRoundedOutline(g, mx, my, cardW, cardH, 14f, enabled || selected ? 1.5f : 1f, borderCol);

            // Icon thumbnail box
            float iconX = mx + 12f;
            float iconY = my + 14f;
            Render2D.fillRoundedGradientVertical(g, iconX, iconY, 46f, 46f, 11f,
                    enabled ? 0xCC0284C7 : 0x66122848,
                    enabled ? 0xCC1D4ED8 : 0x660B1830);
            Render2D.drawRoundedOutline(g, iconX, iconY, 46f, 46f, 11f, 1f, enabled ? 0xAABAE6FD : 0x440EA5E9);
            font.drawCenteredString(g, enabled ? "✦" : "◈", iconX + 23f, iconY + 12f, 1.15f, enabled ? 0xFFFFFFFF : 0xFF7DD3FC);

            // Title & description
            float textX = iconX + 56f;
            float textMaxW = cardW - 104f;
            font.drawString(g, font.trimToWidth(m.getName(), textMaxW, 15.5f), textX, my + 16f, 15.3f, 0xFFF8FAFC, false);
            font.drawString(g, font.trimToWidth(m.getDescription(), textMaxW, 12.0f), textX, my + 34f, 11.6f, 0xFF94A3B8, false);
            String stateLabel = enabled ? "Включено" : "Выключено";
            font.drawString(g, stateLabel, textX, my + 50f, 0.64f, enabled ? 0xFF7DD3FC : 0xFF64748B, false);

            // Right '>' arrow button
            float arrX = mx + cardW - 32f;
            float arrY = my + 24f;
            boolean arrHov = Render2D.isHovered(pmx, pmy, arrX, arrY, 22f, 22f);
            Render2D.fillRoundedRect(g, arrX, arrY, 22f, 22f, 11f, arrHov ? 0xAA38BDF8 : 0x44163056);
            font.drawCenteredString(g, ">", arrX + 11f, arrY + 4f, 13.3f, 0xFFE0F2FE);
        }
        g.disableScissor();
    }

    private void renderProfilesTab(GuiGraphics g, MetelFontRenderer font, float cx, float cy, float cw, float ch, double pmx, double pmy) {
        Render2D.fillRoundedRect(g, cx, cy, cw, 54f, 13f, 0xAA161133);
        Render2D.drawRoundedOutline(g, cx, cy, cw, 54f, 13f, 1f, profileInputFocused ? 0xFF38BDF8 : 0x440EA5E9);
        font.drawString(g, newProfileName + (profileInputFocused ? "_" : ""), cx + 14f, cy + 18f, 14.4f, 0xFFF8FAFC, false);

        float saveBtnX = cx + cw - 116f;
        boolean saveHov = Render2D.isHovered(pmx, pmy, saveBtnX, cy + 11f, 102f, 32f);
        Render2D.fillRoundedGradientVertical(g, saveBtnX, cy + 11f, 102f, 32f, 10f,
                saveHov ? 0xFF38BDF8 : 0xFF38BDF8, 0xFF1D4ED8);
        font.drawCenteredString(g, "Сохранить", saveBtnX + 51f, cy + 19f, 12.9f, 0xFFFFFFFF);

        List<String> profiles = ModuleConfig.listProfiles();
        float py = cy + 68f;
        for (String name : profiles) {
            if (py + 44f > cy + ch) break;
            Render2D.fillRoundedRect(g, cx, py, cw, 44f, 12f, 0x99161133);
            Render2D.drawRoundedOutline(g, cx, py, cw, 44f, 12f, 1f, 0x3338BDF8);
            font.drawString(g, "★ " + name, cx + 14f, py + 14f, 14.3f, 0xFFE0F2FE, false);

            float loadX = cx + cw - 92f;
            boolean loadHov = Render2D.isHovered(pmx, pmy, loadX, py + 8f, 80f, 28f);
            Render2D.fillRoundedRect(g, loadX, py + 8f, 80f, 28f, 8f, loadHov ? 0xCC8B5CF6 : 0x664C1D95);
            font.drawCenteredString(g, "Загрузить", loadX + 40f, py + 14f, 12.2f, 0xFFFFFFFF);
            py += 52f;
        }
    }

    private void renderRightPanel(GuiGraphics g, MetelFontRenderer font, float wx, float wy, float winW, float winH, double pmx, double pmy) {
        float rx = wx + winW - RIGHT_W - 10f;
        float ry = wy + 46f;
        float rw = RIGHT_W;
        float rh = winH - 58f;

        Render2D.fillRoundedGradientVertical(g, rx, ry, rw, rh, 16f, 0xB00B162A, 0xB0060D1A);
        Render2D.drawRoundedOutline(g, rx, ry, rw, rh, 16f, 1.2f, 0x5538BDF8);

        if (rightShowsSettings && selectedModule != null) {
            renderSettingsInspector(g, font, rx, ry, rw, rh, pmx, pmy);
        } else {
            renderWardrobePanel(g, font, rx, ry, rw, rh, pmx, pmy);
        }
    }

    private void renderWardrobePanel(GuiGraphics g, MetelFontRenderer font, float rx, float ry, float rw, float rh, double pmx, double pmy) {
        // Header: Примерочная + settings switch icon
        font.drawString(g, "✦  Примерочная", rx + 16f, ry + 15f, 15.3f, 0xFFF8FAFC, false);
        if (selectedModule != null) {
            float gearX = rx + rw - 38f;
            boolean gearHov = Render2D.isHovered(pmx, pmy, gearX, ry + 11f, 26f, 24f);
            Render2D.fillRoundedRect(g, gearX, ry + 11f, 26f, 24f, 8f, gearHov ? 0x6638BDF8 : 0x33142646);
            font.drawCenteredString(g, "⚙", gearX + 13f, ry + 15f, 13.3f, 0xFF7DD3FC);
        }

        // Glowing purple ring pedestal & stylized 2.5D character
        float cx = rx + rw * 0.5f;
        float pedY = ry + rh - 105f;
        double time = System.currentTimeMillis() * 0.002;
        float bob = (float) Math.sin(time * 1.6) * 4f;

        // Ambient aura glow behind character
        Render2D.drawCircle(g, cx, pedY - 95f, 78f, 0x220EA5E9);
        Render2D.drawCircle(g, cx, pedY - 95f, 52f, 0x2A38BDF8);

        // Glowing pedestal rings
        Render2D.fillRoundedRect(g, cx - 76f, pedY - 6f, 152f, 20f, 10f, 0x550284C7);
        Render2D.drawRoundedOutline(g, cx - 76f, pedY - 6f, 152f, 20f, 10f, 2f, 0xFF7DD3FC);
        Render2D.drawRoundedOutline(g, cx - 54f, pedY - 2f, 108f, 12f, 6f, 1.5f, 0xFFE0F2FE);

        // Draw stylized character matching selected outfit
        int hoodie = WARDROBE_HOODIE[previewWardrobeIdx];
        int accent = WARDROBE_ACCENT[previewWardrobeIdx];
        int eyes = WARDROBE_EYES[previewWardrobeIdx];
        float py = pedY - 178f + bob;

        // Crown for Royal Crown
        if (previewWardrobeIdx == 2) {
            Render2D.fillRoundedRect(g, cx - 22f, py - 10f, 44f, 10f, 2f, 0xFFFACC15);
        }
        // Head
        Render2D.fillRoundedRect(g, cx - 23f, py, 46f, 46f, 4f, 0xFFF1C29B);
        Render2D.fillRoundedRect(g, cx - 23f, py, 46f, 16f, 3f, 0xFF141122);
        Render2D.fillRoundedRect(g, cx - 23f, py + 12f, 8f, 14f, 2f, 0xFF141122);
        Render2D.fillRoundedRect(g, cx + 15f, py + 12f, 8f, 14f, 2f, 0xFF141122);
        // Eyes
        Render2D.fillRoundedRect(g, cx - 14f, py + 23f, 9f, 7f, 1f, 0xFFFFFFFF);
        Render2D.fillRoundedRect(g, cx + 5f, py + 23f, 9f, 7f, 1f, 0xFFFFFFFF);
        Render2D.fillRoundedRect(g, cx - 10f, py + 23f, 5f, 7f, 1f, eyes);
        Render2D.fillRoundedRect(g, cx + 5f, py + 23f, 5f, 7f, 1f, eyes);

        // Torso
        Render2D.fillRoundedRect(g, cx - 23f, py + 48f, 46f, 62f, 4f, hoodie);
        // Snowflake / emblem on chest
        font.drawCenteredString(g, "❄", cx, py + 66f, 1.35f, accent);

        // Arms
        Render2D.fillRoundedRect(g, cx - 41f, py + 48f, 16f, 56f, 3f, hoodie);
        Render2D.fillRoundedRect(g, cx + 25f, py + 48f, 16f, 56f, 3f, hoodie);
        Render2D.fillRoundedRect(g, cx - 41f, py + 94f, 16f, 10f, 2f, 0xFFF1C29B);
        Render2D.fillRoundedRect(g, cx + 25f, py + 94f, 16f, 10f, 2f, 0xFFF1C29B);

        // Legs + shoes
        Render2D.fillRoundedRect(g, cx - 22f, py + 112f, 20f, 52f, 3f, 0xFF0E0C1A);
        Render2D.fillRoundedRect(g, cx + 2f, py + 112f, 20f, 52f, 3f, 0xFF0E0C1A);
        Render2D.fillRoundedRect(g, cx - 22f, py + 154f, 20f, 10f, 2f, 0xFFE2E8F0);
        Render2D.fillRoundedRect(g, cx + 2f, py + 154f, 20f, 10f, 2f, 0xFFE2E8F0);

        // Floating snowflakes around model
        font.drawCenteredString(g, "❄", cx - 64f, py + 26f + (float) Math.sin(time) * 5f, 16.1f, 0xBBBAE6FD);
        font.drawCenteredString(g, "❄", cx + 64f, py + 84f + (float) Math.cos(time) * 5f, 14.4f, 0xBBBAE6FD);

        // Outfit name label
        String label = WARDROBE_NAMES[previewWardrobeIdx];
        if (System.currentTimeMillis() < appliedToastUntilMs) {
            label = "Применено ✓";
        }
        font.drawCenteredString(g, label, cx, pedY + 22f, 13.3f, 0xFFBAE6FD);

        // Bottom controls: <  [Применить]  >
        float btnY = ry + rh - 50f;
        float prevX = rx + 16f;
        float nextX = rx + rw - 48f;
        float applyX = prevX + 40f;
        float applyW = rw - 112f;

        boolean prevHov = Render2D.isHovered(pmx, pmy, prevX, btnY, 32f, 34f);
        boolean nextHov = Render2D.isHovered(pmx, pmy, nextX, btnY, 32f, 34f);
        boolean applyHov = Render2D.isHovered(pmx, pmy, applyX, btnY, applyW, 34f);

        Render2D.fillRoundedRect(g, prevX, btnY, 32f, 34f, 10f, prevHov ? 0x6638BDF8 : 0x33142646);
        Render2D.fillRoundedRect(g, nextX, btnY, 32f, 34f, 10f, nextHov ? 0x6638BDF8 : 0x33142646);
        font.drawCenteredString(g, "<", prevX + 16f, btnY + 9f, 15.3f, 0xFFE0F2FE);
        font.drawCenteredString(g, ">", nextX + 16f, btnY + 9f, 15.3f, 0xFFE0F2FE);

        Render2D.fillRoundedGradientVertical(g, applyX, btnY, applyW, 34f, 11f,
                applyHov ? 0xFF38BDF8 : 0xFF38BDF8, 0xFF1D4ED8);
        Render2D.drawRoundedOutline(g, applyX, btnY, applyW, 34f, 11f, 1f, 0x88DDD6FE);
        font.drawCenteredString(g, "Применить", applyX + applyW * 0.5f, btnY + 9f, 14.3f, 0xFFFFFFFF);
    }

    private void renderSettingsInspector(GuiGraphics g, MetelFontRenderer font, float rx, float ry, float rw, float rh, double pmx, double pmy) {
        // Header with back to Примерочная button
        boolean backHov = Render2D.isHovered(pmx, pmy, rx + 12f, ry + 10f, 110f, 24f);
        Render2D.fillRoundedRect(g, rx + 12f, ry + 10f, 110f, 24f, 8f, backHov ? 0x6638BDF8 : 0x33142646);
        font.drawString(g, "← Примерочная", rx + 18f, ry + 15f, 12.2f, 0xFFE0F2FE, false);

        font.drawString(g, selectedModule.getName(), rx + 14f, ry + 42f, 16.7f, 0xFFF8FAFC, false);

        float listY = ry + 68f;
        float listH = rh - 78f;
        g.enableScissor(Math.round(rx), Math.round(listY), Math.round(rx + rw), Math.round(listY + listH));

        float sy = listY - settingsScroll;
        float totalH = 0f;
        for (Setting<?> s : selectedModule.getSettings()) {
            float sh = getSettingHeight(s);
            if (sy + sh >= listY && sy <= listY + listH) {
                renderSettingItem(g, font, s, rx + 14f, sy, rw - 28f, pmx, pmy);
            }
            sy += sh + 8f;
            totalH += sh + 8f;
        }
        maxSettingsScroll = Math.max(0f, totalH - listH);
        targetSettingsScroll = Math.max(0f, Math.min(maxSettingsScroll, targetSettingsScroll));
        g.disableScissor();
    }

    private float getSettingHeight(Setting<?> s) {
        if (s instanceof Setting.BooleanSetting) return 32f;
        if (s instanceof Setting.SliderSetting) return 44f;
        if (s instanceof Setting.ModeSetting) return 44f;
        if (s instanceof Setting.ColorSetting) return 48f;
        return 32f;
    }

    private void renderSettingItem(GuiGraphics g, MetelFontRenderer font, Setting<?> s, float x, float y, float w, double pmx, double pmy) {
        if (s instanceof Setting.BooleanSetting b) {
            Render2D.fillRoundedRect(g, x, y, w, 32f, 9f, 0x550F2038);
            font.drawString(g, b.getName(), x + 10f, y + 9f, 12.9f, 0xFFE2E8F0, false);
            float anim = boolAnims.getOrDefault(b, b.getValue() ? 1f : 0f);
            anim = Render2D.lerp(anim, b.getValue() ? 1f : 0f, frameDeltaStep);
            boolAnims.put(b, anim);

            float swX = x + w - 42f;
            float swY = y + 7f;
            int trackCol = Render2D.lerpColor(0xFF1E293B, 0xFF38BDF8, anim);
            Render2D.fillRoundedRect(g, swX, swY, 34f, 18f, 9f, trackCol);
            Render2D.drawCircle(g, swX + 9f + anim * 16f, swY + 9f, 6f, 0xFFFFFFFF);
        } else if (s instanceof Setting.SliderSetting sl) {
            Render2D.fillRoundedRect(g, x, y, w, 44f, 9f, 0x550F2038);
            font.drawString(g, sl.getName(), x + 10f, y + 6f, 12.6f, 0xFFE2E8F0, false);
            String val = String.format(java.util.Locale.ROOT, "%.2f", sl.getValue());
            font.drawString(g, val, x + w - font.getWidth(val, 12.2f) - 10f, y + 6f, 12.2f, 0xFF7DD3FC, false);

            float tx = x + 10f;
            float tw = w - 20f;
            float ty = y + 29f;
            float frac = (float) ((sl.getValue() - sl.getMin()) / Math.max(0.0001, sl.getMax() - sl.getMin()));
            Render2D.fillRoundedRect(g, tx, ty, tw, 5f, 2.5f, 0xFF1E293B);
            Render2D.fillRoundedRect(g, tx, ty, Math.max(5f, tw * frac), 5f, 2.5f, 0xFF0EA5E9);
            Render2D.drawCircle(g, tx + tw * frac, ty + 2.5f, 5.5f, 0xFFFFFFFF);
        } else if (s instanceof Setting.ModeSetting m) {
            Render2D.fillRoundedRect(g, x, y, w, 44f, 9f, 0x550F2038);
            font.drawString(g, m.getName(), x + 10f, y + 6f, 12.6f, 0xFF94A3B8, false);
            font.drawString(g, "<  " + m.getValue() + "  >", x + 10f, y + 23f, 13.3f, 0xFFE0F2FE, false);
        } else if (s instanceof Setting.ColorSetting c) {
            Render2D.fillRoundedRect(g, x, y, w, 48f, 9f, 0x550F2038);
            font.drawString(g, c.getName(), x + 10f, y + 6f, 12.6f, 0xFFE2E8F0, false);
            int[] palette = {0xFFE0F2FE, 0xFF38BDF8, 0xFF38BDF8, 0xFF38BDF8, 0xFFEC4899, 0xFF22C55E, 0xFFFACC15};
            for (int i = 0; i < palette.length; i++) {
                float sx = x + 10f + i * 28f;
                float sy = y + 24f;
                Render2D.fillRoundedRect(g, sx, sy, 20f, 16f, 5f, palette[i]);
                if (c.getValue() == palette[i]) {
                    Render2D.drawRoundedOutline(g, sx - 1f, sy - 1f, 22f, 18f, 5f, 1.5f, 0xFFFFFFFF);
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

        // Top-right close / minimize
        float closeX = wx + winW - 36f;
        float minX = closeX - 28f;
        float ctrlY = wy + 16f;
        if (Render2D.isHovered(pmx, pmy, closeX, ctrlY, 22f, 22f) || Render2D.isHovered(pmx, pmy, minX, ctrlY, 22f, 22f)) {
            onClose();
            Minecraft.getInstance().setScreen(null);
            return true;
        }

        // Sidebar navigation
        float navY = wy + 78f;
        float itemH = 38f;
        float itemGap = 6f;
        for (int i = 0; i < NAV_LABELS.length; i++) {
            float iy = navY + i * (itemH + itemGap);
            if (Render2D.isHovered(pmx, pmy, wx + 18f, iy, SIDEBAR_W - 32f, itemH)) {
                activeNavIdx = i;
                targetScrollOffset = 0f;
                if (i == 5) {
                    List<Module> list = getNavModules();
                    if (!list.isEmpty()) {
                        selectedModule = list.get(0);
                        rightShowsSettings = true;
                    }
                }
                return true;
            }
        }

        // Center panel clicks
        float cx = wx + SIDEBAR_W + 10f;
        float cw = winW - SIDEBAR_W - RIGHT_W - 24f;
        float listY = wy + 72f;
        float listH = winH - 86f;

        if (activeNavIdx == 4) {
            if (Render2D.isHovered(pmx, pmy, cx, listY, cw - 120f, 54f)) {
                profileInputFocused = true;
                return true;
            }
            profileInputFocused = false;
            float saveBtnX = cx + cw - 116f;
            if (Render2D.isHovered(pmx, pmy, saveBtnX, listY + 11f, 102f, 32f)) {
                if (!newProfileName.isBlank()) {
                    ModuleConfig.saveProfile(newProfileName.trim());
                }
                return true;
            }
            List<String> profiles = ModuleConfig.listProfiles();
            float py = listY + 68f;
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
            float gap = 12f;
            float cardW = (cw - gap) * 0.5f;
            float cardH = 74f;
            for (int i = 0; i < modules.size(); i++) {
                Module m = modules.get(i);
                int col = i % 2;
                int row = i / 2;
                float mx = cx + col * (cardW + gap);
                float my = listY + row * (cardH + gap) - scrollOffset;
                if (Render2D.isHovered(pmx, pmy, mx, my, cardW, cardH)) {
                    float arrX = mx + cardW - 32f;
                    float arrY = my + 24f;
                    if (button == 1 || Render2D.isHovered(pmx, pmy, arrX, arrY, 22f, 22f)) {
                        selectedModule = m;
                        rightShowsSettings = true;
                        targetSettingsScroll = 0f;
                    } else {
                        m.toggle();
                        selectedModule = m;
                    }
                    return true;
                }
            }
        }

        // Right panel clicks
        float rx = wx + winW - RIGHT_W - 10f;
        float ry = wy + 46f;
        float rw = RIGHT_W;
        float rh = winH - 58f;

        if (Render2D.isHovered(pmx, pmy, rx, ry, rw, rh)) {
            if (!rightShowsSettings) {
                float gearX = rx + rw - 38f;
                if (selectedModule != null && Render2D.isHovered(pmx, pmy, gearX, ry + 11f, 26f, 24f)) {
                    rightShowsSettings = true;
                    return true;
                }
                float btnY = ry + rh - 50f;
                float prevX = rx + 16f;
                float nextX = rx + rw - 48f;
                float applyX = prevX + 40f;
                float applyW = rw - 112f;
                if (Render2D.isHovered(pmx, pmy, prevX, btnY, 32f, 34f)) {
                    previewWardrobeIdx = (previewWardrobeIdx - 1 + WARDROBE_NAMES.length) % WARDROBE_NAMES.length;
                    return true;
                }
                if (Render2D.isHovered(pmx, pmy, nextX, btnY, 32f, 34f)) {
                    previewWardrobeIdx = (previewWardrobeIdx + 1) % WARDROBE_NAMES.length;
                    return true;
                }
                if (Render2D.isHovered(pmx, pmy, applyX, btnY, applyW, 34f)) {
                    appliedWardrobeIdx = previewWardrobeIdx;
                    appliedToastUntilMs = System.currentTimeMillis() + 1600L;
                    return true;
                }
            } else if (selectedModule != null) {
                if (Render2D.isHovered(pmx, pmy, rx + 12f, ry + 10f, 110f, 24f)) {
                    rightShowsSettings = false;
                    return true;
                }
                float sy = ry + 68f - settingsScroll;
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
                            int[] palette = {0xFFE0F2FE, 0xFF38BDF8, 0xFF38BDF8, 0xFF38BDF8, 0xFFEC4899, 0xFF22C55E, 0xFFFACC15};
                            for (int i = 0; i < palette.length; i++) {
                                float sx = rx + 24f + i * 28f;
                                if (Render2D.isHovered(pmx, pmy, sx, sy + 24f, 20f, 16f)) {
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
        if (pmx > wx + winW - RIGHT_W - 10f && rightShowsSettings) {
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
