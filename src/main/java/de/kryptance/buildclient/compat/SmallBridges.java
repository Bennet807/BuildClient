package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ModuleManager;
import net.minecraft.client.Minecraft;

/** Mods that only need one entry. Each has its own class so a missing mod causes no error. */
public final class SmallBridges {

    private SmallBridges() {
    }

    public static final class Sodium {
        public static void register(ModuleManager modules) {
            modules.add(new ActionModule(Category.MODS, "Sodium video", "Opens the video settings.", () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen.createScreen(mc.screen));
            }));
        }
    }

    public static final class Fabrishot {
        public static void register(ModuleManager modules) {
            modules.add(new ActionModule(Category.VIEW, "Big screenshot", "Takes a high resolution screenshot with Fabrishot.", () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(null);
                mc.execute(me.ramidzkh.fabrishot.Fabrishot::startCapture);
            }));
        }
    }
}
