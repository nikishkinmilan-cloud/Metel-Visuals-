package cloud.nikishkinmilan.metelvisuals.gui;

import java.util.List;

import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.util.Animation;

/**
 * A draggable category panel: frosted header, column of module buttons,
 * slide-down open animation.
 */
final class Panel {
    static final int WIDTH = 112;
    private static final int HEADER_HEIGHT = 16;
    private static final int PADDING = 2;

    private final ModuleCategory category;
    private final List<ModuleButton> buttons;
    private final Animation open = new Animation(9.0f);
    private int x;
    private int y;
    private boolean draggingHeader;
    private int dragOffsetX;
    private int dragOffsetY;

    Panel(ModuleCategory category, List<Module> modules, int x, int y) {
        this.category = category;
        this.x = x;
        this.y = y;
        this.buttons = modules.stream().map(ModuleButton::new).toList();
    }

    int height() {
        return HEADER_HEIGHT + buttons.size() * ModuleButton.HEIGHT + PADDING;
    }

    void update(float deltaSeconds) {
        // Panels slide in staggered: each starts fully closed, then opens.
        open.setTarget(1.0f);
        open.update(deltaSeconds);
        buttons.forEach(button -> button.update(deltaSeconds));
    }

    void render(DrawContext graphics, BitmapFont font, int mouseX, int mouseY) {
        // Slide from above while opening.
        int slide = Math.round((1.0f - open.value()) * -24.0f);
        int drawY = y + slide;
        int drawX = x;

        // Body + frost border (four fills; DrawContext has no drawBorder).
        graphics.fill(drawX, drawY, drawX + WIDTH, drawY + height(), ClickGuiTheme.PANEL_BACKGROUND);
        graphics.fill(drawX, drawY, drawX + WIDTH, drawY + HEADER_HEIGHT, ClickGuiTheme.PANEL_HEADER);
        graphics.fill(drawX, drawY, drawX + WIDTH, drawY + 1, ClickGuiTheme.PANEL_BORDER);
        graphics.fill(drawX, drawY + height() - 1, drawX + WIDTH, drawY + height(), ClickGuiTheme.PANEL_BORDER);
        graphics.fill(drawX, drawY, drawX + 1, drawY + height(), ClickGuiTheme.PANEL_BORDER);
        graphics.fill(drawX + WIDTH - 1, drawY, drawX + WIDTH, drawY + height(), ClickGuiTheme.PANEL_BORDER);

        // Snowflake dot as the header accent.
        graphics.fill(drawX + 5, drawY + 6, drawX + 8, drawY + 9, ClickGuiTheme.ACCENT_ICE);
        font.draw(graphics, category.displayName(), drawX + 12,
                drawY + (HEADER_HEIGHT - BitmapFont.CELL_HEIGHT) / 2, ClickGuiTheme.HEADER_TEXT);

        int buttonY = drawY + HEADER_HEIGHT;
        for (ModuleButton button : buttons) {
            button.setHovered(isOver(drawX, buttonY, mouseX, mouseY));
            button.render(graphics, font, drawX + PADDING, buttonY, WIDTH - PADDING * 2);
            buttonY += ModuleButton.HEIGHT;
        }
    }

    boolean mouseClicked(double mouseX, double mouseY) {
        if (!isOverHeader(mouseX, mouseY)) {
            boolean consumed = false;
            int buttonY = y + HEADER_HEIGHT;
            for (ModuleButton button : buttons) {
                consumed |= button.mouseClicked(mouseX, mouseY, x + PADDING, buttonY, WIDTH - PADDING * 2);
                buttonY += ModuleButton.HEIGHT;
            }
            return consumed;
        }
        draggingHeader = true;
        dragOffsetX = (int) mouseX - x;
        dragOffsetY = (int) mouseY - y;
        return true;
    }

    void mouseReleased(double mouseX, double mouseY) {
        draggingHeader = false;
    }

    void mouseDragged(double mouseX, double mouseY) {
        if (draggingHeader) {
            x = (int) mouseX - dragOffsetX;
            y = (int) mouseY - dragOffsetY;
        }
    }

    private boolean isOverHeader(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEADER_HEIGHT;
    }

    private boolean isOver(int drawX, int buttonY, int mouseX, int mouseY) {
        return mouseX >= drawX + PADDING && mouseX < drawX + WIDTH - PADDING
                && mouseY >= buttonY && mouseY < buttonY + ModuleButton.HEIGHT;
    }
}
