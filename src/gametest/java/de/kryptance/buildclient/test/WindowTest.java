package de.kryptance.buildclient.test;

import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.compat.LitematicaBridge;
import de.kryptance.buildclient.feature.ChestMemory;
import de.kryptance.buildclient.feature.Palette;
import de.kryptance.buildclient.feature.Photos;
import de.kryptance.buildclient.feature.WorldData;
import de.kryptance.buildclient.gui.ClientScreen;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.Module;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Clicks through the whole client in a real game and takes pictures. */
public final class WindowTest implements FabricClientGameTest {

    private static final List<String> PROBLEMS = new ArrayList<>();

    private ClientGameTestContext context;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        context.getInput().resizeWindow(2560, 1080);
        context.runOnClient(mc -> {
            mc.options.guiScale().set(3);
            mc.options.renderDistance().set(8);
            mc.resizeDisplay();
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("time set 3000");
            world.getServer().runCommand("give @a minecraft:moss_block 64");
            context.waitTicks(400);
            context.waitTicks(60);
            context.takeScreenshot("01-hud");

            tabKey();
            menuInput();
            ownFeatures(world);
            obs();
            photos(world);
            creative(world);
            overlaysAndTweaks();
            blueprint(world);
            otherModScreens();
            recording();
        }
        context.waitTicks(100);
        autoRecord();
        replay();
        finish();
    }

    /** Only the replay part, with the newest recording in the folder. */
    void runReplayTest(ClientGameTestContext context) {
        this.context = context;
        context.waitTicks(40);
        replay();
        finish();
    }

    private void finish() {
        checkBroken();
        for (String problem : PROBLEMS) {
            BuildClient.LOGGER.error("TEST PROBLEM: {}", problem);
        }
        BuildClient.LOGGER.info("TEST DONE with {} problems", PROBLEMS.size());
    }

    private void check(boolean ok, String what) {
        if (!ok) {
            PROBLEMS.add(what);
        }
        BuildClient.LOGGER.info("TEST {}: {}", ok ? "ok" : "FAILED", what);
    }

    private void tabKey() {
        context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.screen instanceof ClientScreen), "Tab opens the window");
        context.takeScreenshot("02-window");

        // Walking must go on while the window is open.
        double before = context.computeOnClient(mc -> mc.player.position().z + mc.player.position().x);
        context.getInput().holdKeyFor(GLFW.GLFW_KEY_W, 20);
        double after = context.computeOnClient(mc -> mc.player.position().z + mc.player.position().x);
        check(Math.abs(after - before) > 1, "walking works with the window open");

        context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.screen == null), "Tab closes the window again");

        context.getInput().holdKeyFor(GLFW.GLFW_KEY_TAB, 15);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.screen == null), "holding Tab is only a quick look");

        context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.screen instanceof ClientScreen), "Right Shift opens the window");
        context.runOnClient(mc -> mc.setScreen(null));
        context.waitTicks(3);
    }

    private static Module find(Category category, String name) {
        return BuildClient.modules().all().stream().filter(m -> m.category == category && m.name.equals(name))
                .findFirst().orElseThrow(() -> new AssertionError("Missing entry " + category + "/" + name));
    }

    private void use(Category category, String name) {
        context.runOnClient(mc -> BuildClient.modules().activate(find(category, name)));
        context.waitTicks(3);
    }

    /** Every switch must really change and change back. */
    private void overlaysAndTweaks() {
        List<Module> switches = BuildClient.modules().all().stream().filter(m -> !m.isAction()
                && (m.category == Category.OVERLAY || m.category == Category.TWEAKS || m.category == Category.VIEW || m.category == Category.HUD)).toList();
        for (Module module : switches) {
            boolean before = context.computeOnClient(mc -> BuildClient.modules().isOn(module));
            use(module.category, module.name);
            boolean changed = context.computeOnClient(mc -> BuildClient.modules().isOn(module)) != before;
            use(module.category, module.name);
            boolean back = context.computeOnClient(mc -> BuildClient.modules().isOn(module)) == before;
            check(changed && back, "switch " + module.id());
        }
        context.runOnClient(mc -> mc.player.setXRot(35));
        context.waitTicks(5);
        use(Category.OVERLAY, "Add shape here");
        use(Category.OVERLAY, "Light levels");
        context.waitTicks(60);
        context.takeScreenshot("03-shape-and-light");
        use(Category.OVERLAY, "Light levels");
        use(Category.OVERLAY, "Show shapes");
    }

    private void blueprint(TestSingleplayerContext world) {
        context.runOnClient(mc -> mc.player.setXRot(25));
        use(Category.BLUEPRINT, "Load blueprint");
        context.waitTicks(5);
        context.getInput().setCursorPos(1100, 135);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.takeScreenshot("04-load-blueprint");
        context.runOnClient(mc -> {
            mc.setScreen(null);
            var files = LitematicaBridge.files();
            check(files.size() > 2, "finds the blueprint files, found " + files.size());
            var blueprint = LitematicaBridge.read(files.stream().filter(f -> f.toString().contains("TreeFarm")).findFirst().orElseThrow());
            check(blueprint != null, "reads a blueprint");
            LitematicaBridge.place(blueprint);
        });
        context.waitTicks(200);
        context.takeScreenshot("05-blueprint-placed");
        // Building the block we look at must change the progress.
        String spot = context.computeOnClient(mc -> {
            var pos = de.kryptance.buildclient.util.Look.hit(64).getBlockPos().above();
            return pos.getX() + " " + pos.getY() + " " + pos.getZ();
        });
        world.getServer().runCommand("setblock " + spot + " minecraft:stone");
        context.waitTicks(200);
        context.takeScreenshot("05b-one-block-built");
        world.getServer().runCommand("setblock " + spot + " minecraft:air");
        use(Category.PROJECT, "Project list");
        context.getInput().typeChars("Mob farm");
        click(261 + 17, 330);
        click(400, 67);
        context.getInput().typeChars("Roof still missing");
        click(261 + 38 + 18, 330);
        click(261 + 78 + 17, 330);
        context.waitTicks(5);
        context.takeScreenshot("45-projects");
        check(context.computeOnClient(mc -> WorldData.get().projects.size() == 1
                && WorldData.get().projects.getFirst().blueprint != null
                && WorldData.get().projects.getFirst().notes.equals("Roof still missing")), "project with note and blueprint");
        context.runOnClient(mc -> mc.setScreen(null));
        for (String step : new String[]{"Rotate", "Mirror", "Move here", "Layer by layer", "Layer up", "Layer up", "Layer down"}) {
            use(Category.BLUEPRINT, step);
        }
        context.waitTicks(60);
        context.takeScreenshot("06-blueprint-layers");
        use(Category.BLUEPRINT, "Layer by layer");
        context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
        context.waitTicks(60);
        context.takeScreenshot("07-window-with-blueprint");
        context.runOnClient(mc -> mc.setScreen(null));
        for (String screen : new String[]{"Material list", "Check for mistakes", "Exact position", "Save an area"}) {
            screen(Category.BLUEPRINT, screen);
        }
        use(Category.BLUEPRINT, "Remove blueprint");
        use(Category.BLUEPRINT, "Remove blueprint");
    }

    private void screen(Category category, String name) {
        use(category, name);
        context.waitTicks(10);
        check(context.computeOnClient(mc -> mc.screen != null && !(mc.screen instanceof ClientScreen)), "opens " + category + "/" + name);
        context.takeScreenshot("screen-" + name.toLowerCase().replace(' ', '-'));
        context.runOnClient(mc -> mc.setScreen(null));
        context.waitTicks(5);
    }

    private void otherModScreens() {
        for (Module module : BuildClient.modules().all()) {
            if (module.category == Category.MODS) {
                screen(module.category, module.name);
            }
        }
        screen(Category.OVERLAY, "Edit shapes");
    }

    private void recording() {
        Module recording = find(Category.REPLAY, "Recording");
        check(context.computeOnClient(mc -> BuildClient.modules().isOn(recording)), "Replay Mod is recording");
        use(Category.REPLAY, "Mark this moment");
        Module pause = find(Category.REPLAY, "Pause recording");
        use(Category.REPLAY, "Pause recording");
        check(context.computeOnClient(mc -> BuildClient.modules().isOn(pause)), "recording pauses");
        context.waitTicks(20);
        use(Category.REPLAY, "Pause recording");
        check(!context.computeOnClient(mc -> BuildClient.modules().isOn(pause)), "recording goes on");
        context.waitTicks(40);
    }

    private void menuInput() {
        // Zoom must really change the view, not only the switch.
        Module zoom = find(Category.VIEW, "Zoom");
        context.runOnClient(mc -> zoom.key = GLFW.GLFW_KEY_V);
        float normal = context.computeOnClient(mc -> mc.gameRenderer.getProjectionMatrix(de.kryptance.buildclient.feature.Zoom.apply(70)).m11());
        context.getInput().holdKey(GLFW.GLFW_KEY_V);
        // Smooth zoom needs a moment to arrive.
        context.waitTicks(20);
        float zoomed = context.computeOnClient(mc -> mc.gameRenderer.getProjectionMatrix(de.kryptance.buildclient.feature.Zoom.apply(70)).m11());
        context.takeScreenshot("02a-zoom");
        context.getInput().releaseKey(GLFW.GLFW_KEY_V);
        context.waitTicks(3);
        check(Math.abs(zoomed / normal - 4) < 0.01, "zoom makes things 4 times bigger: " + zoomed / normal);
        check(!on(Category.VIEW, "Zoom"), "zoom ends when the key is let go");
        context.runOnClient(mc -> zoom.key = -1);
        Module light = find(Category.OVERLAY, "Light levels");
        context.runOnClient(mc -> light.key = GLFW.GLFW_KEY_J);
        context.getInput().pressKey(GLFW.GLFW_KEY_J);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> BuildClient.modules().isOn(light)), "hotkey turns an entry on");
        context.takeScreenshot("02b-hotkey");
        context.getInput().pressKey(GLFW.GLFW_KEY_J);
        context.waitTicks(3);
        check(!context.computeOnClient(mc -> BuildClient.modules().isOn(light)), "hotkey turns it off again");
        context.runOnClient(mc -> light.key = new int[]{find(Category.HUD, "Speed").key}[0]);

        context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
        context.waitTicks(3);
        // Right click on "Add shape here", position taken from the picture of the default layout.
        context.getInput().setCursorPos(1200, 140);
        context.waitTicks(2);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        context.takeScreenshot("02c-settings");
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.getInput().setCursorPos(200, 38);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.getInput().typeChars("light");
        context.waitTicks(3);
        context.takeScreenshot("02d-search");
        context.runOnClient(mc -> mc.setScreen(new de.kryptance.buildclient.gui.HudEditorScreen(null)));
        context.waitTicks(3);
        context.takeScreenshot("02e-hud-editor");
        context.runOnClient(mc -> mc.setScreen(null));
        context.waitTicks(3);
    }

    private void ownFeatures(TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("tp @a 0.5 -60 0.5 0 30");
        server.runCommand("setblock 0 -60 2 minecraft:chest{Items:[{Slot:0b,id:\"minecraft:stone\",count:64},{Slot:1b,id:\"minecraft:stone\",count:36},{Slot:2b,id:\"minecraft:redstone\",count:12}]}");
        context.waitTicks(10);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(20);
        context.takeScreenshot("10-chest-open");
        context.runOnClient(mc -> mc.player.closeContainer());
        context.waitTicks(30);
        check(context.computeOnClient(mc -> ChestMemory.count(net.minecraft.world.item.Items.STONE)) == 100, "opened chest is remembered");
        use(Category.PLACES, "Find item");
        context.getInput().typeChars("sto");
        context.waitTicks(3);
        context.takeScreenshot("11-find-item");
        context.getInput().setCursorPos(1100, 200);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(10);
        check(context.computeOnClient(mc -> mc.screen == null), "clicking a result closes the list");
        server.runCommand("tp @a 4.5 -60 -6.5 20 10");
        context.waitTicks(10);
        use(Category.PLACES, "Waypoint here");
        server.runCommand("tp @a 4.5 -60 -14.5 0 10");
        context.waitTicks(20);
        context.takeScreenshot("12-marked-chest-and-waypoint");
        use(Category.PLACES, "Waypoint list");
        context.getInput().setCursorPos(1100, 200);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.takeScreenshot("13-waypoint-list");
        context.runOnClient(mc -> mc.setScreen(null));

        context.runOnClient(mc -> mc.player.setXRot(25));
        use(Category.TOOLS, "Measure");
        context.runOnClient(mc -> {
            mc.player.setXRot(12);
            mc.player.setYRot(30);
        });
        use(Category.TOOLS, "Measure");
        context.waitTicks(10);
        context.takeScreenshot("14-measure");
        use(Category.TOOLS, "Clear measurement");
        context.runOnClient(mc -> {
            mc.player.setXRot(30);
            mc.player.setYRot(0);
        });
        use(Category.TOOLS, "Symmetry line");
        context.runOnClient(mc -> mc.player.setYRot(10));
        context.waitTicks(10);
        context.takeScreenshot("15-symmetry");
        use(Category.TOOLS, "Symmetry line");
        use(Category.TOOLS, "Matching blocks");
        context.waitTicks(5);
        context.takeScreenshot("16-matching-blocks");
        context.runOnClient(mc -> mc.setScreen(null));
        check(context.computeOnClient(mc -> Palette.similar(net.minecraft.world.level.block.Blocks.STONE)).size() == 60, "finds matching blocks");

        server.runCommand("setblock 0 -60 2 minecraft:air");
        context.waitTicks(45);
        check(context.computeOnClient(mc -> WorldData.get().chests.isEmpty()), "a removed chest is forgotten");

        server.runCommand("gamerule minecraft:immediate_respawn true");
        server.runCommand("gamerule doImmediateRespawn true");
        server.runCommand("gamerule minecraft:keep_inventory true");
        server.runCommand("gamerule keepInventory true");
        server.runCommand("kill @a");
        context.waitTicks(60);
        check(context.computeOnClient(mc -> WorldData.get().waypoints.stream().anyMatch(w -> w.death)), "death point is set");
        context.runOnClient(mc -> {
            if (mc.player.isDeadOrDying()) {
                mc.player.respawn();
            }
            mc.setScreen(null);
        });
        context.waitTicks(40);
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute in minecraft:the_nether run tp @a 0.5 60 -12.5 0 10");
        context.waitTicks(200);
        context.runOnClient(mc -> mc.setScreen(null));
        check(context.computeOnClient(mc -> WorldData.dimension()).equals("minecraft:the_nether"), "went to the Nether");
        context.takeScreenshot("17-nether-link");
        server.runCommand("gamemode survival @a");
        server.runCommand("execute in minecraft:overworld run tp @a 2.5 -60 6.5 0 25");
        context.waitTicks(200);
        context.runOnClient(mc -> {
            mc.setScreen(null);
            WorldData.get().waypoints.clear();
        });
        server.runCommand("clear @a");
        server.runCommand("give @a minecraft:moss_block 64");
        context.waitTicks(20);
    }

    /** Clicks at a position in GUI units, as printed in the code of the screens. */
    private void click(int x, int y) {
        context.getInput().setCursorPos(x * 3, y * 3);
        context.waitTicks(1);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private boolean on(Category category, String name) {
        return context.computeOnClient(mc -> BuildClient.modules().isOn(find(category, name)));
    }

    private void obs() {
        context.waitTicks(120);
        check(context.computeOnClient(mc -> BuildClient.modules().isVisible(find(Category.OBS, "Record"))), "connects to OBS with the password");
        use(Category.OBS, "Record");
        context.waitTicks(60);
        check(on(Category.OBS, "Record"), "OBS records");
        context.takeScreenshot("30-obs-status");
        use(Category.REPLAY, "Mark this moment");
        context.waitTicks(10);
        use(Category.OBS, "Clean picture");
        context.waitTicks(5);
        context.takeScreenshot("31-clean-picture");
        use(Category.OBS, "Clean picture");
        use(Category.OBS, "Pause");
        context.waitTicks(30);
        check(on(Category.OBS, "Pause"), "OBS pauses");
        use(Category.OBS, "Pause");
        use(Category.OBS, "Save clip");
        context.waitTicks(30);
        check(on(Category.OBS, "Clip buffer"), "the clip buffer starts");
        use(Category.OBS, "Save clip");
        use(Category.OBS, "Next scene");
        context.waitTicks(30);
        use(Category.OBS, "Choose scene");
        context.waitTicks(3);
        context.takeScreenshot("32-scenes");
        context.runOnClient(mc -> mc.setScreen(null));
        use(Category.OBS, "Record");
        context.waitTicks(30);
        check(!on(Category.OBS, "Record"), "OBS stops");
    }

    /** Joins a world twice: the second time OBS must start by itself. */
    private void autoRecord() {
        var save = new Object() {
            net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave world;
        };
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(40);
            use(Category.OBS, "Auto record here");
            save.world = world.getWorldSave();
        }
        context.waitTicks(40);
        try (TestSingleplayerContext world = save.world.open()) {
            context.waitTicks(80);
            check(on(Category.OBS, "Record"), "OBS starts by itself when joining");
            context.takeScreenshot("33-auto-record");
        }
        context.waitTicks(60);
        check(!on(Category.OBS, "Record"), "OBS stops by itself when leaving");
    }

    private void photos(TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("tp @a 20.5 -60 20.5 30 15");
        context.waitTicks(40);
        use(Category.PROJECT, "New photo spot");
        context.waitTicks(40);
        server.runCommand("fill 12 -60 28 18 -57 30 minecraft:stone_bricks");
        server.runCommand("tp @a 26.5 -60 18.5 0 0");
        context.waitTicks(20);
        context.runOnClient(mc -> Photos.guideTo(WorldData.get().photoSpots.getFirst()));
        context.runOnClient(mc -> mc.player.setYRot(70));
        context.waitTicks(10);
        context.takeScreenshot("34-photo-guide");
        server.runCommand("tp @a 20.6 -60 20.6 0 0");
        context.waitTicks(40);
        check(context.computeOnClient(mc -> Photos.photos(WorldData.get().photoSpots.getFirst()).size()) == 2, "both progress photos are saved");
        check(context.computeOnClient(mc -> !mc.options.hideGui), "the HUD is back after the photo");
        use(Category.PROJECT, "Photo list");
        click(400, 67);
        context.takeScreenshot("35-photo-list");
        context.runOnClient(mc -> Photos.video(WorldData.get().photoSpots.getFirst()));
        context.waitTicks(100);
        check(context.computeOnClient(mc -> java.nio.file.Files.exists(Photos.folder(WorldData.get().photoSpots.getFirst()).resolve("progress.mp4"))), "progress video is made");
        context.runOnClient(mc -> mc.setScreen(new de.kryptance.buildclient.gui.CompareScreen(null, WorldData.get().photoSpots.getFirst())));
        context.getInput().setCursorPos(960, 400);
        context.waitTicks(5);
        context.takeScreenshot("36-compare");
        context.runOnClient(mc -> mc.setScreen(null));
        server.runCommand("fill 12 -60 28 18 -57 30 minecraft:air");
    }

    @SuppressWarnings("unchecked")
    private void creative(TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("gamemode spectator @a");
        server.runCommand("tp @a 60.5 -48 40.5 0 30");
        Module maker = find(Category.BLUEPRINT, "Make a shape");
        var shape = (de.kryptance.buildclient.setting.EnumSetting<?>) maker.settings().getFirst();
        int shapes = 8;
        for (int i = 0; i < shapes; i++) {
            String name = shape.get().toString();
            server.runCommand("clear @a");
            server.runCommand("give @a " + (name.equals("gable roof") ? "minecraft:oak_stairs" : "minecraft:stone_bricks"));
            context.waitTicks(10);
            use(Category.BLUEPRINT, "Make a shape");
            context.waitTicks(60);
            check(context.computeOnClient(mc -> BuildClient.modules().isVisible(find(Category.BLUEPRINT, "Remove blueprint"))), "makes a " + name);
            context.takeScreenshot("40-shape-" + name.replace(' ', '-'));
            use(Category.BLUEPRINT, "Remove blueprint");
            context.runOnClient(mc -> shape.cycle());
        }
        context.runOnClient(mc -> {
            var image = new java.awt.image.BufferedImage(200, 150, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < 150; y++) {
                for (int x = 0; x < 200; x++) {
                    boolean sun = Math.hypot(x - 140, y - 45) < 25;
                    image.setRGB(x, y, sun ? 0xFFD030 : y > 100 ? 0x2F7D32 : java.awt.Color.HSBtoRGB(0.58f, 0.35f + y / 250f, 0.95f));
                }
            }
            try {
                javax.imageio.ImageIO.write(image, "png", de.kryptance.buildclient.feature.Pictures.folder().resolve("landscape.png").toFile());
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        server.runCommand("tp @a 100.5 -40 0.5 0 25");
        context.waitTicks(20);
        use(Category.BLUEPRINT, "Picture to blocks");
        click(400, 45);
        context.takeScreenshot("41-picture-list");
        click(261 + 20, 330);
        context.waitTicks(80);
        check(context.computeOnClient(mc -> mc.screen == null && BuildClient.modules().isVisible(find(Category.BLUEPRINT, "Remove blueprint"))), "makes a picture blueprint");
        context.takeScreenshot("42-picture");
        use(Category.BLUEPRINT, "Remove blueprint");
        use(Category.TOOLS, "Gradient maker");
        context.waitTicks(5);
        context.takeScreenshot("43-gradient");
        context.runOnClient(mc -> mc.setScreen(null));
        server.runCommand("gamemode survival @a");
        server.runCommand("clear @a");
        server.runCommand("give @a minecraft:moss_block 64");
        server.runCommand("tp @a 2.5 -60 6.5 0 25");
        context.waitTicks(40);
    }

    private void replay() {
        context.takeScreenshot("20-after-leaving");
        context.runOnClient(mc -> {
            java.io.File[] files = mc.gameDirectory.toPath().resolve("replay_recordings").toFile().listFiles((d, n) -> n.endsWith(".mcpr"));
            // The newest one that is long enough: a replay stops at its end, and then the test would wait forever.
            java.io.File file = java.util.Arrays.stream(files).filter(f -> replayLength(f) > 60_000)
                    .max(java.util.Comparator.comparingLong(java.io.File::lastModified)).orElseThrow(() -> new AssertionError("No recording over a minute"));
            BuildClient.LOGGER.info("TEST replay: {}", file.getName());
            try {
                com.replaymod.replay.ReplayModReplay.instance.startReplay(file);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        context.waitTicks(200);
        context.runOnClient(mc -> mc.player.setXRot(30));
        context.waitTicks(5);
        use(Category.REPLAY, "Circle camera");
        check(keyframes() == 17, "circle camera makes a path, points: " + keyframes());
        context.takeScreenshot("21-replay-circle");
        context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.screen instanceof ClientScreen), "Tab opens the window in a replay");
        context.takeScreenshot("22-replay-window");
        double x = context.computeOnClient(mc -> mc.player.getX());
        use(Category.REPLAY, "Play camera path");
        context.waitTicks(100);
        check(Math.abs(context.computeOnClient(mc -> mc.player.getX()) - x) > 0.3, "the preview moves the camera");
        context.takeScreenshot("23-replay-preview");
        // Stopping the preview pauses the replay. Tab then goes through the real key code, see ExportTest. Then there are no ticks, so a timer does the clicking.
        boolean[] opened = new boolean[1];
        net.minecraft.client.Minecraft game = context.computeOnClient(mc -> mc);
        Thread timer = new Thread(() -> {
            try {
                Thread.sleep(3000);
                game.schedule(() -> net.minecraft.client.KeyMapping.click(
                        com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_TAB)));
                Thread.sleep(3000);
                game.schedule(() -> {
                    opened[0] = game.screen instanceof ClientScreen;
                    BuildClient.LOGGER.info("TEST screen in paused replay: {}", game.screen);
                    game.setScreen(null);
                    com.replaymod.replay.ReplayModReplay.instance.getReplayHandler().getReplaySender().setReplaySpeed(1);
                });
            } catch (InterruptedException ignored) {
            }
        });
        timer.setDaemon(true);
        timer.start();
        use(Category.REPLAY, "Play camera path");
        context.waitTicks(20);
        use(Category.REPLAY, "Delete camera path");
        check(keyframes() == 17, "deleting a path asks first");
        use(Category.REPLAY, "Delete camera path");
        check(keyframes() == 0, "the second click deletes it");
        use(Category.REPLAY, "Time-lapse");
        check(keyframes() == 2, "time-lapse makes a path, points: " + keyframes());
        use(Category.REPLAY, "Delete camera path");
        use(Category.REPLAY, "Delete camera path");
        use(Category.REPLAY, "Add camera point");
        context.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 60));
        use(Category.REPLAY, "Add camera point");
        check(keyframes() == 2, "camera points are added, points: " + keyframes());
        use(Category.REPLAY, "Export video");
        context.waitTicks(20);
        context.takeScreenshot("24-export");
        context.runOnClient(mc -> {
            try {
                mc.setScreen(null);
                com.replaymod.replay.ReplayModReplay.instance.getReplayHandler().endReplay();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        context.waitTicks(40);
    }

    private static int replayLength(java.io.File file) {
        try (var zip = new java.util.zip.ZipFile(file); var in = zip.getInputStream(zip.getEntry("metaData.json"))) {
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject().get("duration").getAsInt();
        } catch (java.io.IOException | RuntimeException e) {
            return 0;
        }
    }

    private int keyframes() {
        return context.computeOnClient(mc -> com.replaymod.simplepathing.ReplayModSimplePathing.instance.getCurrentTimeline()
                .getPositionPath().getKeyframes().size());
    }

    private void checkBroken() {
        for (Module module : BuildClient.modules().all()) {
            if (BuildClient.modules().isBroken(module)) {
                PROBLEMS.add("entry broke: " + module.id());
            }
        }
    }
}
