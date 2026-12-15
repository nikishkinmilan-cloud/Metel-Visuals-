package cloud.nikishkinmilan.metelvisuals.module;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.module.modules.FpsCounterModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.FullbrightModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.WatermarkModule;

/**
 * Registry and fan-out point for all modules.
 */
public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void registerDefaults() {
        register(new WatermarkModule());
        register(new FpsCounterModule());
        register(new FullbrightModule());
    }

    public void register(Module module) {
        modules.add(module);
    }

    public List<Module> all() {
        return List.copyOf(modules);
    }

    public List<Module> byCategory(ModuleCategory category) {
        return modules.stream()
                .filter(module -> module.category() == category)
                .toList();
    }

    public void tick(MinecraftClient client) {
        for (Module module : modules) {
            module.tick(client);
        }
    }

    /** Renders every enabled module's HUD contribution, in registration order. */
    public void renderHud(DrawContext graphics, MinecraftClient client) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                module.renderHud(graphics, client);
            }
        }
    }
}
