package de.kryptance.buildclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * A setting holding a packed ARGB color (0xAARRGGBB).
 */
public class ColorSetting extends Setting<Integer> {

    public ColorSetting(String name, String description, int defaultArgb) {
        super(name, description, defaultArgb);
    }

    public int argb() {
        return get();
    }

    public int alpha() {
        return (get() >> 24) & 0xFF;
    }

    public int red() {
        return (get() >> 16) & 0xFF;
    }

    public int green() {
        return (get() >> 8) & 0xFF;
    }

    public int blue() {
        return get() & 0xFF;
    }

    public static int pack(int a, int r, int g, int b) {
        return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    @Override
    public JsonElement toJson() {
        // Store as a hex string for readability in the config file.
        return new JsonPrimitive(String.format("#%08X", get()));
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json == null || !json.isJsonPrimitive()) {
            return;
        }
        String raw = json.getAsString().replace("#", "");
        try {
            set((int) Long.parseLong(raw, 16));
        } catch (NumberFormatException ignored) {
            // keep current value on malformed input
        }
    }
}
