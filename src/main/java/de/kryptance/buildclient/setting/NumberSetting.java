package de.kryptance.buildclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * A double-backed numeric setting with min/max bounds and a step increment.
 * Use {@link #getInt()} when an integer is needed.
 */
public class NumberSetting extends Setting<Double> {

    private final double min;
    private final double max;
    private final double step;

    public NumberSetting(String name, String description, double defaultValue,
                         double min, double max, double step) {
        super(name, description, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
    }

    @Override
    public void set(Double value) {
        super.set(clamp(value));
    }

    public int getInt() {
        return (int) Math.round(get());
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public double step() {
        return step;
    }

    /** Maps a 0..1 slider position to the value range, snapping to {@code step}. */
    public void setFromSliderFraction(double fraction) {
        double raw = min + (max - min) * Math.max(0.0, Math.min(1.0, fraction));
        double snapped = min + Math.round((raw - min) / step) * step;
        set(snapped);
    }

    /** Returns the current value as a 0..1 slider position. */
    public double sliderFraction() {
        if (max == min) {
            return 0.0;
        }
        return (get() - min) / (max - min);
    }

    private double clamp(double value) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive()) {
            set(json.getAsDouble());
        }
    }
}
