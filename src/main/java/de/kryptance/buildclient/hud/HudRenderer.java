package de.kryptance.buildclient.hud;

import de.kryptance.buildclient.compat.ReplayState;
import de.kryptance.buildclient.feature.HudLayer;
import de.kryptance.buildclient.gui.HudEditorScreen;
import de.kryptance.buildclient.module.Module;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.obs.Obs;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class HudRenderer {

    private HudRenderer() {
    }

    public static void register(ModuleManager modules) {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("buildclient", "hud"), (graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            // Not in replays: it would describe the camera, not the player, and end up in videos.
            if (mc.player == null || mc.options.hideGui || mc.screen instanceof HudEditorScreen
                    || mc.getDebugOverlay().showDebugScreen() || ReplayState.inReplay() || Obs.cleanPicture()) {
                return;
            }
            for (Module module : modules.all()) {
                if (module instanceof HudLayer layer && modules.isOn(module)) {
                    modules.run(module, () -> layer.render(graphics));
                }
            }
            for (Module module : modules.all()) {
                if (module instanceof HudModule hud && modules.isOn(hud)) {
                    modules.run(module, () -> hud.draw(graphics, hud.box(graphics.guiWidth(), graphics.guiHeight(), false), false));
                }
            }
        });
    }
}
