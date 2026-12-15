package cloud.nikishkinmilan.metelvisuals.module.modules.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;

import cloud.nikishkinmilan.metelvisuals.events.RenderHudEvent;
import cloud.nikishkinmilan.metelvisuals.events.RenderWorldEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.gui.ClickGuiTheme;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.Projector;

/**
 * ItemESP: labeled boxes over items lying on the ground within range.
 */
public final class ItemEspModule extends Module {
    private static final int PADDING = 2;
    private static final int LABEL_COLOR = 0xFFBFE8FF;
    private static final int BACKGROUND = 0xC0101826;

    private final SliderSetting range = addSetting(
            new SliderSetting("Range", "Max draw distance in blocks", 32.0, 8.0, 64.0, 0));
    private final BitmapFont font = new BitmapFont();
    private final List<CapturedItem> capturedItems = new ArrayList<>();

    /** Item label and anchor computed during world render, drawn during HUD. */
    private record CapturedItem(String label, int x, int y) {
    }

    public ItemEspModule() {
        super("ItemESP", "Labels dropped items on the ground", ModuleCategory.RENDER);
    }

    @Subscribe
    public void onRenderWorld(RenderWorldEvent event) {
        capturedItems.clear();
        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        if (world == null || client.player == null) {
            return;
        }
        Projector projector = event.projector();
        Box searchArea = client.player.getBoundingBox().expand(range.getFloat());
        for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, searchArea,
                entity -> entity.isAlive() && !entity.getStack().isEmpty())) {
            captureItem(projector, item).ifPresent(capturedItems::add);
        }
    }

    @Subscribe
    public void onRenderHud(RenderHudEvent event) {
        DrawContext graphics = event.graphics();
        for (CapturedItem item : capturedItems) {
            // Label is right-anchored to the projected point.
            int width = font.width(item.label()) + PADDING * 2;
            int height = BitmapFont.CELL_HEIGHT + PADDING * 2;
            graphics.fill(item.x() - width, item.y(), item.x(), item.y() + height, BACKGROUND);
            graphics.fill(item.x() - width, item.y(), item.x() - width + 1, item.y() + height,
                    ClickGuiTheme.ACCENT_ICE);
            font.draw(graphics, item.label(), item.x() - width + PADDING, item.y() + PADDING, LABEL_COLOR);
        }
        capturedItems.clear();
    }

    private Optional<CapturedItem> captureItem(Projector projector, ItemEntity item) {
        Box box = item.getBoundingBox();
        Optional<Projector.Vec2> anchor = projector.project(item.getX(), box.maxY + 0.1, item.getZ());
        if (anchor.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CapturedItem(item.getStack().getName().getString(),
                anchor.get().xi(), anchor.get().yi()));
    }
}
