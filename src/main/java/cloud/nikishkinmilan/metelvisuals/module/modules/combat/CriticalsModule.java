package cloud.nikishkinmilan.metelvisuals.module.modules.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;
import cloud.nikishkinmilan.metelvisuals.util.TargetFinder;

/**
 * Criticals: hops before attacking so hits land as vanilla critical hits.
 * When a target is in range and the player stands on the ground, a short
 * jump is applied — the attack itself stays a normal player action.
 */
public final class CriticalsModule extends Module {
    private final SliderSetting range = addSetting(
            new SliderSetting("Range", "Max trigger distance in blocks", 4.5, 3.0, 6.0, 1));

    public CriticalsModule() {
        super("Criticals", "Hop to land critical hits", ModuleCategory.COMBAT);
    }

    @Subscribe
    public void onTick(TickEvent event) {
        MinecraftClient client = event.client();
        ClientPlayerEntity player = client.player;
        if (player == null || !player.isAlive()) {
            return;
        }
        if (!player.isOnGround() || player.isTouchingWater() || player.isInLava()) {
            return;
        }
        boolean targetInRange = !TargetFinder.playersAndHostiles(client, range.getFloat()).isEmpty();
        if (targetInRange) {
            // Vanilla jump velocity produces the falling state that crits.
            player.setVelocity(player.getVelocity().add(0.0, 0.42, 0.0));
        }
    }
}
