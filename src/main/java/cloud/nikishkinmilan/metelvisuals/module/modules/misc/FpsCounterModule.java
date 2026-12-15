package cloud.nikishkinmilan.metelvisuals.module.modules.misc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.events.RenderHudEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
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
        super("FPS Counter", "Shows the current frame rate", ModuleCategory.MISC);
    }

    @Subscribe
    public void onRenderHud(RenderHudEvent event) {
        MinecraftClient client = event.client();
        DrawContext graphics = event.graphics();
        String line = "FPS: " + client.getCurrentFps();
        int padding = 3;
        int x = 4;
        // Stack below the watermark (Watermark draws at the same x).
        int y = 4 + BitmapFont.CELL_HEIGHT + padding * 2 + 2;

        graphics.fill(x, y, x + font.width(line) + padding * 2, y + BitmapFont.CELL_HEIGHT + padding * 2,
                ClickGuiTheme.PANEL_BACKGROUND);
        font.draw(graphics, line, x + padding, y + padding, ClickGuiTheme.ACCENT_ICE);
    }
}
