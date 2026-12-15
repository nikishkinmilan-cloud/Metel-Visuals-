package cloud.nikishkinmilan.metelvisuals.module.settings;

import com.google.gson.JsonObject;

/** Boolean toggle setting rendered as an on/off row. */
public final class BooleanSetting extends Setting {
    private boolean value;

    public BooleanSetting(String name, String description, boolean defaultValue) {
        super(name, description);
        this.value = defaultValue;
    }

    public boolean get() {
        return value;
    }

    public void set(boolean value) {
        this.value = value;
    }

    public void toggle() {
        value = !value;
    }

    @Override
    public String displayValue() {
        return value ? "ON" : "OFF";
    }

    @Override
    public void save(JsonObject object) {
        object.addProperty(name(), value);
    }

    @Override
    public void load(JsonObject object) {
        if (object.has(name()) && object.get(name()).isJsonPrimitive()) {
            value = object.get(name()).getAsBoolean();
        }
    }
}
