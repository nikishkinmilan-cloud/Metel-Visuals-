package cloud.nikishkinmilan.metelvisuals.module.modules.movement;

import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;

/**
 * NoSlow: removes the movement penalty while eating, drawing a bow or
 * blocking with a shield. The actual behavior change lives in
 * {@code NoSlowMixin}, which scopes a redirect to the movement-input
 * slowdown inside {@code ClientPlayerEntity}.
 */
public final class NoSlowModule extends Module {
    public NoSlowModule() {
        super("NoSlow", "No movement penalty while using items", ModuleCategory.MOVEMENT);
    }
}
