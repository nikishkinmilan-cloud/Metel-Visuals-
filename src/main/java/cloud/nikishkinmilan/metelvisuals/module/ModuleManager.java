package cloud.nikishkinmilan.metelvisuals.module;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import cloud.nikishkinmilan.metelvisuals.module.modules.combat.AutoTotemModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.combat.CriticalsModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.combat.KillAuraModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.combat.TriggerBotModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.misc.ArrayListModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.misc.FpsCounterModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.misc.FullbrightModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.misc.NotificationsModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.misc.WatermarkModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.movement.FlyModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.movement.NoFallModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.movement.NoSlowModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.movement.SprintModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.movement.SpeedModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.movement.VelocityModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.render.ItemEspModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.render.NametagsModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.render.PlayerEspModule;
import cloud.nikishkinmilan.metelvisuals.module.modules.render.TracersModule;

/**
 * Registry for all modules plus the toggle-notification fan-out used by the
 * HUD ArrayList and Notifications modules.
 */
public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();
    private final List<Consumer<Module>> toggleListeners = new ArrayList<>();
    private boolean dirty;

    public void registerDefaults() {
        // Render
        register(new PlayerEspModule());
        register(new NametagsModule());
        register(new TracersModule());
        register(new ItemEspModule());
        // Movement
        register(new SprintModule());
        register(new FlyModule());
        register(new SpeedModule());
        register(new NoFallModule());
        register(new NoSlowModule());
        register(new VelocityModule());
        // Combat
        register(new KillAuraModule());
        register(new CriticalsModule());
        register(new TriggerBotModule());
        register(new AutoTotemModule());
        // Misc / HUD
        register(new WatermarkModule());
        register(new FpsCounterModule());
        register(new ArrayListModule());
        register(new NotificationsModule());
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

    public Optional<Module> byName(String name) {
        return modules.stream().filter(module -> module.name().equalsIgnoreCase(name)).findFirst();
    }

    /** Convenience check for mixins that gate vanilla behavior on a module. */
    public boolean isEnabled(String name) {
        return byName(name).filter(Module::isEnabled).isPresent();
    }

    /** Delivers toggle notifications to HUD listeners (ArrayList, toasts). */
    public void onModuleToggled(Module module) {
        dirty = true;
        toggleListeners.forEach(listener -> listener.accept(module));
    }

    public void addToggleListener(Consumer<Module> listener) {
        toggleListeners.add(listener);
    }

    public void removeToggleListener(Consumer<Module> listener) {
        toggleListeners.remove(listener);
    }

    public void markDirty() {
        dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }
}
