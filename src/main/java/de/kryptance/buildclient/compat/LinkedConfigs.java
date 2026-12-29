package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.BuildClient;
import fi.dy.masa.malilib.config.ConfigManager;

import java.util.HashSet;
import java.util.Set;

/** Lets Litematica, MiniHUD and Tweakeroo write their own config files after we changed a switch. */
public final class LinkedConfigs {

    private static final Set<String> CHANGED = new HashSet<>();

    private LinkedConfigs() {
    }

    static void changed(String modId) {
        CHANGED.add(modId);
        // Changed by hotkey, so there is no window that would save on closing.
        if (net.minecraft.client.Minecraft.getInstance().screen == null) {
            saveChanged();
        }
    }

    public static void saveChanged() {
        for (String modId : CHANGED) {
            try {
                ConfigManager.getInstance().onConfigsChanged(modId);
            } catch (Exception | LinkageError e) {
                BuildClient.LOGGER.error("Could not save the settings of {}", modId, e);
            }
        }
        CHANGED.clear();
    }
}
