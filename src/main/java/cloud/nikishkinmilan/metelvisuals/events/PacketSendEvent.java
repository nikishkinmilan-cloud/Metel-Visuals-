package cloud.nikishkinmilan.metelvisuals.events;

import net.minecraft.network.packet.Packet;

/**
 * Fired when the client is about to send a play-packet to the server.
 * Cancelling drops the outgoing packet entirely.
 */
public final class PacketSendEvent implements Cancellable {
    private final Packet<?> packet;
    private boolean cancelled;

    public PacketSendEvent(Packet<?> packet) {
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
