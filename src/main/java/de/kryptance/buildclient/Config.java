package de.kryptance.buildclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.Module;
import de.kryptance.buildclient.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;

/** Everything is stored in config/buildclient.json. */
public final class Config {

    /** Where a panel sits. x &lt; 0 means "place it automatically". */
    public static final class PanelState {
        public int x = -1;
        public int y = -1;
        public boolean collapsed;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("buildclient.json");

    public final Map<Category, PanelState> panels = new EnumMap<>(Category.class);
    public PanelState players = new PanelState();
    /** Tab opens the window instead of the vanilla player list. */
    public boolean openWithTab = true;

    public Config() {
        resetPanels();
    }

    public void resetPanels() {
        for (Category category : Category.values()) {
            panels.put(category, new PanelState());
        }
        players = new PanelState();
    }

    public void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject root = GSON.fromJson(Files.readString(FILE), JsonObject.class);
            if (root.has("openWithTab")) {
                openWithTab = root.get("openWithTab").getAsBoolean();
            }
            if (root.has("players")) {
                players = GSON.fromJson(root.get("players"), PanelState.class);
            }
            JsonObject panelJson = root.getAsJsonObject("panels");
            for (Category category : Category.values()) {
                if (panelJson != null && panelJson.has(category.name())) {
                    panels.put(category, GSON.fromJson(panelJson.get(category.name()), PanelState.class));
                }
            }
            JsonObject modules = root.getAsJsonObject("modules");
            for (Module module : BuildClient.modules().all()) {
                if (modules != null && modules.has(module.id())) {
                    loadModule(module, modules.getAsJsonObject(module.id()));
                }
            }
        } catch (Exception e) {
            BuildClient.LOGGER.error("Could not read {}, using defaults", FILE, e);
        }
    }

    private static void loadModule(Module module, JsonObject json) {
        // One bad entry must not stop the others from loading.
        try {
            if (json.has("key")) {
                module.key = json.get("key").getAsInt();
            }
            for (Setting<?> setting : module.settings()) {
                if (json.has(setting.name())) {
                    setting.fromJson(json.get(setting.name()));
                }
            }
            if (module.savesState() && json.has("enabled")) {
                module.setEnabled(json.get("enabled").getAsBoolean());
            }
        } catch (Exception e) {
            BuildClient.LOGGER.error("Could not load settings of '{}'", module.id(), e);
        }
    }

    public void save() {
        JsonObject root = new JsonObject();
        root.addProperty("openWithTab", openWithTab);
        root.add("players", GSON.toJsonTree(players));
        JsonObject panelJson = new JsonObject();
        panels.forEach((category, state) -> panelJson.add(category.name(), GSON.toJsonTree(state)));
        root.add("panels", panelJson);
        JsonObject modules = new JsonObject();
        for (Module module : BuildClient.modules().all()) {
            JsonObject json = new JsonObject();
            json.addProperty("key", module.key);
            if (module.savesState()) {
                json.addProperty("enabled", module.isEnabled());
            }
            for (Setting<?> setting : module.settings()) {
                json.add(setting.name(), setting.toJson());
            }
            modules.add(module.id(), json);
        }
        root.add("modules", modules);
        try {
            Files.createDirectories(FILE.getParent());
            Path temp = FILE.resolveSibling("buildclient.json.tmp");
            Files.writeString(temp, GSON.toJson(root));
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            BuildClient.LOGGER.error("Could not save {}", FILE, e);
        }
    }
}
