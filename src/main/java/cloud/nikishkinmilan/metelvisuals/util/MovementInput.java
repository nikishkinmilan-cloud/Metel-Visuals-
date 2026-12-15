package cloud.nikishkinmilan.metelvisuals.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Direction the player is currently steering toward, from the vanilla
 * movement keys. Pure math over key state — no velocity mutation here;
 * movement modules apply the result themselves.
 */
public final class MovementInput {
    private MovementInput() {
    }

    /** Wish-direction vector (horizontal), zero when no keys are held. */
    public static Vec3d wishDirection(MinecraftClient client, ClientPlayerEntity player) {
        GameOptions options = client.options;
        float forward = 0.0f;
        float strafe = 0.0f;
        if (options.forwardKey.isPressed()) {
            forward += 1.0f;
        }
        if (options.backKey.isPressed()) {
            forward -= 1.0f;
        }
        if (options.leftKey.isPressed()) {
            strafe += 1.0f;
        }
        if (options.rightKey.isPressed()) {
            strafe -= 1.0f;
        }
        if (forward == 0.0f && strafe == 0.0f) {
            return Vec3d.ZERO;
        }
        return player.getRotationVector(0.0f, player.getYaw()).multiply(forward)
                .add(player.getRotationVector(0.0f, MathHelper.wrapDegrees(player.getYaw() - 90.0f))
                        .multiply(strafe))
                .normalize();
    }

    /** True when any directional key is held. */
    public static boolean isMoving(MinecraftClient client) {
        GameOptions options = client.options;
        return options.forwardKey.isPressed() || options.backKey.isPressed()
                || options.leftKey.isPressed() || options.rightKey.isPressed();
    }
}
