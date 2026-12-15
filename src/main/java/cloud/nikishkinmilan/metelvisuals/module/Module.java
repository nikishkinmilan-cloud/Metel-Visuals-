package cloud.nikishkinmilan.metelvisuals.module;

import java.util.ArrayList;
import java.util.List;

import cloud.nikishkinmilan.metelvisuals.MetelVisualsClient;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.module.settings.Setting;

/**
 * Base class for every toggleable feature. While enabled the module is
 * subscribed to the event bus, so {@link Subscribe} methods receive game
 * events; disabling unsubscribes it. Settings and the key bind are declared
 * by subclasses via {@link #addSetting}.
 */
public abstract class Module {
    private final String name;
    private final String description;
    private final ModuleCategory category;
    private final List<Setting> settings = new ArrayList<>();
    private boolean enabled;
    private int keyBind;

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
            MetelVisualsClient.bus().register(this);
            onEnable();
        } else {
            onDisable();
            MetelVisualsClient.bus().unregister(this);
        }
        MetelVisualsClient.modules().onModuleToggled(this);
    }

    /** GLFW keycode that toggles this module outside the GUI, 0 = none. */
    public final int keyBind() {
        return keyBind;
    }

    public final void setKeyBind(int keyBind) {
        this.keyBind = keyBind;
        MetelVisualsClient.modules().markDirty();
    }

    public final List<Setting> settings() {
        return List.copyOf(settings);
    }

    protected final <S extends Setting> S addSetting(S setting) {
        settings.add(setting);
        MetelVisualsClient.modules().markDirty();
        return setting;
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }
}
