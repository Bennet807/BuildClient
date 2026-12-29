package de.kryptance.buildclient.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.compat.ReplayState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What you saved for the current server or world: waypoints and the chests you opened. One file each. */
public final class WorldData {

    public static final class Waypoint {
        public String name;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public int color;
        public boolean hidden;
        /** Set automatically where you died. There is only one. */
        public boolean death;
        /** Optional group like "Base" or "Farms". Empty means no group. */
        public String group = "";
    }

    public static final class Chest {
        public String dimension;
        public int x;
        public int y;
        public int z;
        public String name;
        /** When you last looked inside, in milliseconds. 0 for chests saved by older versions. */
        public long seen;
        /** Item id to amount, shulker box contents included. */
        public Map<String, Integer> items = new LinkedHashMap<>();

        public BlockPos pos() {
            return new BlockPos(x, y, z);
        }
    }

    public static final class Project {
        public String name;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public String notes = "";
        /** Name of the linked blueprint, or null. */
        public String blueprint;
        public int percent;
        public boolean done;
        /** Free text, for example "by Friday" or "for the server event". */
        public String goal = "";
        public List<String> todo = new ArrayList<>();
        /** Block ids you picked for this build. */
        public List<String> palette = new ArrayList<>();
    }

    /** A camera position for progress photos. */
    public static final class PhotoSpot {
        public String name;
        public String dimension;
        public double x;
        public double y;
        public double z;
        public float yaw;
        public float pitch;
        /** Folder with the photos, below screenshots/progress. */
        public String folder;
    }

    /** A measured box you kept. */
    public static final class SavedBox {
        public String name;
        public String dimension;
        public int x1, y1, z1, x2, y2, z2;
    }

    /** Where the symmetry line was last put. */
    public static final class SymmetryLine {
        public String dimension;
        public int x, y, z;
    }

    public List<Waypoint> waypoints = new ArrayList<>();
    public List<SavedBox> boxes = new ArrayList<>();
    public SymmetryLine symmetry;
    public Map<String, Chest> chests = new LinkedHashMap<>();
    public List<Project> projects = new ArrayList<>();
    public List<PhotoSpot> photoSpots = new ArrayList<>();
    /** Start OBS when joining this world. */
    public boolean autoRecord;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("buildclient-worlds");

    private static String currentId = "";
    private static WorldData current;

    /** @return null in the main menu and in replays */
    public static WorldData get() {
        String id = id();
        if (id == null) {
            return null;
        }
        if (!id.equals(currentId) || current == null) {
            current = load(id);
            currentId = id;
        }
        return current;
    }

    /** File name safe name of the current server or world. Only valid while {@link #get()} is not null. */
    static String currentName() {
        return currentId;
    }

    public static String dimension() {
        return Minecraft.getInstance().level.dimension().identifier().toString();
    }

    private static String id() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ReplayState.inReplay()) {
            return null;
        }
        String name = null;
        if (mc.getSingleplayerServer() != null) {
            name = "world-" + mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        } else if (mc.getCurrentServer() != null) {
            name = "server-" + mc.getCurrentServer().ip.toLowerCase();
        }
        if (name == null) {
            return null;
        }
        String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
        // Two names that only differ in special characters must not share one file.
        return safe.equals(name) ? safe : safe + "-" + Integer.toHexString(name.hashCode());
    }

    private static WorldData load(String id) {
        Path file = DIR.resolve(id + ".json");
        if (Files.exists(file)) {
            try {
                WorldData data = GSON.fromJson(Files.readString(file), WorldData.class);
                if (data != null && data.waypoints != null && data.chests != null
                        && data.projects != null && data.photoSpots != null) {
                    return data;
                }
            } catch (Exception e) {
                BuildClient.LOGGER.error("Could not read {}", file, e);
            }
            // Keep the unreadable file instead of overwriting it with the next save.
            try {
                Files.move(file, DIR.resolve(id + ".broken.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception e) {
                BuildClient.LOGGER.error("Could not set {} aside", file, e);
            }
        }
        return new WorldData();
    }

    public void save() {
        if (this != current) {
            return;
        }
        Path file = DIR.resolve(currentId + ".json");
        try {
            Files.createDirectories(DIR);
            Path temp = DIR.resolve(currentId + ".json.tmp");
            Files.writeString(temp, GSON.toJson(this));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            BuildClient.LOGGER.error("Could not save {}", file, e);
        }
    }
}
