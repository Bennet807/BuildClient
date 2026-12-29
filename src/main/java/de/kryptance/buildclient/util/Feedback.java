package de.kryptance.buildclient.util;

import de.kryptance.buildclient.gui.ClientScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Short messages: shown above the hotbar, or at the bottom of the window while it is open. */
public final class Feedback {

    private static String text = "";
    private static long until;

    private Feedback() {
    }

    public static void show(String message) {
        text = message;
        until = System.currentTimeMillis() + 5000;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gui != null && mc.player != null && !(mc.screen instanceof ClientScreen)) {
            mc.gui.setOverlayMessage(Component.literal(message), false);
        }
    }

    public static String current() {
        return System.currentTimeMillis() < until ? text : "";
    }
}
