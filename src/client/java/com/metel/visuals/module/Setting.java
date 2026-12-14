package com.metel.visuals.module;

import java.util.Arrays;
import java.util.List;

public abstract class Setting<T> {
    private final String name;
    private final String description;
    protected T value;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.value = defaultValue;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public T getValue() {
        return value;
    }

    public void setValue(T value) {
        this.value = value;
    }

    public static final class BooleanSetting extends Setting<Boolean> {
        public BooleanSetting(String name, String description, boolean defaultValue) {
            super(name, description, defaultValue);
        }

        public void toggle() {
            setValue(!getValue());
        }
    }

    public static final class SliderSetting extends Setting<Double> {
        private final double min;
        private final double max;
        private final double step;

        public SliderSetting(String name, String description, double defaultValue, double min, double max, double step) {
            super(name, description, defaultValue);
            this.min = min;
            this.max = max;
            this.step = step;
        }

        public double getMin() {
            return min;
        }

        public double getMax() {
            return max;
        }

        public double getStep() {
            return step;
        }

        @Override
        public void setValue(Double val) {
            double clamped = Math.max(min, Math.min(max, val));
            if (step > 0) {
                clamped = Math.round(clamped / step) * step;
            }
            super.setValue(clamped);
        }
    }

    public static final class ModeSetting extends Setting<String> {
        private final List<String> modes;

        public ModeSetting(String name, String description, String defaultMode, String... modes) {
            super(name, description, defaultMode);
            this.modes = Arrays.asList(modes);
        }

        public List<String> getModes() {
            return modes;
        }

        public void cycle() {
            int idx = modes.indexOf(getValue());
            setValue(modes.get((idx + 1) % modes.size()));
        }

        public void cycleBackward() {
            int idx = modes.indexOf(getValue());
            setValue(modes.get((idx - 1 + modes.size()) % modes.size()));
        }
    }

    public static final class ColorSetting extends Setting<Integer> {
        private static final int[] PALETTE = new int[]{
                0xFF38BDF8, // Ice Cyan
                0xFF60A5FA, // Sky Blue
                0xFF6366F1, // Indigo
                0xFF8B5CF6, // Violet
                0xFFEC4899, // Sakura Pink
                0xFFF43F5E, // Rose
                0xFF10B981, // Emerald
                0xFF2DD4BF, // Mint
                0xFFF59E0B, // Amber
                0xFFFB923C, // Coral
                0xFFE2E8F0, // Silver
                0xFFF8FAFC  // Pure White
        };

        public ColorSetting(String name, String description, int defaultArgb) {
            super(name, description, defaultArgb);
        }

        public static int[] getPalette() {
            return PALETTE;
        }
    }
}
