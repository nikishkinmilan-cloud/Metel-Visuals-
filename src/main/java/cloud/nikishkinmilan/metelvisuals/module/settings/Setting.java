package cloud.nikishkinmilan.metelvisuals.module.settings;

import com.google.gson.JsonObject;

/**
 * Base class for module settings. Each setting owns its name (used as the
 * config key and GUI label) and serializes itself to JSON.
 */
public abstract class Setting {
    private final String name;
    private final String description;

    protected Setting(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public final String name() {
        return name;
    }

    public final String description() {
        return description;
    }

    /** Current value rendered as short GUI text (e.g. "4.5" or "Motion"). */
    public abstract String displayValue();

    public abstract void save(JsonObject object);

    public abstract void load(JsonObject object);
}
