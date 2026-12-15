package cloud.nikishkinmilan.metelvisuals.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

import org.lwjgl.glfw.GLFW;

import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.ModuleManager;

/**
 * The mod's own ClickGUI. All visuals are drawn through DrawContext
 * primitives and the mod's bitmap font — no vanilla widgets.
 */
public final class ClickGuiScreen extends Screen {
    private static final BitmapFont FONT = new BitmapFont();
    private static final int PANEL_SPACING = 8;
    private static final long SNOWFLAKE_COUNT = 40;

    private final ModuleManager modules;
    private final List<Panel> panels = new ArrayList<>();
    private long lastFrameNanos;

    public ClickGuiScreen(ModuleManager modules) {
        super(Text.literal("Metel Visuals"));
        this.modules = modules;
    }

    @Override
    protected void init() {
        panels.clear();
        int x = 12;
        for (ModuleCategory category : ModuleCategory.values()) {
            panels.add(new Panel(category, modules.byCategory(category), x, 24));
            x += Panel.WIDTH + PANEL_SPACING;
        }
        lastFrameNanos = System.nanoTime();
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
            panel.render(graphics, FONT, mouseX, mouseY);
        }

        renderFooterHint(graphics);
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
        String hint = "Right Shift / Esc - close";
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
        for (Panel panel : panels) {
            if (panel.mouseClicked(click.x(), click.y())) {
                return true;
            }
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean mouseReleased(Click click) {
        panels.forEach(panel -> panel.mouseReleased(click.x(), click.y()));
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(Click click, double dragX, double dragY) {
        panels.forEach(panel -> panel.mouseDragged(click.x(), click.y()));
        return super.mouseDragged(click, dragX, dragY);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.getKeycode();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            this.close();
            return true;
        }
        return super.keyPressed(input);
    }
}
