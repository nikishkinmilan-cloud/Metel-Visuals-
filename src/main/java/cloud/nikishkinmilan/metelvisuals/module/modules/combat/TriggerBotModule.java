package cloud.nikishkinmilan.metelvisuals.module.modules.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;

/**
 * TriggerBot: attacks whatever entity is directly under the crosshair as
 * soon as the attack cooldown allows.
 */
public final class TriggerBotModule extends Module {
    private final SliderSetting cooldownThreshold = addSetting(
            new SliderSetting("Cooldown", "Attack when the cooldown is at least this charged, %", 100, 20, 100, 0));

    public TriggerBotModule() {
        super("TriggerBot", "Attack whatever is under the crosshair", ModuleCategory.COMBAT);
    }

    @Subscribe
    public void onTick(TickEvent event) {
        MinecraftClient client = event.client();
        ClientPlayerEntity player = client.player;
        if (player == null || !player.isAlive() || client.crosshairTarget == null) {
            return;
        }
        if (client.crosshairTarget.getType() != HitResult.Type.ENTITY) {
            return;
        }

        Entity target = ((EntityHitResult) client.crosshairTarget).getEntity();
        if (target == player || !(target instanceof LivingEntity) || !target.isAlive()) {
            return;
        }
        float required = cooldownThreshold.getInt() / 100.0f;
        if (player.getAttackCooldownProgress(0.0f) >= required) {
            client.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
        }
    }
}
