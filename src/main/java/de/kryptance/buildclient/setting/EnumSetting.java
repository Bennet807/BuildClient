package de.kryptance.buildclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * A setting that cycles through the constants of an enum.
 *
 * @param <E> the enum type
 */
public class EnumSetting<E extends Enum<E>> extends Setting<E> {

    private final E[] values;

    public EnumSetting(String name, String description, E defaultValue) {
        super(name, description, defaultValue);
        this.values = defaultValue.getDeclaringClass().getEnumConstants();
    }

    /** Advance to the next constant, wrapping around. */
    public void cycle() {
        int next = (get().ordinal() + 1) % values.length;
        set(values[next]);
    }

    public E[] options() {
        return values;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get().name());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json == null || !json.isJsonPrimitive()) {
            return;
        }
        String name = json.getAsString();
        for (E candidate : values) {
            if (candidate.name().equals(name)) {
                set(candidate);
                return;
            }
        }
    }
}
