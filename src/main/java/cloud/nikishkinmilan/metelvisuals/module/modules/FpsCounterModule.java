package cloud.nikishkinmilan.metelvisuals.module.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.gui.ClickGuiTheme;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;

/**
 * HUD FPS readout under the watermark.
 */
public final class FpsCounterModule extends Module {
    private final BitmapFont font = new BitmapFont();

    public FpsCounterModule() {
        super("FPS Counter", "Shows the current frame rate", ModuleCategory.RENDER);
    }

    @Override
    public void renderHud(DrawContext graphics, MinecraftClient client) {
        String line = "FPS: " + client.getCurrentFps();
        int padding = 3;
        int x = 4;
        // Stack below the watermark (Watermark registers first).
        int y = 4 + BitmapFont.CELL_HEIGHT + padding * 2 + 2;

        graphics.fill(x, y, x + font.width(line) + padding * 2, y + BitmapFont.CELL_HEIGHT + padding * 2,
                ClickGuiTheme.PANEL_BACKGROUND);
        font.draw(graphics, line, x + padding, y + padding, ClickGuiTheme.ACCENT_ICE);
    }
}
