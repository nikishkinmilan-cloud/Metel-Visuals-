package cloud.nikishkinmilan.metelvisuals.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Shared target collection for ESP rendering and combat modules. Pure
 * filtering over the client world; performs no attacks or state changes.
 */
public final class TargetFinder {
    /** Maximum scan radius any caller uses, so huge sliders stay bounded. */
    private static final double MAX_RANGE = 256.0;

    private TargetFinder() {
    }

    /** Result of a target scan: the entity plus the eye-to-eye distance. */
    public record Target<T extends LivingEntity>(T entity, double distance) {
    }

    /** Other players within {@code range} blocks, nearest first. */
    public static List<Target<PlayerEntity>> players(MinecraftClient client, double range) {
        return scan(client, range, PlayerEntity.class);
    }

    /**
     * Players plus hostile monsters within range, nearest first — used by
     * combat modules in "All" targeting mode.
     */
    public static List<Target<? extends LivingEntity>> playersAndHostiles(MinecraftClient client, double range) {
        List<Target<? extends LivingEntity>> merged = new ArrayList<>();
        merged.addAll(scan(client, range, PlayerEntity.class));
        merged.addAll(scan(client, range, HostileEntity.class));
        merged.sort(Comparator.comparingDouble(Target::distance));
        return merged;
    }

    private static <T extends LivingEntity> List<Target<T>> scan(MinecraftClient client, double range,
            Class<T> type) {
        ClientPlayerEntity self = client.player;
        ClientWorld world = client.world;
        if (self == null || world == null) {
            return List.of();
        }
        double clampedRange = Math.clamp(range, 0.0, MAX_RANGE);
        Box searchArea = self.getBoundingBox().expand(clampedRange);
        return world.getEntitiesByClass(type, searchArea,
                        entity -> entity.isAlive() && entity != self).stream()
                .map(entity -> new Target<>(entity, self.getEyePos().distanceTo(entity.getEyePos())))
                .sorted(Comparator.comparingDouble(Target::distance))
                .toList();
    }

    /** Checks the target is inside the aim cone of {@code maxFovDegrees}. */
    public static boolean withinFov(ClientPlayerEntity player, LivingEntity target, double maxFovDegrees) {
        Vec3d toTarget = target.getEyePos().subtract(player.getEyePos());
        // Minecraft yaw is 0 at +Z and grows clockwise when viewed from above.
        double targetYaw = Math.toDegrees(Math.atan2(-toTarget.x, toTarget.z));
        double yawDiff = Math.abs(MathHelper.wrapDegrees(targetYaw - player.getYaw()));
        return yawDiff <= maxFovDegrees;
    }
}
