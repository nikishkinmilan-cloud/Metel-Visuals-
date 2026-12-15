package cloud.nikishkinmilan.metelvisuals.module.modules.combat;

import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.ModeSetting;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.TargetFinder;

/**
 * KillAura: automatically attacks the nearest valid target. Targets are
 * picked by distance with a FOV cone; the look angles rotate smoothly
 * toward the target and attacks respect the vanilla attack cooldown.
 */
public final class KillAuraModule extends Module {
    /** Attack only when the cooldown is at least this far charged. */
    private static final float ATTACK_COOLDOWN_THRESHOLD = 0.9f;
    /** Maximum aim change per tick, in degrees. */
    private static final float MAX_ROTATION_STEP = 30.0f;

    private final SliderSetting range = addSetting(
            new SliderSetting("Range", "Max attack distance in blocks", 4.5, 3.0, 6.0, 1));
    private final SliderSetting fov = addSetting(
            new SliderSetting("FOV", "Targeting cone half-angle, degrees", 90, 10, 180, 0));
    private final ModeSetting targeting = addSetting(new ModeSetting(
            "Targets", "Who to attack", List.of("Players", "All"), 0));

    public KillAuraModule() {
        super("KillAura", "Attack the nearest valid target automatically", ModuleCategory.COMBAT);
    }

    @Subscribe
    public void onTick(TickEvent event) {
        MinecraftClient client = event.client();
        ClientPlayerEntity player = client.player;
        if (player == null || !player.isAlive()) {
            return;
        }

        LivingEntity target = pickTarget(client, player);
        if (target == null) {
            return;
        }

        rotateToward(player, target);
        if (player.getAttackCooldownProgress(0.0f) >= ATTACK_COOLDOWN_THRESHOLD) {
            client.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    /** Nearest entity inside the range and FOV cone, or null. */
    private LivingEntity pickTarget(MinecraftClient client, ClientPlayerEntity player) {
        List<? extends TargetFinder.Target<? extends LivingEntity>> candidates = targeting.is("Players")
                ? TargetFinder.players(client, range.getFloat())
                : TargetFinder.playersAndHostiles(client, range.getFloat());
        for (TargetFinder.Target<? extends LivingEntity> target : candidates) {
            if (TargetFinder.withinFov(player, target.entity(), fov.get())) {
                return target.entity();
            }
        }
        return null;
    }

    /** Smoothly rotates the player's look angles toward the target. */
    private void rotateToward(ClientPlayerEntity player, LivingEntity target) {
        Vec3d toTarget = target.getEyePos().subtract(player.getEyePos());
        double targetYaw = Math.toDegrees(Math.atan2(-toTarget.x, toTarget.z));
        double targetPitch = Math.toDegrees(-Math.atan2(toTarget.y,
                Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z)));

        player.setYaw(player.getYaw() + (float) MathHelper.clamp(
                MathHelper.wrapDegrees(targetYaw - player.getYaw()), -MAX_ROTATION_STEP, MAX_ROTATION_STEP));
        player.setPitch(player.getPitch() + (float) MathHelper.clamp(
                MathHelper.wrapDegrees(targetPitch - player.getPitch()), -MAX_ROTATION_STEP, MAX_ROTATION_STEP));
    }
}
