package com.metel.visuals.ui;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Stores draggable HUD widget positions (normalized 0..1) and interactive hand editor state.
 */
public final class HudLayout {
    public static final class WidgetPos {
        public float nx;
        public float ny;
        public float x, y, w, h;

        public WidgetPos(float nx, float ny) {
            this.nx = nx;
            this.ny = ny;
        }
    }

    private static final Map<String, WidgetPos> WIDGETS = new LinkedHashMap<>();
    private static int activeHandEdit = 0; // 0 = none, 1 = right/main hand, 2 = left/off hand
    private static long lastRightClickMs = 0L;
    private static long lastLeftClickMs = 0L;

    static {
        WIDGETS.put("watermark", new WidgetPos(0.015f, 0.02f));
        WIDGETS.put("target_hud", new WidgetPos(0.54f, 0.56f));
        WIDGETS.put("arraylist", new WidgetPos(0.84f, 0.02f));
        WIDGETS.put("cooldowns", new WidgetPos(0.015f, 0.42f));
        WIDGETS.put("coords", new WidgetPos(0.015f, 0.93f));
        WIDGETS.put("saturation", new WidgetPos(0.015f, 0.87f));
        WIDGETS.put("totem_bar", new WidgetPos(0.36f, 0.93f));
        WIDGETS.put("hit_counter", new WidgetPos(0.015f, 0.10f));
        WIDGETS.put("keystrokes", new WidgetPos(0.015f, 0.18f));
        WIDGETS.put("inventory", new WidgetPos(0.75f, 0.72f));
    }

    private HudLayout() {
    }

    public static WidgetPos get(String id) {
        return WIDGETS.computeIfAbsent(id, k -> new WidgetPos(0.05f, 0.1f));
    }

    public static Map<String, WidgetPos> all() {
        return WIDGETS;
    }

    public static void updateBounds(String id, float x, float y, float w, float h) {
        WidgetPos p = get(id);
        p.x = x;
        p.y = y;
        p.w = w;
        p.h = h;
    }

    public static int getActiveHandEdit() {
        return activeHandEdit;
    }

    public static void setActiveHandEdit(int hand) {
        activeHandEdit = hand;
    }

    /**
     * Handles double-click on right/left hand area in Chat or ClickGUI.
     * Returns 1 (right), 2 (left), or 0 (none).
     */
    public static int handleHandDoubleClick(double normX, double normY) {
        long now = System.currentTimeMillis();
        if (normY < 0.35) {
            return 0;
        }
        if (normX >= 0.58) {
            if (now - lastRightClickMs < 380L) {
                activeHandEdit = (activeHandEdit == 1) ? 0 : 1;
                lastRightClickMs = 0L;
                return activeHandEdit;
            }
            lastRightClickMs = now;
        } else if (normX <= 0.42) {
            if (now - lastLeftClickMs < 380L) {
                activeHandEdit = (activeHandEdit == 2) ? 0 : 2;
                lastLeftClickMs = 0L;
                return activeHandEdit;
            }
            lastLeftClickMs = now;
        }
        return 0;
    }

    public static void dragActiveHand(double deltaNormX, double deltaNormY) {
        VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
        if (ch == null || activeHandEdit == 0) return;
        if (!ch.isEnabled()) ch.setEnabled(true);

        if (activeHandEdit == 1) {
            ch.rightX.setValue(ch.rightX.getValue() + deltaNormX * 2.2);
            ch.rightY.setValue(ch.rightY.getValue() - deltaNormY * 2.2);
        } else if (activeHandEdit == 2) {
            ch.leftX.setValue(ch.leftX.getValue() + deltaNormX * 2.2);
            ch.leftY.setValue(ch.leftY.getValue() - deltaNormY * 2.2);
        }
    }

    public static void scaleActiveHand(double scrollDelta) {
        VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
        if (ch == null || activeHandEdit == 0) return;
        if (!ch.isEnabled()) ch.setEnabled(true);

        if (activeHandEdit == 1) {
            ch.rightScale.setValue(ch.rightScale.getValue() + scrollDelta * 0.08);
        } else if (activeHandEdit == 2) {
            ch.leftScale.setValue(ch.leftScale.getValue() + scrollDelta * 0.08);
        }
    }

    public static void rotateActiveHand(double deltaNormX, double deltaNormY) {
        VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
        if (ch == null || activeHandEdit == 0) return;
        if (!ch.isEnabled()) ch.setEnabled(true);

        if (activeHandEdit == 1) {
            ch.rightRotY.setValue(ch.rightRotY.getValue() + deltaNormX * 220.0);
            ch.rightRotX.setValue(ch.rightRotX.getValue() + deltaNormY * 220.0);
        } else if (activeHandEdit == 2) {
            ch.leftRotY.setValue(ch.leftRotY.getValue() + deltaNormX * 220.0);
            ch.leftRotX.setValue(ch.leftRotX.getValue() + deltaNormY * 220.0);
        }
    }

    public static void resetActiveHand() {
        VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
        if (ch == null || activeHandEdit == 0) return;
        if (activeHandEdit == 1) {
            ch.rightX.setValue(0.0);
            ch.rightY.setValue(0.0);
            ch.rightScale.setValue(1.0);
            ch.rightRotX.setValue(0.0);
            ch.rightRotY.setValue(0.0);
            ch.rightRotZ.setValue(0.0);
        } else if (activeHandEdit == 2) {
            ch.leftX.setValue(0.0);
            ch.leftY.setValue(0.0);
            ch.leftScale.setValue(1.0);
            ch.leftRotX.setValue(0.0);
            ch.leftRotY.setValue(0.0);
            ch.leftRotZ.setValue(0.0);
        }
    }
}
