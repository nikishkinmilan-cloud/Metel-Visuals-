package cloud.nikishkinmilan.metelvisuals.module.modules.movement;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.util.MovementInput;

/**
 * Omni-sprint: keeps the sprint flag on while the player is steering in any
 * direction, not just forward. Uses the vanilla sprint flag, so hunger and
 * sneak rules still apply.
 */
public final class SprintModule extends Module {
    public SprintModule() {
        super("Sprint", "Sprint in every direction", ModuleCategory.MOVEMENT);
    }

    @Subscribe
    public void onTick(TickEvent event) {
        ClientPlayerEntity player = event.client().player;
        if (player == null || !MovementInput.isMoving(event.client())) {
            return;
        }
        if (player.isSneaking() || player.getHungerManager().getFoodLevel() <= 6) {
            return;
        }
        player.setSprinting(true);
    }
}
