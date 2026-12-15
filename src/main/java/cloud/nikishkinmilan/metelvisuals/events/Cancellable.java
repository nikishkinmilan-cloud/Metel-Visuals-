package cloud.nikishkinmilan.metelvisuals.events;

/**
 * Implemented by events whose handling can veto further processing.
 * A listener that cancels stops remaining listeners for that event, and the
 * caller (usually a mixin) drops the original action.
 */
public interface Cancellable {
    boolean isCancelled();

    void setCancelled(boolean cancelled);
}
