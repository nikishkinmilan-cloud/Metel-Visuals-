package cloud.nikishkinmilan.metelvisuals.module.modules.movement;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import cloud.nikishkinmilan.metelvisuals.events.PlayerMoveEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;

/**
 * NoFall: while falling toward solid ground, tells the server the player is
 * already standing once the fall exceeds the configured height, which resets
 * the server's fall-distance tracking and prevents fall damage.
 */
public final class NoFallModule extends Module {
    /** How close to the ground the landing packet is sent, in blocks. */
    private static final double GROUND_DETECT_DISTANCE = 0.6;

    private final SliderSetting minimumHeight = addSetting(
            new SliderSetting("Min height", "Fall height before protection kicks in", 3.0, 1.0, 10.0, 0));

    public NoFallModule() {
        super("NoFall", "No fall damage", ModuleCategory.MOVEMENT);
    }

    @Subscribe
    public void onPlayerMove(PlayerMoveEvent event) {
        ClientPlayerEntity player = event.player();
        if (player.isOnGround() || player.fallDistance < minimumHeight.getFloat()) {
            return;
        }
        if (!isCloseToGround(player)) {
            return;
        }

        Vec3d pos = player.getEntityPos();
        // Position + on-ground status in one packet: the server resets fall
        // tracking exactly like a normal landing.
        player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                pos.x, pos.y, pos.z, true, false));
        player.fallDistance = 0.0f;
    }

    private boolean isCloseToGround(ClientPlayerEntity player) {
        Vec3d eye = player.getEyePos();
        Vec3d down = eye.add(0.0, -player.getHeight() / 2.0 - GROUND_DETECT_DISTANCE, 0.0);
        BlockHitResult hit = player.getEntityWorld().raycast(new RaycastContext(
                eye, down, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        return hit.getType() != HitResult.Type.MISS;
    }
}
