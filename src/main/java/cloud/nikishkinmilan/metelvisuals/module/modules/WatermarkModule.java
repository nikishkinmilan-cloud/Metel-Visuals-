package cloud.nikishkinmilan.metelvisuals.module.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.gui.ClickGuiTheme;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;

/**
 * Draws the mod badge in the top-left corner of the HUD.
 */
public final class WatermarkModule extends Module {
    private static final String TITLE = "Metel Visuals";
    private static final String VERSION = "1.0.0";

    private final BitmapFont font = new BitmapFont();

    public WatermarkModule() {
        super("Watermark", "Shows the Metel Visuals badge", ModuleCategory.RENDER);
    }

    @Override
    public void renderHud(DrawContext graphics, MinecraftClient client) {
        String line = TITLE + " " + VERSION;
        int padding = 3;
        int width = font.width(line) + padding * 2;
        int height = BitmapFont.CELL_HEIGHT + padding * 2;

        graphics.fill(4, 4, 4 + width, 4 + height, ClickGuiTheme.PANEL_BACKGROUND);
        graphics.fill(4, 4, 5, 4 + height, ClickGuiTheme.ACCENT_ICE);
        font.draw(graphics, line, 4 + padding + 2, 4 + padding, ClickGuiTheme.TEXT_PRIMARY);
    }
}
