package cloud.nikishkinmilan.metelvisuals.module.modules.movement;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.MovementInput;

/**
 * Vanilla-style flight: steers with the movement keys and holds altitude
 * with jump/sneak, like creative flight but through explicit velocity. The
 * velocity is re-asserted every tick after physics, which cancels gravity.
 */
public final class FlyModule extends Module {
    private final SliderSetting speed = addSetting(
            new SliderSetting("Speed", "Fly speed in blocks per tick", 0.6, 0.1, 3.0, 1));

    public FlyModule() {
        super("Fly", "Creative-style flight via velocity", ModuleCategory.MOVEMENT);
    }

    @Subscribe
    public void onTick(TickEvent event) {
        ClientPlayerEntity player = event.client().player;
        if (player == null) {
            return;
        }

        MinecraftClient client = event.client();
        float speedValue = speed.getFloat();
        Vec3d wish = MovementInput.wishDirection(client, player);
        player.setVelocity(wish.multiply(speedValue).add(0.0, verticalTarget(client), 0.0));
        // Flight never accumulates fall damage.
        player.fallDistance = 0.0f;
    }

    private double verticalTarget(MinecraftClient client) {
        if (client.options.jumpKey.isPressed()) {
            return speed.getFloat();
        }
        if (client.options.sneakKey.isPressed()) {
            return -speed.getFloat();
        }
        return 0.0;
    }
}
