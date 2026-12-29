package de.kryptance.buildclient;

import com.mojang.blaze3d.platform.InputConstants;
import de.kryptance.buildclient.compat.FreecamBridge;
import de.kryptance.buildclient.compat.IrisBridge;
import de.kryptance.buildclient.compat.LitematicaBridge;
import de.kryptance.buildclient.compat.MiniHudBridge;
import de.kryptance.buildclient.compat.ReplayBridge;
import de.kryptance.buildclient.compat.ReplayState;
import de.kryptance.buildclient.compat.SmallBridges;
import de.kryptance.buildclient.compat.TweakerooBridge;
import de.kryptance.buildclient.feature.Features;
import de.kryptance.buildclient.gui.ClientScreen;
import de.kryptance.buildclient.hud.HudModules;
import de.kryptance.buildclient.hud.HudRenderer;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.obs.Obs;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BuildClient implements ClientModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("BuildClient");

    private static final ModuleManager MODULES = new ModuleManager();
    private static final Config CONFIG = new Config();

    public static KeyMapping openKey;

    public static ModuleManager modules() {
        return MODULES;
    }

    public static Config config() {
        return CONFIG;
    }

    @Override
    public void onInitializeClient() {
        openKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.buildclient.open",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("buildclient", "main"))));

        // A lambda, not a method reference: the bridge class must only load if its mod is there.
        bridge("litematica", () -> LitematicaBridge.register(MODULES));
        bridge("replaymod", () -> ReplayBridge.register(MODULES));
        bridge("minihud", () -> MiniHudBridge.register(MODULES));
        bridge("tweakeroo", () -> TweakerooBridge.register(MODULES));
        bridge("freecam", () -> FreecamBridge.register(MODULES));
        bridge("iris", () -> IrisBridge.register(MODULES));
        bridge("sodium", () -> SmallBridges.Sodium.register(MODULES));
        bridge("fabrishot", () -> SmallBridges.Fabrishot.register(MODULES));
        Obs.register(MODULES);
        Features.register(MODULES);
        HudModules.register(MODULES);

        CONFIG.load();
        HudRenderer.register(MODULES);
        ClientTickEvents.END_CLIENT_TICK.register(BuildClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            CONFIG.save();
            Obs.gameStops();
        });
        LOGGER.info("Build Client ready with {} entries", MODULES.all().size());
    }

    private static void bridge(String modId, Runnable register) {
        if (!FabricLoader.getInstance().isModLoaded(modId)) {
            return;
        }
        try {
            register.run();
        } catch (Exception | LinkageError e) {
            LOGGER.error("Could not connect to {}. Its version probably changed.", modId, e);
        }
    }

    private static void tick(Minecraft mc) {
        if (mc.player != null && mc.level != null) {
            MODULES.tick();
        }
    }

    /** While Replay Mod shows its mouse cursor it counts as an open screen, so the normal key check never runs. */
    public static boolean openFromReplayCursor(Minecraft mc, KeyEvent event) {
        if (mc.screen == null || !openKey.matches(event) && !(CONFIG.openWithTab && mc.options.keyPlayerList.matches(event))
                || !ReplayState.leaveCursorMode()) {
            return false;
        }
        mc.setScreen(new ClientScreen(false));
        return true;
    }

    public static void checkOpenKeys(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        boolean tab = false;
        while (mc.options.keyPlayerList.consumeClick()) {
            tab = true;
        }
        boolean open = false;
        while (openKey.consumeClick()) {
            open = true;
        }
        if (mc.screen == null && (open || tab && CONFIG.openWithTab)) {
            mc.setScreen(new ClientScreen(tab && !open));
        }
    }
}
