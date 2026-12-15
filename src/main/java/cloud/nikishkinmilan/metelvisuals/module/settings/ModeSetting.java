package cloud.nikishkinmilan.metelvisuals.module.settings;

import java.util.List;

import com.google.gson.JsonObject;

/** Cyclic mode list setting; clicking the row advances to the next mode. */
public final class ModeSetting extends Setting {
    private final List<String> modes;
    private int index;

    public ModeSetting(String name, String description, List<String> modes, int defaultIndex) {
        super(name, description);
        this.modes = List.copyOf(modes);
        this.index = Math.clamp(defaultIndex, 0, this.modes.size() - 1);
    }

    public String get() {
        return modes.get(index);
    }

    public boolean is(String mode) {
        return get().equalsIgnoreCase(mode);
    }

    public void cycle() {
        index = (index + 1) % modes.size();
    }

    @Override
    public String displayValue() {
        return get();
    }

    @Override
    public void save(JsonObject object) {
        object.addProperty(name(), get());
    }

    @Override
    public void load(JsonObject object) {
        if (object.has(name()) && object.get(name()).isJsonPrimitive()) {
            String value = object.get(name()).getAsString();
            for (int i = 0; i < modes.size(); i++) {
                if (modes.get(i).equalsIgnoreCase(value)) {
                    index = i;
                    return;
                }
            }
        }
    }
}
