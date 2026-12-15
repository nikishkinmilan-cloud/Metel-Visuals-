package cloud.nikishkinmilan.metelvisuals.module.modules.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.joml.Matrix3x2fStack;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

import cloud.nikishkinmilan.metelvisuals.events.RenderHudEvent;
import cloud.nikishkinmilan.metelvisuals.events.RenderWorldEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.Projector;
import cloud.nikishkinmilan.metelvisuals.util.TargetFinder;

/**
 * Nametags: player name plus health and distance above the hitbox, scaled
 * down with distance so far players get smaller tags.
 */
public final class NametagsModule extends Module {
    private static final int PADDING = 3;
    private static final float MIN_SCALE = 0.6f;
    private static final float SCALE_ATTENUATION = 6.0f;

    private final SliderSetting range = addSetting(
            new SliderSetting("Range", "Max draw distance in blocks", 64.0, 8.0, 128.0, 0));
    private final BitmapFont font = new BitmapFont();
    private final List<CapturedTag> capturedTags = new ArrayList<>();

    /** Everything needed to draw one tag during the HUD pass. */
    private record CapturedTag(String text, int color, float x, float y, float scale) {
    }

    public NametagsModule() {
        super("Nametags", "Name, health and distance over players", ModuleCategory.RENDER);
    }

    @Subscribe
    public void onRenderWorld(RenderWorldEvent event) {
        capturedTags.clear();
        Projector projector = event.projector();
        for (TargetFinder.Target<PlayerEntity> target :
                TargetFinder.players(MinecraftClient.getInstance(), range.getFloat())) {
            captureTag(projector, target.entity()).ifPresent(capturedTags::add);
        }
    }

    @Subscribe
    public void onRenderHud(RenderHudEvent event) {
        DrawContext graphics = event.graphics();
        Matrix3x2fStack matrices = graphics.getMatrices();
        for (CapturedTag tag : capturedTags) {
            int halfWidth = font.width(tag.text()) / 2 + PADDING;
            int height = BitmapFont.CELL_HEIGHT + PADDING * 2;
            matrices.pushMatrix();
            matrices.translate(tag.x(), tag.y());
            matrices.scale(tag.scale(), tag.scale());
            graphics.fill(-halfWidth, -height, halfWidth, 0, 0xC0101826);
            font.draw(graphics, tag.text(), -font.width(tag.text()) / 2, -height + PADDING, tag.color());
            matrices.popMatrix();
        }
        capturedTags.clear();
    }

    private Optional<CapturedTag> captureTag(Projector projector, PlayerEntity player) {
        // Anchor slightly above the hitbox so the tag never overlaps the ESP box.
        Box box = player.getBoundingBox();
        double tagY = box.maxY + 0.3;
        Optional<Projector.Vec2> anchor = projector.project(player.getX(), tagY, player.getZ());
        if (anchor.isEmpty()) {
            return Optional.empty();
        }

        double distance = projector.distanceTo(player.getX(), player.getY(), player.getZ());
        int health = Math.round(player.getHealth());
        String text = player.getName().getString() + " [" + health + "hp, "
                + String.format(Locale.ROOT, "%.1fm", distance) + "]";
        // Tags shrink with distance but never below MIN_SCALE, staying readable.
        float scale = Math.max(MIN_SCALE, 1.0f - (float) distance / (SCALE_ATTENUATION * range.getFloat()));
        return Optional.of(new CapturedTag(text, healthColor(player),
                anchor.get().x(), anchor.get().y(), scale));
    }

    /** Green when healthy, red when low. */
    private static int healthColor(PlayerEntity player) {
        float fraction = player.getHealth() / player.getMaxHealth();
        int green = Math.round(240 * Math.clamp(fraction, 0.0f, 1.0f));
        int red = Math.round(240 * Math.clamp(1.0f - fraction, 0.0f, 1.0f));
        return 0xFF000000 | (red << 16) | (green << 8) | 80;
    }
}
