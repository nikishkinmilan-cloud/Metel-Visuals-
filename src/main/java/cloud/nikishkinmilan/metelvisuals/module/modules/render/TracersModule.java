package cloud.nikishkinmilan.metelvisuals.module.modules.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;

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
 * Tracers: screen-space lines from the bottom-center of the view to every
 * player within range, colored by distance.
 */
public final class TracersModule extends Module {
    private final SliderSetting range = addSetting(
            new SliderSetting("Range", "Max draw distance in blocks", 64.0, 8.0, 128.0, 0));
    private final List<CapturedTracer> capturedTracers = new ArrayList<>();

    /** Line endpoint computed during world render, drawn during HUD. */
    private record CapturedTracer(int x, int y, int color) {
    }

    public TracersModule() {
        super("Tracers", "Lines pointing at players", ModuleCategory.RENDER);
    }

    @Subscribe
    public void onRenderWorld(RenderWorldEvent event) {
        capturedTracers.clear();
        Projector projector = event.projector();
        for (TargetFinder.Target<PlayerEntity> target :
                TargetFinder.players(MinecraftClient.getInstance(), range.getFloat())) {
            captureTracer(projector, target.entity()).ifPresent(capturedTracers::add);
        }
    }

    @Subscribe
    public void onRenderHud(RenderHudEvent event) {
        DrawContext graphics = event.graphics();
        // Lines start at the bottom-center of the screen (crosshair column).
        int startX = graphics.getScaledWindowWidth() / 2;
        int startY = graphics.getScaledWindowHeight();
        for (CapturedTracer tracer : capturedTracers) {
            RenderUtils.drawLine(graphics, startX, startY, tracer.x(), tracer.y(), tracer.color());
        }
        capturedTracers.clear();
    }

    private Optional<CapturedTracer> captureTracer(Projector projector, PlayerEntity player) {
        Optional<Projector.Vec2> point = projector.project(player.getX(), player.getY(), player.getZ());
        if (point.isEmpty()) {
            return Optional.empty();
        }
        double distance = projector.distanceTo(player.getX(), player.getY(), player.getZ());
        return Optional.of(new CapturedTracer(point.get().xi(), point.get().yi(),
                RenderUtils.distanceColor((float) distance, range.getFloat())));
    }
}
