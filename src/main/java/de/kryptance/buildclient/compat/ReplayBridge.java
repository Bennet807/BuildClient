package de.kryptance.buildclient.compat;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.replaymod.core.ReplayMod;
import com.replaymod.core.gui.GuiReplaySettings;
import com.replaymod.lib.de.johni0702.minecraft.gui.element.GuiButton;
import com.replaymod.lib.de.johni0702.minecraft.gui.function.Click;
import com.replaymod.pathing.properties.CameraProperties;
import com.replaymod.pathing.properties.TimestampProperty;
import com.replaymod.recording.ReplayModRecording;
import com.replaymod.recording.gui.GuiRecordingControls;
import com.replaymod.recording.handler.ConnectionEventHandler;
import com.replaymod.recording.packet.PacketListener;
import com.replaymod.render.ReplayModRender;
import com.replaymod.replay.ReplayHandler;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.camera.CameraEntity;
import com.replaymod.simplepathing.ReplayModSimplePathing;
import com.replaymod.simplepathing.SPTimeline;
import com.replaymod.simplepathing.gui.GuiPathing;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.LinkedToggle;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.setting.EnumSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import de.kryptance.buildclient.util.Feedback;
import de.kryptance.buildclient.util.Look;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ReplayBridge {

    public enum Preset {
        FULL_HD("1080p 60", 1920, 1080, 20),
        QHD("1440p 60", 2560, 1440, 40),
        ULTRAWIDE("3440x1440 60", 3440, 1440, 50),
        UHD("4K 60", 3840, 2160, 80),
        VERTICAL("vertical 60", 1080, 1920, 20);

        private final String label;
        private final int width;
        private final int height;
        private final int megabits;

        Preset(String label, int width, int height, int megabits) {
            this.label = label;
            this.width = width;
            this.height = height;
            this.megabits = megabits;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final Category C = Category.REPLAY;
    private static final int ORBIT_STEPS = 16;
    private static final String MARKER_KEY = "key.replaymod.marker";

    /** Replacing an existing camera path needs a second click within this time. */
    private static long replaceAllowedUntil;

    private ReplayBridge() {
    }

    static boolean inReplay() {
        return ReplayModReplay.instance != null && ReplayModReplay.instance.getReplayHandler() != null;
    }

    static boolean mark(String name) {
        PacketListener listener = recorder().getPacketListener();
        if (listener == null) {
            return false;
        }
        listener.addMarker(name);
        return true;
    }

    static boolean leaveCursorMode() {
        var overlay = ReplayModReplay.instance.getReplayHandler().getOverlay();
        if (!overlay.isMouseVisible()) {
            return false;
        }
        overlay.setMouseVisible(false);
        return true;
    }

    public static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.MODS, "Replay Mod", "Opens the Replay Mod settings.", () ->
                new GuiReplaySettings(Minecraft.getInstance().screen, ReplayMod.instance.getSettingsRegistry()).display()));

        // While playing
        modules.add(new LinkedToggle(C, "Recording", "Starts or stops the recording. After you leave the world it is in the main menu under Replay Viewer.",
                () -> controls() != null && !controls().isStopped(), on -> press("buttonStartStop")))
                .visibleWhen(() -> !inReplay() && controls() != null);
        modules.add(new LinkedToggle(C, "Pause recording", "Leaves out everything until you turn this off again.",
                () -> controls() != null && controls().isPaused(), on -> press("buttonPauseResume")))
                .visibleWhen(() -> !inReplay() && controls() != null && !controls().isStopped());
        modules.add(new ActionModule(C, "Fix M key clash",
                "M opens Litematica and also sets a replay marker. This removes M from the marker. Use \"Mark this moment\" instead.", ReplayBridge::fixMarkerKey))
                .visibleWhen(ReplayBridge::markerKeyClashes);

        // While watching a replay
        NumberSetting orbitSeconds = new NumberSetting("Video seconds", "How long one round takes in the video.", 20, 3, 120, 1);
        NumberSetting orbitSpeed = new NumberSetting("Replay speed", "How fast the recording plays during the shot. 0 freezes it.", 1, 0, 50, 0.5);
        ActionModule orbit = modules.add(new ActionModule(C, "Circle camera", "Makes a camera path around the block you look at, starting where you are now.",
                () -> orbit(orbitSeconds.get(), orbitSpeed.get())));
        orbit.visibleWhen(ReplayBridge::inReplay);
        orbit.add(orbitSeconds);
        orbit.add(orbitSpeed);

        NumberSetting lapseSeconds = new NumberSetting("Video seconds", "Length of the finished video.", 20, 5, 120, 5);
        BooleanSetting lapseWhole = new BooleanSetting("Whole recording", "On: from start to end. Off: from the current moment to the end.", true);
        NumberSetting lapseLast = new NumberSetting("Last minutes", "Only the last minutes of the recording, for example what you built just now. 0 uses the setting above.", 0, 0, 120, 5);
        BooleanSetting lapseCircle = new BooleanSetting("Circle", "Moves once around the block you look at. Off: the camera stands still.", false);
        ActionModule lapse = modules.add(new ActionModule(C, "Time-lapse", "Squeezes the recording into a short video, seen from where you are now.",
                () -> timeLapse(lapseSeconds.get(), lapseWhole.get(), lapseCircle.get(), lapseLast.getInt())));
        lapse.visibleWhen(ReplayBridge::inReplay);
        lapse.add(lapseSeconds);
        lapse.add(lapseWhole);
        lapse.add(lapseLast);
        lapse.add(lapseCircle);

        NumberSetting pointSeconds = new NumberSetting("Seconds", "Flight time from the last camera point to this one.", 5, 1, 60, 1);
        NumberSetting pointSpeed = new NumberSetting("Replay speed", "How fast the recording plays on the way to this point. 0 freezes it.", 1, 0, 50, 0.5);
        ActionModule point = modules.add(new ActionModule(C, "Add camera point", "Adds your current view to the camera path. Fly to the next spot and click again.",
                () -> addPoint(pointSeconds.get(), pointSpeed.get())));
        point.visibleWhen(ReplayBridge::inReplay);
        point.add(pointSeconds);
        point.add(pointSpeed);

        modules.add(new ActionModule(C, "Play camera path", "Plays or stops the preview of your camera path.", () -> {
            Minecraft.getInstance().setScreen(null);
            click(pathing().playPauseButton);
        })).visibleWhen(ReplayBridge::inReplay);
        modules.add(new ActionModule(C, "Delete camera path", "Removes all camera points.", () -> {
            if (mayReplace()) {
                ReplayModSimplePathing.instance.clearCurrentTimeline();
                Feedback.show("Camera path deleted");
            }
        })).visibleWhen(ReplayBridge::inReplay);

        EnumSetting<Preset> preset = new EnumSetting<>("Size", "Click to change the video size.", Preset.QHD);
        ActionModule export = modules.add(new ActionModule(C, "Export video", "Opens the Replay Mod export window with a ready-made size and quality.",
                () -> export(preset.get())));
        export.visibleWhen(ReplayBridge::inReplay);
        export.add(preset);
    }

    // ---- recording -------------------------------------------------------------------

    private static Field controlsField;

    private static ConnectionEventHandler recorder() {
        return ReplayModRecording.instance.getConnectionEventHandler();
    }

    /** Replay Mod keeps these private, there is no other way to reach the pause and stop buttons. */
    private static GuiRecordingControls controls() {
        try {
            if (controlsField == null) {
                controlsField = ConnectionEventHandler.class.getDeclaredField("guiControls");
                controlsField.setAccessible(true);
            }
            return recorder().getPacketListener() == null ? null : (GuiRecordingControls) controlsField.get(recorder());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Replay Mod changed its recording controls", e);
        }
    }

    private static void press(String button) {
        try {
            Field field = GuiRecordingControls.class.getDeclaredField(button);
            field.setAccessible(true);
            click((GuiButton) field.get(controls()));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Replay Mod changed its recording controls", e);
        }
    }

    private static void click(GuiButton button) {
        button.onClick(new Click(0, 0, 0, 0));
    }

    private static boolean markerKeyClashes() {
        KeyMapping marker = KeyMapping.get(MARKER_KEY);
        return marker != null && marker.saveString().equals("key.keyboard.m") && FabricLoader.getInstance().isModLoaded("litematica");
    }

    private static void fixMarkerKey() {
        KeyMapping.get(MARKER_KEY).setKey(InputConstants.UNKNOWN);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        Feedback.show("M now only opens Litematica");
    }

    // ---- camera path -----------------------------------------------------------------

    private static GuiPathing pathing() {
        return ReplayModSimplePathing.instance.getGuiPathing();
    }

    private static SPTimeline timeline() {
        return ReplayModSimplePathing.instance.getCurrentTimeline();
    }

    private static boolean mayReplace() {
        boolean empty = timeline().getPositionPath().getKeyframes().isEmpty() && timeline().getTimePath().getKeyframes().isEmpty();
        if (empty || System.currentTimeMillis() < replaceAllowedUntil) {
            replaceAllowedUntil = 0;
            return true;
        }
        replaceAllowedUntil = System.currentTimeMillis() + 5000;
        Feedback.show("This deletes your current camera path. Click again to do it.");
        return false;
    }

    private static CameraEntity camera(ReplayHandler replay) {
        CameraEntity camera = replay.isCameraView() ? replay.getCameraEntity() : null;
        if (camera == null) {
            Feedback.show("You are watching through a player. Switch back to the free camera first.");
        }
        return camera;
    }

    private static void orbit(double seconds, double speed) {
        ReplayHandler replay = ReplayModReplay.instance.getReplayHandler();
        CameraEntity camera = camera(replay);
        if (camera == null || !mayReplace()) {
            return;
        }
        int now = replay.getReplaySender().currentTimeStamp();
        circlePath(camera, seconds);
        timePath(seconds, now, replayTime(replay, now, seconds, speed));
        Feedback.show("Camera path ready. Use \"Play camera path\" to see it.");
    }

    private static void timeLapse(double seconds, boolean whole, boolean circle, int lastMinutes) {
        ReplayHandler replay = ReplayModReplay.instance.getReplayHandler();
        CameraEntity camera = camera(replay);
        if (camera == null || !mayReplace()) {
            return;
        }
        int to = replay.getReplayDuration();
        // The first seconds of a recording show a black screen and a world that is still loading.
        int from = whole ? Math.min(5000, to / 10) : replay.getReplaySender().currentTimeStamp();
        if (lastMinutes > 0) {
            from = Math.max(Math.min(5000, to / 10), to - lastMinutes * 60_000);
        }
        if (to - from < 1000) {
            Feedback.show("There is nothing left to show after this moment");
            return;
        }
        if (circle) {
            circlePath(camera, seconds);
        } else {
            ReplayModSimplePathing.instance.clearCurrentTimeline();
            for (long time : new long[]{0, (long) (seconds * 1000)}) {
                timeline().addPositionKeyframe(time, camera.getX(), camera.getY(), camera.getZ(), camera.getYRot(), camera.getXRot(), camera.roll, -1);
            }
        }
        timePath(seconds, from, to);
        Feedback.show("Time-lapse ready, " + Math.round((to - from) / 1000.0 / seconds) + "x speed. Now use \"Export video\".");
    }

    private static void timePath(double seconds, int from, int to) {
        timeline().addTimeKeyframe(0, from);
        timeline().addTimeKeyframe((long) (seconds * 1000), to);
    }

    /** One round about the block you look at, starting at the camera. Replaces the current path. */
    private static void circlePath(CameraEntity camera, double seconds) {
        BlockHitResult hit = Look.hit(200);
        Vec3 eye = camera.getEyePosition();
        Vec3 target = hit != null ? Vec3.atCenterOf(hit.getBlockPos())
                : eye.add(Vec3.directionFromRotation(0, camera.getYRot()).scale(20));
        double radius = Math.max(3, Math.hypot(eye.x - target.x, eye.z - target.z));
        double start = Math.atan2(eye.z - target.z, eye.x - target.x);
        float pitch = (float) -Math.toDegrees(Math.atan2(target.y - eye.y, radius));
        ReplayModSimplePathing.instance.clearCurrentTimeline();
        float yaw = camera.getYRot();
        for (int i = 0; i <= ORBIT_STEPS; i++) {
            double angle = start + 2 * Math.PI * i / ORBIT_STEPS;
            double x = target.x + radius * Math.cos(angle);
            double z = target.z + radius * Math.sin(angle);
            float wanted = (float) (Math.toDegrees(Math.atan2(target.z - z, target.x - x)) - 90);
            // Keep turning in one direction instead of jumping from 180 to -180.
            yaw += Mth.wrapDegrees(wanted - yaw);
            timeline().addPositionKeyframe((long) (seconds * 1000 * i / ORBIT_STEPS), x, camera.getY(), z, yaw, pitch, 0, -1);
        }
    }

    private static void addPoint(double seconds, double speed) {
        ReplayHandler replay = ReplayModReplay.instance.getReplayHandler();
        CameraEntity camera = camera(replay);
        if (camera == null) {
            return;
        }
        SPTimeline timeline = timeline();
        long last = -1;
        int replayTime = replay.getReplaySender().currentTimeStamp();
        float yaw = camera.getYRot();
        for (var keyframe : timeline.getPositionPath().getKeyframes()) {
            last = Math.max(last, keyframe.getTime());
            float before = keyframe.getValue(CameraProperties.ROTATION).map(rotation -> rotation.getLeft()).orElse(yaw);
            // Turn the short way round from the previous point.
            yaw = before + Mth.wrapDegrees(camera.getYRot() - before);
        }
        for (var keyframe : timeline.getTimePath().getKeyframes()) {
            last = Math.max(last, keyframe.getTime());
            replayTime = keyframe.getValue(TimestampProperty.PROPERTY).orElse(replayTime);
        }
        long time = last < 0 ? 0 : last + (long) (seconds * 1000);
        timeline.addPositionKeyframe(time, camera.getX(), camera.getY(), camera.getZ(), yaw, camera.getXRot(), camera.roll, -1);
        timeline.addTimeKeyframe(time, last < 0 ? replayTime : replayTime(replay, replayTime, seconds, speed));
        Feedback.show("Camera point " + timeline.getPositionPath().getKeyframes().size() + " added at " + time / 1000 + " s");
    }

    private static int replayTime(ReplayHandler replay, int from, double seconds, double speed) {
        return (int) Math.min(replay.getReplayDuration(), from + seconds * 1000 * speed);
    }

    // ---- export ----------------------------------------------------------------------

    private static void export(Preset preset) {
        if (timeline().getPositionPath().getKeyframes().size() < 2) {
            Feedback.show("Make a camera path first, for example with \"Circle camera\"");
            return;
        }
        // Replay Mod reads this file when its export window opens.
        Path file = ReplayModRender.instance.getRenderSettingsPath();
        Gson gson = new Gson();
        try {
            JsonObject json = Files.exists(file) ? gson.fromJson(Files.readString(file), JsonObject.class) : new JsonObject();
            if (json == null) {
                json = new JsonObject();
            }
            json.addProperty("videoWidth", preset.width);
            json.addProperty("videoHeight", preset.height);
            json.addProperty("framesPerSecond", 60);
            json.addProperty("bitRate", preset.megabits << 20);
            Files.writeString(file, gson.toJson(json));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        Minecraft.getInstance().setScreen(null);
        click(pathing().renderButton);
    }
}
