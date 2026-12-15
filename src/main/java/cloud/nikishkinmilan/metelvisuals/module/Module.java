package cloud.nikishkinmilan.metelvisuals.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Base class for every toggleable feature. Subclasses hook the lifecycle
 * callbacks they need; the manager drives ticking and HUD rendering.
 */
public abstract class Module {
    private final String name;
    private final String description;
    private final ModuleCategory category;
    private boolean enabled;

    protected Module(String name, String description, ModuleCategory category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    public final String name() {
        return name;
    }

    public final String description() {
        return description;
    }

    public final ModuleCategory category() {
        return category;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    public final void setEnabled(boolean value) {
        if (enabled == value) {
            return;
        }
        enabled = value;
        if (value) {
            onEnable();
        } else {
            onDisable();
        }
    }

    /** Called once per client tick, regardless of state. */
    public void tick(MinecraftClient client) {
    }

    /** Called every HUD frame while enabled. */
    public void renderHud(DrawContext graphics, MinecraftClient client) {
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }
}
