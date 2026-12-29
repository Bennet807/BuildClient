package de.kryptance.buildclient.setting;

import com.google.gson.JsonElement;

import java.util.function.Supplier;

/**
 * Base class for a single configurable value on a {@link de.kryptance.buildclient.module.Module}.
 *
 * <p>Settings know how to (de)serialize themselves to JSON so the config
 * can persist them generically without knowing concrete types.
 *
 * @param <T> the value type
 */
public abstract class Setting<T> {

    private final String name;
    private final String description;
    private final T defaultValue;
    private T value;

    /** Optional gate: setting is only shown/active when this returns true. */
    private Supplier<Boolean> visibility = () -> true;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public T get() {
        return value;
    }

    public void set(T value) {
        this.value = value;
    }

    public T defaultValue() {
        return defaultValue;
    }

    public void reset() {
        this.value = defaultValue;
    }

    public boolean visible() {
        return visibility.get();
    }

    public Setting<T> visibleWhen(Supplier<Boolean> condition) {
        this.visibility = condition;
        return this;
    }

    /** Serialize the current value to JSON. */
    public abstract JsonElement toJson();

    /** Restore the value from previously serialized JSON. */
    public abstract void fromJson(JsonElement json);
}
