package cloud.nikishkinmilan.metelvisuals.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

import org.lwjgl.glfw.GLFW;

import cloud.nikishkinmilan.metelvisuals.config.ConfigManager;
import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.ModuleManager;

/**
 * The mod's own ClickGUI: category panels with per-module settings, bind
 * capture and a module search field. All visuals are drawn through
 * DrawContext primitives and the mod's bitmap font — no vanilla widgets.
 */
public final class ClickGuiScreen extends Screen {
    private static final BitmapFont FONT = new BitmapFont();
    private static final int PANEL_SPACING = 8;
    private static final long SNOWFLAKE_COUNT = 40;
    /** Characters accepted in the search field (GLFW key codes). */
    private static final String SEARCH_ALLOWED = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 -_.";

    private final ModuleManager modules;
    private final ConfigManager config;
    private final List<Panel> panels = new ArrayList<>();
    private String searchQuery = "";
    private boolean searchFocused;
    private long lastFrameNanos;

    public ClickGuiScreen(ModuleManager modules, ConfigManager config) {
        super(Text.literal("Metel Visuals"));
        this.modules = modules;
        this.config = config;
    }

    @Override
    protected void init() {
        panels.clear();
        int x = 12;
        for (ModuleCategory category : ModuleCategory.values()) {
            int[] saved = config.panelPosition(category.displayName());
            panels.add(new Panel(category, modules.byCategory(category),
                    saved != null ? saved[0] : x, saved != null ? saved[1] : 24,
                    (name, position) -> {
                        config.setPanelPosition(name, position[0], position[1]);
                        modules.markDirty();
                    }));
            x += Panel.WIDTH + PANEL_SPACING;
        }
        lastFrameNanos = System.nanoTime();
    }

    @Override
    public void removed() {
        // Persist module toggles/settings made through the GUI.
        config.save(modules);
    }

    @Override
    public void render(DrawContext graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float deltaSeconds = (now - lastFrameNanos) / 1_000_000_000.0f;
        lastFrameNanos = now;

        graphics.fill(0, 0, this.width, this.height, ClickGuiTheme.BACKDROP);
        renderSnow(graphics, now);

        for (Panel panel : panels) {
            panel.update(deltaSeconds);
            panel.render(graphics, FONT, mouseX, mouseY, searchQuery);
        }

        renderSearchBox(graphics);
        renderFooterHint(graphics);
    }

    private void renderSearchBox(DrawContext graphics) {
        String label = searchQuery + (searchFocused && (System.nanoTime() / 500_000_000L) % 2 == 0
                ? "_" : "");
        if (!searchFocused && searchQuery.isEmpty()) {
            label = "Search...";
        }
        int width = Math.max(90, FONT.width(label) + 10);
        graphics.fill(8, 6, 8 + width, 6 + BitmapFont.CELL_HEIGHT + 4, ClickGuiTheme.PANEL_BACKGROUND);
        graphics.fill(8, 6, 9, 6 + BitmapFont.CELL_HEIGHT + 4,
                searchFocused ? ClickGuiTheme.ACCENT_ICE : ClickGuiTheme.PANEL_BORDER);
        FONT.draw(graphics, label, 12, 8,
                searchFocused || !searchQuery.isEmpty() ? ClickGuiTheme.TEXT_PRIMARY : ClickGuiTheme.TEXT_DIM);
    }

    /** Deterministic falling snow: positions are pure functions of time. */
    private void renderSnow(DrawContext graphics, long nowNanos) {
        float seconds = nowNanos / 1_000_000_000.0f;
        for (int i = 0; i < SNOWFLAKE_COUNT; i++) {
            // Hash-like spread of flakes across width and phase.
            float seed = i * 61.7f;
            float speed = 12.0f + (i % 5) * 4.0f;
            float drift = (float) Math.sin(seconds * 0.6f + seed) * 14.0f;
            int flakeX = Math.floorMod(
                    (int) (seed * 37.0f + drift), Math.max(1, this.width));
            int flakeY = Math.floorMod(
                    (int) (seconds * speed + seed * 53.0f), Math.max(1, this.height));
            graphics.fill(flakeX, flakeY, flakeX + 2, flakeY + 2, ClickGuiTheme.SNOWFLAKE);
        }
    }

    private void renderFooterHint(DrawContext graphics) {
        String hint = "Click: toggle | Click right edge: settings | Right Shift / Esc: close";
        int x = 8;
        int y = this.height - BitmapFont.CELL_HEIGHT - 6;
        graphics.fill(x - 3, y - 2, x + FONT.width(hint) + 3, y + BitmapFont.CELL_HEIGHT + 2,
                ClickGuiTheme.PANEL_BACKGROUND);
        FONT.draw(graphics, hint, x, y, ClickGuiTheme.TEXT_DIM);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        double mouseX = click.x();
        double mouseY = click.y();
        // Search box hit test first.
        int searchWidth = Math.max(90, FONT.width(searchQuery.isEmpty() ? "Search..." : searchQuery) + 10);
        if (mouseY >= 6 && mouseY < 6 + BitmapFont.CELL_HEIGHT + 4 && mouseX >= 8
                && mouseX < 8 + searchWidth) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        for (Panel panel : panels) {
            if (panel.mouseClicked(mouseX, mouseY, searchQuery)) {
                return true;
            }
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean mouseReleased(Click click) {
        panels.forEach(panel -> panel.mouseReleased(searchQuery));
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(Click click, double dragX, double dragY) {
        panels.forEach(panel -> panel.mouseDragged(click.x(), click.y(), searchQuery));
        return super.mouseDragged(click, dragX, dragY);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.getKeycode();
        // Bind capture swallows every key, including the GUI close key.
        for (Panel panel : panels) {
            if (panel.keyPressed(keyCode, searchQuery)) {
                return true;
            }
        }

        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                searchFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocused = false;
                return true;
            }
            // Map a few printable GLFW ranges to characters.
            char typed = printableChar(keyCode);
            if (typed != 0 && searchQuery.length() < 24) {
                searchQuery += typed;
            }
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            this.close();
            return true;
        }
        return super.keyPressed(input);
    }

    private static char printableChar(int keyCode) {
        if (keyCode >= GLFW.GLFW_KEY_A && keyCode <= GLFW.GLFW_KEY_Z) {
            return (char) ('A' + keyCode - GLFW.GLFW_KEY_A);
        }
        if (keyCode >= GLFW.GLFW_KEY_0 && keyCode <= GLFW.GLFW_KEY_9) {
            return (char) ('0' + keyCode - GLFW.GLFW_KEY_0);
        }
        return switch (keyCode) {
            case GLFW.GLFW_KEY_SPACE -> ' ';
            case GLFW.GLFW_KEY_MINUS -> '-';
            case GLFW.GLFW_KEY_PERIOD -> '.';
            default -> 0;
        };
    }
}
