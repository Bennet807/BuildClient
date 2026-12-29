package de.kryptance.buildclient.obs;

import com.google.gson.JsonObject;
import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.compat.ReplayState;
import de.kryptance.buildclient.feature.WorldData;
import de.kryptance.buildclient.gui.SceneScreen;
import de.kryptance.buildclient.hud.HudModule;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.LinkedToggle;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.module.ToggleModule;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.util.Feedback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The OBS panel. */
public final class Obs {

    private static final Category C = Category.OBS;
    private static final ObsClient OBS = new ObsClient();

    private static final ToggleModule CONNECT = new ToggleModule(C, "Connect to OBS", "Connects by itself as soon as OBS is running on this computer.") {
        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            if (!enabled) {
                OBS.disconnect();
            }
        }
    };
    private static final ToggleModule CLEAN = new ToggleModule(C, "Clean picture",
            "Hides the HUD of this client while OBS is recording, including the OBS status. Everything on your screen ends up in the video.") {
    };
    private static final BooleanSetting CLEAN_ALL = CLEAN.add(new BooleanSetting("Hide everything",
            "Also hides hotbar, hand and the HUD of other mods, like F1.", false));

    private static int ticks;
    private static WorldData world;
    private static boolean startWhenReady;
    private static boolean startedByUs;
    private static boolean hidGui;

    private Obs() {
    }

    public static void register(ModuleManager modules) {
        CONNECT.setEnabled(true);
        modules.add(CONNECT);
        modules.add(new ActionModule(C, "Not connected, why?", "Tells you what is missing.", () -> Feedback.show(problem())))
                .visibleWhen(() -> CONNECT.isEnabled() && !OBS.connected());

        modules.add(new LinkedToggle(C, "Record", "Starts or stops recording in OBS.", () -> OBS.recording,
                on -> ask(on ? "StartRecord" : "StopRecord", null, r -> {
                    startedByUs = false;
                    OBS.recording = on;
                    Feedback.show(on ? "OBS is recording" : "Saved: " + fileName(r.data()));
                }))).visibleWhen(OBS::connected);
        modules.add(new LinkedToggle(C, "Pause", "Pauses the OBS recording.", () -> OBS.paused,
                on -> ask(on ? "PauseRecord" : "ResumeRecord", null, r -> OBS.paused = on)))
                .visibleWhen(() -> OBS.connected() && OBS.recording);
        modules.add(new ActionModule(C, "Save clip", "Saves the last seconds as a video, even if you were not recording. Needs the clip buffer.", Obs::saveClip))
                .visibleWhen(OBS::connected);
        modules.add(new LinkedToggle(C, "Clip buffer", "Lets OBS keep the last seconds in memory, so \"Save clip\" can save them. You set the length in OBS.",
                () -> OBS.buffering, on -> setBuffer(on))).visibleWhen(OBS::connected);
        modules.add(new ActionModule(C, "Next scene", "Switches to the next OBS scene.", () -> {
            List<String> scenes = OBS.scenes;
            if (!scenes.isEmpty()) {
                switchScene(scenes.get((scenes.indexOf(OBS.scene) + 1) % scenes.size()));
            }
        })).visibleWhen(OBS::connected);
        modules.add(new ActionModule(C, "Choose scene", "Lists your OBS scenes.",
                () -> Minecraft.getInstance().setScreen(new SceneScreen(Minecraft.getInstance().screen)))).visibleWhen(OBS::connected);
        modules.add(new LinkedToggle(C, "Auto record here", "Starts recording when you join this server or world, and stops when you leave.",
                () -> WorldData.get() != null && WorldData.get().autoRecord, on -> {
            WorldData.get().autoRecord = on;
            WorldData.get().save();
        })).visibleWhen(() -> WorldData.get() != null);
        modules.add(CLEAN);

        modules.add(new ActionModule(Category.REPLAY, "Mark this moment",
                "Marks this moment in Replay Mod and OBS, so you find it again in both. Works well as a hotkey.", Obs::mark))
                .visibleWhen(() -> !ReplayState.inReplay());
        modules.add(new Status());

        // Not a module tick: this must also run in the main menu.
        ClientTickEvents.END_CLIENT_TICK.register(Obs::tick);
    }

    /** True while the HUD of this client should stay out of the recording. */
    public static boolean cleanPicture() {
        return CLEAN.isEnabled() && OBS.recording && !OBS.paused;
    }

    public static List<String> scenes() {
        return OBS.scenes;
    }

    public static String scene() {
        return OBS.scene;
    }

    public static void switchScene(String name) {
        JsonObject data = new JsonObject();
        data.addProperty("sceneName", name);
        ask("SetCurrentProgramScene", data, r -> {
            OBS.scene = name;
            Feedback.show("Scene: " + name);
        });
    }

    /** Called when the game closes. A recording that started by itself must not go on forever. */
    public static void gameStops() {
        if (startedByUs && OBS.recording) {
            OBS.request("StopRecord", null, r -> {
            });
            OBS.flush();
        }
    }

    private static void tick(Minecraft mc) {
        try {
            update(mc);
        } catch (Exception e) {
            // Not a module, so nothing else would catch this.
            CONNECT.setEnabled(false);
            BuildClient.LOGGER.error("The OBS connection failed and was switched off", e);
        }
    }

    private static void update(Minecraft mc) {
        ticks++;
        if (CONNECT.isEnabled()) {
            if (OBS.connected()) {
                if (ticks % 20 == 0) {
                    OBS.refresh();
                }
            } else if (ticks % (OBS.state == ObsClient.State.WRONG_PASSWORD ? 1200 : 100) == 0) {
                OBS.connect();
            }
        }
        if (OBS.stoppedOutside) {
            OBS.stoppedOutside = false;
            Feedback.show(OBS.freeGigabytes >= 0 && OBS.freeGigabytes < 1 ? "OBS stopped recording: the disk is full!"
                    : "OBS stopped recording. The video is saved.");
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL, 1));
        }
        WorldData data = WorldData.get();
        if (data != world) {
            // Joined or left a world or server. Null in the main menu and in replays.
            world = data;
            startWhenReady = data != null;
            if (startedByUs && OBS.recording) {
                ask("StopRecord", null, r -> {
                    OBS.recording = false;
                    Feedback.show("Saved: " + fileName(r.data()));
                });
            }
            startedByUs = false;
        }
        if (startWhenReady && OBS.connected()) {
            startWhenReady = false;
            if (data.autoRecord && !OBS.recording) {
                ask("StartRecord", null, r -> {
                    startedByUs = true;
                    OBS.recording = true;
                    Feedback.show("OBS is recording");
                });
            }
        }
        boolean hide = cleanPicture() && CLEAN_ALL.get() && mc.level != null;
        if (hide != hidGui) {
            hidGui = hide;
            mc.options.hideGui = hide;
        }
    }

    private static String problem() {
        return switch (OBS.state) {
            case NO_OBS -> "OBS was not found. Install it or start it once.";
            case SERVER_OFF -> "In OBS open Tools > WebSocket Server Settings and tick \"Enable WebSocket server\".";
            case WRONG_PASSWORD -> "OBS refused the password. Restart OBS, so it uses the one from its settings.";
            case CONNECTING, CONNECTED -> "Connecting...";
            case NOT_RUNNING -> "OBS is not running. Start it, then this connects by itself.";
        };
    }

    /** Sends a request. The result arrives on the game thread, errors are shown to the player. */
    private static void ask(String type, JsonObject data, Consumer<ObsClient.Reply> onSuccess) {
        if (!OBS.connected()) {
            Feedback.show(problem());
            return;
        }
        OBS.request(type, data, reply -> Minecraft.getInstance().execute(() -> {
            if (reply.ok()) {
                onSuccess.accept(reply);
            } else {
                Feedback.show("OBS: " + (reply.comment().isEmpty() ? "error " + reply.code() : reply.comment()));
            }
        }));
    }

    private static String fileName(JsonObject data) {
        return data.has("outputPath") ? data.get("outputPath").getAsString().replaceAll("^.*[/\\\\]", "") : "OBS recording";
    }

    private static void setBuffer(boolean on) {
        OBS.request(on ? "StartReplayBuffer" : "StopReplayBuffer", null, reply -> Minecraft.getInstance().execute(() -> {
            if (reply.ok()) {
                OBS.buffering = on;
                Feedback.show(on ? "Clip buffer is on. \"Save clip\" now saves the last seconds." : "Clip buffer is off");
            } else {
                Feedback.show("Turn it on in OBS first: Settings > Output > Enable Replay Buffer");
            }
        }));
    }

    private static void saveClip() {
        if (OBS.connected() && !OBS.buffering) {
            setBuffer(true);
            return;
        }
        ask("SaveReplayBuffer", null, r -> Feedback.show("Clip saved"));
    }

    private static void mark() {
        String name = "Marker " + LocalTime.now().withNano(0);
        boolean replay = ReplayState.mark(name);
        boolean obs = OBS.connected() && OBS.recording && !OBS.paused;
        if (obs) {
            JsonObject data = new JsonObject();
            data.addProperty("chapterName", name);
            // Only works for the "Hybrid MP4" format. Replay Mod still has the marker otherwise.
            OBS.request("CreateRecordChapter", data, reply -> Minecraft.getInstance().execute(() -> Feedback.show(
                    reply.ok() ? replay ? "Marked in Replay Mod and OBS" : "Marked in OBS"
                            : (replay ? "Marked in Replay Mod. " : "") + "OBS can only mark recordings in the Hybrid MP4 format.")));
        } else {
            Feedback.show(replay ? "Marker set" : "Nothing is being recorded right now");
        }
    }

    private static final class Status extends HudModule {

        Status() {
            super("OBS status", "Recording time, and a warning if OBS drops frames or the disk is nearly full.", 1, 0.12);
            setEnabled(true);
        }

        @Override
        protected List<Line> lines(Minecraft mc) {
            if (!OBS.connected()) {
                return List.of();
            }
            List<Line> lines = new ArrayList<>();
            if (OBS.recording) {
                lines.add(new Line(net.minecraft.world.item.ItemStack.EMPTY, (OBS.paused ? "PAUSED " : "REC ") + OBS.time,
                        OBS.paused ? 0xFFFFD24C : 0xFFFF6B6B));
            } else if (OBS.buffering) {
                lines.add(Line.of("Clip buffer on"));
            }
            if (OBS.droppingFrames) {
                lines.add(new Line(net.minecraft.world.item.ItemStack.EMPTY, "OBS drops frames!", 0xFFFFD24C));
            }
            if (OBS.recording && OBS.freeGigabytes >= 0 && OBS.freeGigabytes < 10) {
                lines.add(new Line(net.minecraft.world.item.ItemStack.EMPTY, "Only " + (int) OBS.freeGigabytes + " GB free!", 0xFFFFD24C));
            }
            return lines;
        }
    }
}
