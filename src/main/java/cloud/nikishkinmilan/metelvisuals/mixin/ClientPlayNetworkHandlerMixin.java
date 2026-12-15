package cloud.nikishkinmilan.metelvisuals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;

import cloud.nikishkinmilan.metelvisuals.MetelVisualsClient;
import cloud.nikishkinmilan.metelvisuals.events.PacketReceiveEvent;
import cloud.nikishkinmilan.metelvisuals.events.PacketSendEvent;

/**
 * Exposes the network path to the event bus: outgoing play-packets fire
 * {@link PacketSendEvent}, and the incoming packets that apply knockback to
 * the local player fire {@link PacketReceiveEvent} so Velocity can soften
 * them.
 */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "sendPacket(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void metelvisuals$onSendPacket(Packet<?> packet, CallbackInfo ci) {
        PacketSendEvent event = new PacketSendEvent(packet);
        MetelVisualsClient.bus().post(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "onEntityVelocityUpdate", at = @At("HEAD"), cancellable = true)
    private void metelvisuals$onEntityVelocityUpdate(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        PacketReceiveEvent event = new PacketReceiveEvent(packet);
        MetelVisualsClient.bus().post(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "onExplosion", at = @At("HEAD"), cancellable = true)
    private void metelvisuals$onExplosion(ExplosionS2CPacket packet, CallbackInfo ci) {
        PacketReceiveEvent event = new PacketReceiveEvent(packet);
        MetelVisualsClient.bus().post(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }
}
