package de.kryptance.buildclient.test;

import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.gui.ClientScreen;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.Module;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Short check of a folder made by the installer. Uses no class of an optional mod, so any of them may be missing. */
public final class InstallTest implements FabricClientGameTest {

    private int problems;

    private void check(boolean ok, String what) {
        if (!ok) {
            problems++;
        }
        BuildClient.LOGGER.info("TEST {}: {}", ok ? "ok" : "FAILED", what);
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        for (String id : List.of("litematica", "minihud", "tweakeroo", "malilib", "replaymod", "freecam", "iris", "sodium", "fabrishot")) {
            BuildClient.LOGGER.info("TEST mod {}: {}", id, FabricLoader.getInstance().isModLoaded(id) ? "installed" : "missing");
        }
        context.runOnClient(mc -> mc.options.renderDistance().set(6));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(100);
            context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
            context.waitTicks(3);
            check(context.computeOnClient(mc -> mc.screen instanceof ClientScreen), "Tab opens the window");
            context.takeScreenshot("install-window");
            context.runOnClient(mc -> mc.setScreen(null));
            context.waitTicks(3);

            // Everything that belongs to this client, OBS left out: open or switch it, let it draw, put it back.
            List<Category> own = List.of(Category.PLACES, Category.TOOLS, Category.PROJECT, Category.HUD);
            for (Module module : BuildClient.modules().all()) {
                if (own.contains(module.category) && context.computeOnClient(mc -> BuildClient.modules().isVisible(module))) {
                    context.runOnClient(mc -> BuildClient.modules().activate(module));
                    context.waitTicks(4);
                    if (!module.isAction()) {
                        context.runOnClient(mc -> BuildClient.modules().activate(module));
                    }
                    context.runOnClient(mc -> mc.setScreen(null));
                    context.waitTicks(1);
                }
            }
        }
        for (Module module : BuildClient.modules().all()) {
            check(!BuildClient.modules().isBroken(module), "works: " + module.id());
        }
        BuildClient.LOGGER.info("TEST DONE with {} problems", problems);
    }
}
