package cloud.nikishkinmilan.metelvisuals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.network.ClientPlayerEntity;

import cloud.nikishkinmilan.metelvisuals.MetelVisualsClient;
import cloud.nikishkinmilan.metelvisuals.events.PlayerMoveEvent;

/**
 * Fires {@link PlayerMoveEvent} at the head of the local player's tick, so
 * movement modules observe (and adjust) the player before physics run.
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void metelvisuals$onTick(CallbackInfo ci) {
        MetelVisualsClient.bus().post(new PlayerMoveEvent((ClientPlayerEntity) (Object) this));
    }
}
