package cloud.nikishkinmilan.metelvisuals.module.settings;

import java.util.Locale;

import com.google.gson.JsonObject;

/**
 * Numeric slider setting. {@code decimals} controls the display precision
 * (0 renders as an integer slider).
 */
public final class SliderSetting extends Setting {
    private final double minimum;
    private final double maximum;
    private final int decimals;
    private double value;

    public SliderSetting(String name, String description, double defaultValue,
            double minimum, double maximum, int decimals) {
        super(name, description);
        this.minimum = minimum;
        this.maximum = maximum;
        this.decimals = decimals;
        this.value = defaultValue;
    }

    public double get() {
        return value;
    }

    public int getInt() {
        return (int) Math.round(value);
    }

    public float getFloat() {
        return (float) value;
    }

    public double minimum() {
        return minimum;
    }

    public double maximum() {
        return maximum;
    }

    public int decimals() {
        return decimals;
    }

    /** Clamps and stores the new value; used by slider dragging. */
    public void set(double newValue) {
        value = Math.clamp(newValue, minimum, maximum);
    }

    @Override
    public String displayValue() {
        if (decimals == 0) {
            return String.valueOf(getInt());
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    @Override
    public void save(JsonObject object) {
        object.addProperty(name(), value);
    }

    @Override
    public void load(JsonObject object) {
        if (object.has(name()) && object.get(name()).isJsonPrimitive()) {
            set(object.get(name()).getAsDouble());
        }
    }
}
