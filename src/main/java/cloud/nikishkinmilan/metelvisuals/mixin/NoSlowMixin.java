package cloud.nikishkinmilan.metelvisuals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.network.ClientPlayerEntity;

import cloud.nikishkinmilan.metelvisuals.MetelVisualsClient;

/**
 * Removes the item-use movement penalty for the local player when NoSlow is
 * enabled. Scoped to {@code applyMovementSpeedFactors} — the only call site
 * of {@code isUsingItem} inside it — so item usage logic itself (eating
 * progress, bow charge) is untouched.
 */
@Mixin(ClientPlayerEntity.class)
public abstract class NoSlowMixin {
    @Redirect(
            method = "applyMovementSpeedFactors",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"))
    private boolean metelvisuals$noSlow(ClientPlayerEntity player) {
        if (MetelVisualsClient.modules().isEnabled("NoSlow")) {
            return false;
        }
        return player.isUsingItem();
    }
}
