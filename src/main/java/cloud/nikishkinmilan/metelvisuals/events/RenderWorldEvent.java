package cloud.nikishkinmilan.metelvisuals.events;

import cloud.nikishkinmilan.metelvisuals.util.Projector;

/**
 * Fired at the end of main world rendering. Carries the frame projector for
 * turning world-space positions into screen-space coordinates.
 */
public record RenderWorldEvent(Projector projector) {
}
