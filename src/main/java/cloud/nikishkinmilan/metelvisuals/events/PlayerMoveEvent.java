package cloud.nikishkinmilan.metelvisuals.events;

import net.minecraft.client.network.ClientPlayerEntity;

/**
 * Fired at the start of the local player's tick, before movement physics.
 * Listeners may adjust velocity or fall state; cancelling skips the tick's
 * movement bookkeeping (rarely useful — prefer adjusting the player instead).
 */
public final class PlayerMoveEvent implements Cancellable {
    private final ClientPlayerEntity player;
    private boolean cancelled;

    public PlayerMoveEvent(ClientPlayerEntity player) {
        this.player = player;
    }

    public ClientPlayerEntity player() {
        return player;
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
