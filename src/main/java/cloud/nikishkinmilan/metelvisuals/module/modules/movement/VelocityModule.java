package cloud.nikishkinmilan.metelvisuals.module.modules.movement;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.math.Vec3d;

import cloud.nikishkinmilan.metelvisuals.events.PacketReceiveEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;

/**
 * Velocity: scales knockback applied to the local player. Incoming velocity
 * and explosion packets are dropped and replaced with a reduced version per
 * the horizontal/vertical percent sliders (0% = no knockback).
 */
public final class VelocityModule extends Module {
    private final SliderSetting horizontal = addSetting(
            new SliderSetting("Horizontal", "Horizontal knockback kept, %", 0, 0, 100, 0));
    private final SliderSetting vertical = addSetting(
            new SliderSetting("Vertical", "Vertical knockback kept, %", 0, 0, 100, 0));

    public VelocityModule() {
        super("Velocity", "Reduce knockback taken", ModuleCategory.MOVEMENT);
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.getNetworkHandler() == null) {
            return;
        }

        if (event.packet() instanceof EntityVelocityUpdateS2CPacket velocity
                && velocity.getEntityId() == player.getId()) {
            event.setCancelled(true);
            player.setVelocityClient(scale(velocity.getVelocity()));
        } else if (event.packet() instanceof ExplosionS2CPacket explosion
                && explosion.playerKnockback().isPresent()) {
            event.setCancelled(true);
            // Explosion knockback adds on top of the current velocity.
            Vec3d scaled = player.getVelocity().add(scale(explosion.playerKnockback().get()));
            player.setVelocityClient(scaled);
        }
    }

    private Vec3d scale(Vec3d velocity) {
        double h = horizontal.get() / 100.0;
        double v = vertical.get() / 100.0;
        return new Vec3d(velocity.x * h, velocity.y * v, velocity.z * h);
    }
}
