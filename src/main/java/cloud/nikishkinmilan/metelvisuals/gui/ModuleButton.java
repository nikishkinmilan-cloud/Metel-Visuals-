package cloud.nikishkinmilan.metelvisuals.gui;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.settings.BooleanSetting;
import cloud.nikishkinmilan.metelvisuals.module.settings.ModeSetting;
import cloud.nikishkinmilan.metelvisuals.module.settings.Setting;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.Animation;
import cloud.nikishkinmilan.metelvisuals.util.RenderUtils;

/**
 * One module row inside a panel. Left click toggles; right click expands the
 * settings area with toggle/slider/mode rows and a bind-capture row.
 */
final class ModuleButton {
    static final int ROW_HEIGHT = 14;
    static final int SETTING_ROW_HEIGHT = 12;
    /** Settings area plus the bind row shown while expanded. */
    private static final int BIND_ROW_HEIGHT = SETTING_ROW_HEIGHT;

    private final Module module;
    private final Animation hover = new Animation(14.0f);
    private final Animation enabledGlow = new Animation(12.0f);
    private boolean expanded;
    private boolean capturingBind;
    private boolean hovered;
    /** Slider currently being dragged, if any. */
    private SliderSetting draggingSlider;
    /** Values recomputed per render so hit-testing matches the drawing. */
    private int rowY;
    private int settingsY;

    ModuleButton(Module module) {
        this.module = module;
    }

    Module module() {
        return module;
    }

    int height(int width) {
        return expanded ? ROW_HEIGHT + module.settings().size() * SETTING_ROW_HEIGHT + BIND_ROW_HEIGHT
                : ROW_HEIGHT;
    }

    boolean isExpanded() {
        return expanded;
    }

    void setHovered(boolean hovered) {
        this.hovered = hovered;
    }

    void update(float deltaSeconds) {
        hover.setTarget(hovered ? 1.0f : 0.0f);
        enabledGlow.setTarget(module.isEnabled() ? 1.0f : 0.0f);
        hover.update(deltaSeconds);
        enabledGlow.update(deltaSeconds);
    }

    void render(DrawContext graphics, BitmapFont font, int x, int y, int width) {
        rowY = y;
        float hoverValue = hover.value();
        float enabledValue = enabledGlow.value();

        int background = RenderUtils.blendColors(ClickGuiTheme.BUTTON_IDLE, ClickGuiTheme.BUTTON_ENABLED,
                enabledValue);
        background = RenderUtils.blendColors(background, ClickGuiTheme.BUTTON_ENABLED, hoverValue * 0.5f);
        if (capturingBind) {
            background = ClickGuiTheme.BIND_CAPTURE;
        }
        graphics.fill(x, y, x + width, y + ROW_HEIGHT, background);

        int accentWidth = Math.max(1, Math.round(enabledValue * 3.0f));
        graphics.fill(x, y, x + accentWidth, y + ROW_HEIGHT, ClickGuiTheme.ACCENT_ICE);

        String label = capturingBind ? "...press a key" : module.name();
        int textColor = RenderUtils.blendColors(ClickGuiTheme.TEXT_DIM, ClickGuiTheme.TEXT_PRIMARY, enabledValue);
        int textY = y + (ROW_HEIGHT - BitmapFont.CELL_HEIGHT) / 2;
        font.draw(graphics, label, x + 6, textY, textColor);

        // Right-aligned hints: bind key or the expand marker.
        String suffix = expanded ? "v" : bindSuffix();
        if (!suffix.isEmpty()) {
            font.draw(graphics, suffix, x + width - BitmapFont.CELL_WIDTH - 3, textY, ClickGuiTheme.TEXT_DIM);
        }

        if (expanded) {
            renderSettings(graphics, font, x, y + ROW_HEIGHT, width);
        }
    }

    private String bindSuffix() {
        if (module.keyBind() == 0) {
            return "";
        }
        // GLFW has no friendly name for non-printable keys; fall back to the code.
        String keyName = GLFW.glfwGetKeyName(module.keyBind(), 0);
        if (keyName == null || keyName.isEmpty()) {
            keyName = "Key" + module.keyBind();
        }
        String name = keyName.toUpperCase(java.util.Locale.ROOT);
        return name.length() > 3 ? name.substring(0, 3) : name;
    }

    private void renderSettings(DrawContext graphics, BitmapFont font, int x, int y, int width) {
        int rowY = y;
        for (Setting setting : module.settings()) {
            renderSettingRow(graphics, font, setting, x, rowY, width);
            rowY += SETTING_ROW_HEIGHT;
        }
        // Bind row.
        String bindText = module.keyBind() == 0 ? "Bind: none" : "Bind: " + bindSuffix();
        graphics.fill(x, rowY, x + width, rowY + BIND_ROW_HEIGHT, ClickGuiTheme.SETTING_BACKGROUND);
        font.draw(graphics, bindText, x + 6, rowY + 1, ClickGuiTheme.TEXT_DIM);
        settingsY = y;
    }

    private void renderSettingRow(DrawContext graphics, BitmapFont font, Setting setting,
            int x, int y, int width) {
        graphics.fill(x, y, x + width, y + SETTING_ROW_HEIGHT, ClickGuiTheme.SETTING_BACKGROUND);
        if (setting instanceof SliderSetting slider) {
            renderSlider(graphics, font, slider, x, y, width);
        } else {
            font.draw(graphics, setting.name(), x + 6, y + 1, ClickGuiTheme.TEXT_PRIMARY);
            String value = setting.displayValue();
            font.draw(graphics, value, x + width - BitmapFont.CELL_WIDTH * value.length() - 3,
                    y + 1, ClickGuiTheme.ACCENT_ICE);
        }
    }

    private void renderSlider(DrawContext graphics, BitmapFont font, SliderSetting slider, int x, int y, int width) {
        int textY = y + 1;
        font.draw(graphics, slider.name(), x + 6, textY, ClickGuiTheme.TEXT_PRIMARY);
        String value = slider.displayValue();
        font.draw(graphics, value, x + width - BitmapFont.CELL_WIDTH * value.length() - 3, textY,
                ClickGuiTheme.ACCENT_ICE);

        // Progress track at the bottom of the row.
        int trackY = y + SETTING_ROW_HEIGHT - 3;
        graphics.fill(x, trackY, x + width, trackY + 2, ClickGuiTheme.SLIDER_TRACK);
        float fraction = (float) ((slider.get() - slider.minimum()) / (slider.maximum() - slider.minimum()));
        int fillEnd = x + Math.round(width * fraction);
        graphics.fill(x, trackY, fillEnd, trackY + 2, ClickGuiTheme.ACCENT_ICE);
    }

    /** Handles a click; returns true when consumed. */
    boolean mouseClicked(double mouseX, double mouseY, int x, int y, int width) {
        if (!inside(mouseX, mouseY, x, y, width)) {
            return false;
        }
        if (mouseY < y + ROW_HEIGHT) {
            if (isOverHeaderName(mouseX, x + width)) {
                module.toggle();
            } else {
                expanded = !expanded;
            }
            return true;
        }

        int settingRow = settingsY;
        for (Setting setting : module.settings()) {
            if (mouseY < settingRow || mouseY >= settingRow + SETTING_ROW_HEIGHT) {
                settingRow += SETTING_ROW_HEIGHT;
                continue;
            }
            if (setting instanceof BooleanSetting booleanSetting) {
                booleanSetting.toggle();
            } else if (setting instanceof ModeSetting modeSetting) {
                modeSetting.cycle();
            } else if (setting instanceof SliderSetting slider) {
                draggingSlider = slider;
                applySliderPosition(slider, mouseX, x, width);
            }
            return true;
        }

        // Bind row click starts capture.
        if (mouseY < settingRow + BIND_ROW_HEIGHT) {
            capturingBind = true;
        }
        return true;
    }

    /** Left half of the row toggles, right half expands — classic GUI split. */
    private boolean isOverHeaderName(double mouseX, int rowEndX) {
        return mouseX < rowEndX - BitmapFont.CELL_WIDTH - 3;
    }

    void mouseDragged(double mouseX, int x, int width) {
        if (draggingSlider != null) {
            applySliderPosition(draggingSlider, mouseX, x, width);
        }
    }

    void mouseReleased() {
        draggingSlider = null;
    }

    /**
     * Consumes a key press while bind capture is active. Escape clears the
     * bind; any other key becomes the new bind.
     */
    boolean keyPressed(int keyCode) {
        if (!capturingBind) {
            return false;
        }
        capturingBind = false;
        module.setKeyBind(keyCode == GLFW.GLFW_KEY_ESCAPE ? 0 : keyCode);
        return true;
    }

    private void applySliderPosition(SliderSetting slider, double mouseX, int x, int width) {
        double fraction = Math.clamp((mouseX - x) / width, 0.0, 1.0);
        slider.set(slider.minimum() + fraction * (slider.maximum() - slider.minimum()));
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int width) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height(width);
    }
}
