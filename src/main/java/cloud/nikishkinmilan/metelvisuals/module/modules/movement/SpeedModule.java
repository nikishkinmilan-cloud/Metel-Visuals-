package cloud.nikishkinmilan.metelvisuals.module.modules.movement;

import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.ModeSetting;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.MovementInput;

/**
 * Ground speed boost with two modes: "Motion" multiplies the walking speed
 * while on the ground; "Lommy" hops and preserves the horizontal momentum of
 * a jump, producing a bhop-style movement.
 */
public final class SpeedModule extends Module {
    private final ModeSetting mode = addSetting(new ModeSetting(
            "Mode", "Speed style", List.of("Motion", "Lommy"), 0));
    private final SliderSetting multiplier = addSetting(
            new SliderSetting("Multiplier", "Horizontal speed multiplier", 1.3, 1.0, 2.5, 1));

    public SpeedModule() {
        super("Speed", "Move faster on the ground", ModuleCategory.MOVEMENT);
    }

    @Subscribe
    public void onTick(TickEvent event) {
        MinecraftClient client = event.client();
        ClientPlayerEntity player = client.player;
        if (player == null || !MovementInput.isMoving(client)) {
            return;
        }

        Vec3d velocity = player.getVelocity();
        double boost = multiplier.get();
        if (mode.is("Motion")) {
            if (player.isOnGround()) {
                player.setVelocity(velocity.x * boost, velocity.y, velocity.z * boost);
            }
        } else if (mode.is("Lommy")) {
            // Hop: jumping while grounded; in the air the horizontal momentum
            // decays much slower than vanilla friction.
            if (player.isOnGround()) {
                player.setVelocity(velocity.x * boost, 0.42, velocity.z * boost);
            } else {
                player.setVelocity(velocity.x * 0.99, velocity.y, velocity.z * 0.99);
            }
        }
    }
}
