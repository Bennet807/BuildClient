package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.LinkedToggle;
import de.kryptance.buildclient.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.xolt.freecam.Freecam;
import net.xolt.freecam.config.gui.ConfigScreenProvider;

public final class FreecamBridge {

    private FreecamBridge() {
    }

    public static void register(ModuleManager modules) {
        modules.add(new LinkedToggle(Category.VIEW, "Freecam",
                "Fly the camera around your build without moving. Many other servers forbid this.",
                Freecam::isEnabled, on -> Freecam.toggle())).visibleWhen(() -> !ReplayState.inReplay());
        modules.add(new ActionModule(Category.MODS, "Freecam", "Opens the Freecam settings.", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(ConfigScreenProvider.provider().getConfigScreen(mc.screen));
        }));
    }
}
