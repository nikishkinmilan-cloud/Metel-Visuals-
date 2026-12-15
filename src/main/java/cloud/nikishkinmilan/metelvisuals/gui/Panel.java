package cloud.nikishkinmilan.metelvisuals.gui;

import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.util.Animation;

/**
 * A draggable category panel: header, column of module buttons (each with an
 * expandable settings area), slide-down open animation. Positions persist
 * through the {@code onMoved} callback into the config.
 */
final class Panel {
    static final int WIDTH = 118;
    private static final int HEADER_HEIGHT = 16;
    private static final int PADDING = 2;

    private final ModuleCategory category;
    private final List<ModuleButton> buttons;
    private final BiConsumer<String, int[]> onMoved;
    private final Animation open = new Animation(9.0f);
    private int x;
    private int y;
    private boolean draggingHeader;
    private int dragOffsetX;
    private int dragOffsetY;

    Panel(ModuleCategory category, List<Module> modules, int x, int y,
            BiConsumer<String, int[]> onMoved) {
        this.category = category;
        this.buttons = modules.stream().map(ModuleButton::new).toList();
        this.x = x;
        this.y = y;
        this.onMoved = onMoved;
    }

    int height(String searchQuery) {
        return HEADER_HEIGHT + visibleButtons(searchQuery).stream()
                .mapToInt(button -> button.height(contentWidth()))
                .sum() + PADDING;
    }

    void update(float deltaSeconds) {
        // Panels slide in staggered: each starts fully closed, then opens.
        open.setTarget(1.0f);
        open.update(deltaSeconds);
        buttons.forEach(button -> button.update(deltaSeconds));
    }

    void render(DrawContext graphics, BitmapFont font, int mouseX, int mouseY, String searchQuery) {
        // Slide from above while opening.
        int slide = Math.round((1.0f - open.value()) * -24.0f);
        int drawY = y + slide;
        int drawX = x;
        int height = height(searchQuery);

        // Body + frost border (four fills; DrawContext has no drawBorder).
        graphics.fill(drawX, drawY, drawX + WIDTH, drawY + height, ClickGuiTheme.PANEL_BACKGROUND);
        graphics.fill(drawX, drawY, drawX + WIDTH, drawY + HEADER_HEIGHT, ClickGuiTheme.PANEL_HEADER);
        graphics.fill(drawX, drawY, drawX + WIDTH, drawY + 1, ClickGuiTheme.PANEL_BORDER);
        graphics.fill(drawX, drawY + height - 1, drawX + WIDTH, drawY + height, ClickGuiTheme.PANEL_BORDER);
        graphics.fill(drawX, drawY, drawX + 1, drawY + height, ClickGuiTheme.PANEL_BORDER);
        graphics.fill(drawX + WIDTH - 1, drawY, drawX + WIDTH, drawY + height, ClickGuiTheme.PANEL_BORDER);

        // Snowflake dot as the header accent.
        graphics.fill(drawX + 5, drawY + 6, drawX + 8, drawY + 9, ClickGuiTheme.ACCENT_ICE);
        font.draw(graphics, category.displayName(), drawX + 12,
                drawY + (HEADER_HEIGHT - BitmapFont.CELL_HEIGHT) / 2, ClickGuiTheme.HEADER_TEXT);

        int buttonY = drawY + HEADER_HEIGHT;
        for (ModuleButton button : visibleButtons(searchQuery)) {
            button.setHovered(isOver(drawX, buttonY, mouseX, mouseY, button, searchQuery));
            button.render(graphics, font, drawX + PADDING, buttonY, contentWidth());
            buttonY += button.height(contentWidth());
        }
    }

    boolean mouseClicked(double mouseX, double mouseY, String searchQuery) {
        if (isOverHeader(mouseX, mouseY)) {
            draggingHeader = true;
            dragOffsetX = (int) mouseX - x;
            dragOffsetY = (int) mouseY - y;
            return true;
        }
        if (mouseY >= y + HEADER_HEIGHT && mouseY < y + height(searchQuery)
                && mouseX >= x && mouseX < x + WIDTH) {
            int buttonY = y + HEADER_HEIGHT;
            for (ModuleButton button : visibleButtons(searchQuery)) {
                if (button.mouseClicked(mouseX, mouseY, x + PADDING, buttonY, contentWidth())) {
                    return true;
                }
                buttonY += button.height(contentWidth());
            }
        }
        return false;
    }

    void mouseReleased(String searchQuery) {
        if (draggingHeader) {
            draggingHeader = false;
            onMoved.accept(category.displayName(), new int[] { x, y });
        }
        buttons.forEach(button -> button.mouseReleased());
    }

    void mouseDragged(double mouseX, double mouseY, String searchQuery) {
        if (draggingHeader) {
            x = (int) mouseX - dragOffsetX;
            y = (int) mouseY - dragOffsetY;
        }
        int buttonY = y + HEADER_HEIGHT;
        for (ModuleButton button : visibleButtons(searchQuery)) {
            button.mouseDragged(mouseX, x + PADDING, contentWidth());
            buttonY += button.height(contentWidth());
        }
    }

    /** Routes a key press to a capturing button; true when consumed. */
    boolean keyPressed(int keyCode, String searchQuery) {
        for (ModuleButton button : visibleButtons(searchQuery)) {
            if (button.keyPressed(keyCode)) {
                return true;
            }
        }
        return false;
    }

    private List<ModuleButton> visibleButtons(String searchQuery) {
        if (searchQuery.isEmpty()) {
            return buttons;
        }
        return buttons.stream()
                .filter(button -> button.module().name().toLowerCase()
                        .contains(searchQuery.toLowerCase()))
                .toList();
    }

    private int contentWidth() {
        return WIDTH - PADDING * 2;
    }

    private boolean isOverHeader(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEADER_HEIGHT;
    }

    private boolean isOver(int drawX, int buttonY, int mouseX, int mouseY,
            ModuleButton button, String searchQuery) {
        return mouseX >= drawX + PADDING && mouseX < drawX + WIDTH - PADDING
                && mouseY >= buttonY && mouseY < buttonY + button.height(contentWidth());
    }
}
