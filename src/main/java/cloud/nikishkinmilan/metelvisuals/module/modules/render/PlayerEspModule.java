package cloud.nikishkinmilan.metelvisuals.module.modules.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

import cloud.nikishkinmilan.metelvisuals.events.RenderHudEvent;
import cloud.nikishkinmilan.metelvisuals.events.RenderWorldEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.Projector;
import cloud.nikishkinmilan.metelvisuals.util.RenderUtils;
import cloud.nikishkinmilan.metelvisuals.util.TargetFinder;

/**
 * PlayerESP: 2D bounding box drawn around each player's hitbox, projected to
 * screen. Box color ramps green (close) to red (far) over the range slider.
 */
public final class PlayerEspModule extends Module {
    /** Screen-space rect computed during world render, drawn during HUD. */
    private record ScreenBox(int x1, int y1, int x2, int y2, int color) {
    }

    private final SliderSetting range = addSetting(
            new SliderSetting("Range", "Max draw distance in blocks", 64.0, 8.0, 128.0, 0));
    private final List<ScreenBox> capturedBoxes = new ArrayList<>();

    public PlayerEspModule() {
        super("PlayerESP", "2D box around player hitboxes", ModuleCategory.RENDER);
    }

    @Subscribe
    public void onRenderWorld(RenderWorldEvent event) {
        capturedBoxes.clear();
        Projector projector = event.projector();
        for (TargetFinder.Target<PlayerEntity> target :
                TargetFinder.players(MinecraftClient.getInstance(), range.getFloat())) {
            projectBox(projector, target.entity()).ifPresent(capturedBoxes::add);
        }
    }

    @Subscribe
    public void onRenderHud(RenderHudEvent event) {
        DrawContext graphics = event.graphics();
        for (ScreenBox box : capturedBoxes) {
            RenderUtils.drawOutline(graphics, box.x1(), box.y1(), box.x2(), box.y2(), box.color());
        }
        capturedBoxes.clear();
    }

    private Optional<ScreenBox> projectBox(Projector projector, PlayerEntity player) {
        Box box = player.getBoundingBox();
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        // Project all 8 corners; the screen rect is their 2D hull. Corners
        // behind the camera are skipped, so the box drops out once no corner
        // is visible.
        for (double x : new double[] { box.minX, box.maxX }) {
            for (double y : new double[] { box.minY, box.maxY }) {
                for (double z : new double[] { box.minZ, box.maxZ }) {
                    Optional<Projector.Vec2> point = projector.project(x, y, z);
                    if (point.isEmpty()) {
                        continue;
                    }
                    minX = Math.min(minX, point.get().x());
                    minY = Math.min(minY, point.get().y());
                    maxX = Math.max(maxX, point.get().x());
                    maxY = Math.max(maxY, point.get().y());
                }
            }
        }
        if (minX > maxX || minY > maxY) {
            return Optional.empty();
        }
        double distance = projector.distanceTo(player.getX(), player.getY(), player.getZ());
        return Optional.of(new ScreenBox((int) minX, (int) minY, (int) maxX, (int) maxY,
                RenderUtils.distanceColor((float) distance, range.getFloat())));
    }
}
