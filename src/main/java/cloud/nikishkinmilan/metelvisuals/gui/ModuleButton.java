package cloud.nikishkinmilan.metelvisuals.gui;

import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.util.Animation;

/**
 * One clickable module row inside a panel: hover highlight, eased enable
 * accent, name rendered with the mod's own bitmap font.
 */
final class ModuleButton {
    static final int HEIGHT = 16;

    private final Module module;
    private final Animation hover = new Animation(14.0f);
    private final Animation enabledGlow = new Animation(12.0f);
    private boolean hovered;

    ModuleButton(Module module) {
        this.module = module;
    }

    Module module() {
        return module;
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
        float hoverValue = hover.value();
        float enabledValue = enabledGlow.value();

        int background = blendColors(ClickGuiTheme.BUTTON_IDLE, ClickGuiTheme.BUTTON_ENABLED, enabledValue);
        background = blendColors(background, ClickGuiTheme.BUTTON_ENABLED, hoverValue * 0.5f);
        graphics.fill(x, y, x + width, y + HEIGHT, background);

        // Left accent bar grows in when the module is enabled.
        int accentWidth = Math.max(1, Math.round(enabledValue * 3.0f));
        graphics.fill(x, y, x + accentWidth, y + HEIGHT, ClickGuiTheme.ACCENT_ICE);

        int textColor = blendColors(ClickGuiTheme.TEXT_DIM, ClickGuiTheme.TEXT_PRIMARY, enabledValue);
        int textY = y + (HEIGHT - BitmapFont.CELL_HEIGHT) / 2;
        font.draw(graphics, module.name(), x + 6, textY, textColor);
    }

    boolean mouseClicked(double mouseX, double mouseY, int x, int y, int width) {
        boolean inside = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + HEIGHT;
        if (inside) {
            module.toggle();
        }
        return inside;
    }

    private static int blendColors(int from, int to, float factor) {
        int fromA = (from >>> 24) & 0xFF;
        int fromR = (from >>> 16) & 0xFF;
        int fromG = (from >>> 8) & 0xFF;
        int fromB = from & 0xFF;
        int toA = (to >>> 24) & 0xFF;
        int toR = (to >>> 16) & 0xFF;
        int toG = (to >>> 8) & 0xFF;
        int toB = to & 0xFF;
        int a = Math.round(fromA + (toA - fromA) * factor);
        int r = Math.round(fromR + (toR - fromR) * factor);
        int g = Math.round(fromG + (toG - fromG) * factor);
        int b = Math.round(fromB + (toB - fromB) * factor);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
