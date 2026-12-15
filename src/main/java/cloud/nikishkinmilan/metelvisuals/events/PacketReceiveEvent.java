package cloud.nikishkinmilan.metelvisuals.events;

import net.minecraft.network.packet.Packet;

/**
 * Fired when a play-packet arrives from the server. Cancelling drops the
 * packet before vanilla processing (used e.g. to soften knockback).
 */
public final class PacketReceiveEvent implements Cancellable {
    private final Packet<?> packet;
    private boolean cancelled;

    public PacketReceiveEvent(Packet<?> packet) {
        this.packet = packet;
    }

    public Packet<?> packet() {
        return packet;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }
}
