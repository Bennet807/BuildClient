package de.kryptance.buildclient.test;

import com.replaymod.replay.ReplayModReplay;
import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.gui.ClientScreen;
import de.kryptance.buildclient.module.Module;
import de.kryptance.buildclient.setting.NumberSetting;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;

/** Exports a short video in a completely normal game, without the test framework that fakes the window. */
public final class ExportTest implements ClientModInitializer {

    private interface Step {
        void run(Minecraft mc) throws Exception;
    }

    @Override
    public void onInitializeClient() {
        if (!"export".equals(System.getProperty("buildclient.test"))) {
            return;
        }
        Thread thread = new Thread(this::run, "export test");
        thread.setDaemon(true);
        thread.start();
    }

    private void run() {
        try {
            // An intro mod may play first. Like a player, wait for the title screen (at most a minute).
            for (int i = 0; i < 120 && (Minecraft.getInstance() == null || Minecraft.getInstance().getOverlay() != null
                    || !(Minecraft.getInstance().screen instanceof TitleScreen)); i++) {
                Thread.sleep(500);
            }
            Thread.sleep(3000);
            step("open replay", mc -> {
                File[] files = new File(mc.gameDirectory, "replay_recordings").listFiles((d, n) -> n.endsWith(".mcpr"));
                Arrays.sort(files, Comparator.comparingLong(File::length));
                ReplayModReplay.instance.startReplay(files[files.length - 1]);
            }, 15000);
            step("circle", mc -> {
                mc.player.setXRot(30);
                Module circle = find("Circle camera");
                ((NumberSetting) circle.settings().getFirst()).set(3.0);
                BuildClient.modules().activate(circle);
            }, 1000);
            step("play", mc -> BuildClient.modules().activate(find("Play camera path")), 1500);
            step("stop", mc -> BuildClient.modules().activate(find("Play camera path")), 2000);
            step("press tab", mc -> {
                BuildClient.LOGGER.info("TEST paused, speed {}, screen {}",
                        ReplayModReplay.instance.getReplayHandler().getReplaySender().getReplaySpeed(), mc.screen);
                long window = mc.getWindow().handle();
                var callback = GLFW.glfwSetKeyCallback(window, null);
                GLFW.glfwSetKeyCallback(window, callback);
                callback.invoke(window, GLFW.GLFW_KEY_TAB, 15, GLFW.GLFW_PRESS, 0);
                callback.invoke(window, GLFW.GLFW_KEY_TAB, 15, GLFW.GLFW_RELEASE, 0);
            }, 1500);
            step("check tab", mc -> BuildClient.LOGGER.info("TEST {}: Tab opens the window in a paused replay",
                    mc.screen instanceof ClientScreen ? "ok" : "FAILED"), 500);
            step("delete path", mc -> {
                mc.setScreen(null);
                BuildClient.modules().activate(find("Delete camera path"));
                BuildClient.modules().activate(find("Delete camera path"));
            }, 500);
            step("time-lapse", mc -> {
                ((NumberSetting) find("Time-lapse").settings().getFirst()).set(5.0);
                BuildClient.modules().activate(find("Time-lapse"));
            }, 1000);
            step("export", mc -> BuildClient.modules().activate(find("Export video")), 3000);
            step("render", mc -> {
                var w = mc.getWindow();
                double scale = (double) w.getScreenHeight() / w.getGuiScaledHeight();
                BuildClient.LOGGER.info("TEST window {}x{}, gui scale {}", w.getScreenWidth(), w.getScreenHeight(), scale);
                var move = GLFW.glfwSetCursorPosCallback(w.handle(), null);
                GLFW.glfwSetCursorPosCallback(w.handle(), move);
                var click = GLFW.glfwSetMouseButtonCallback(w.handle(), null);
                GLFW.glfwSetMouseButtonCallback(w.handle(), click);
                move.invoke(w.handle(), w.getScreenWidth() / 2.0, w.getScreenHeight() - 40 * scale);
                click.invoke(w.handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_PRESS, 0);
                click.invoke(w.handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_RELEASE, 0);
            }, 0);
            Thread.sleep(60000);
        } catch (Throwable e) {
            BuildClient.LOGGER.error("TEST FAILED: export test", e);
        }
        BuildClient.LOGGER.info("TEST DONE export");
        Runtime.getRuntime().halt(0);
    }

    private static Module find(String name) {
        return BuildClient.modules().all().stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
    }

    private static void step(String name, Step step, long waitAfter) throws InterruptedException {
        Minecraft mc = Minecraft.getInstance();
        mc.schedule(() -> {
            try {
                BuildClient.LOGGER.info("TEST step {}", name);
                step.run(mc);
            } catch (Throwable e) {
                BuildClient.LOGGER.error("TEST FAILED: {}", name, e);
            }
        });
        Thread.sleep(waitAfter);
    }
}
