package cloud.nikishkinmilan.metelvisuals.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleManager;

/**
 * JSON persistence for module state (enabled, key bind, settings) and GUI
 * panel positions. Stored under {@code config/metelvisuals/config.json}.
 */
public final class ConfigManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("MetelVisuals");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path filePath;
    /** Persisted ClickGUI panel positions, keyed by category display name. */
    private final Map<String, int[]> panelPositions = new HashMap<>();

    public ConfigManager(Path configDir) {
        this.filePath = configDir.resolve("metelvisuals").resolve("config.json");
    }

    public void setPanelPosition(String category, int x, int y) {
        panelPositions.put(category, new int[] { x, y });
    }

    public int[] panelPosition(String category) {
        return panelPositions.get(category);
    }

    /** Writes the current state to disk; failures are logged, never fatal. */
    public void save(ModuleManager modules) {
        JsonObject root = new JsonObject();
        root.add("modules", serializeModules(modules));
        root.add("gui", serializeGui());

        try {
            Files.createDirectories(filePath.getParent());
            Files.writeString(filePath, GSON.toJson(root));
        } catch (IOException e) {
            LOGGER.error("Failed to save Metel Visuals config to {}", filePath, e);
        }
        modules.clearDirty();
    }

    /** Applies the stored state to the given modules; missing file = defaults. */
    public void load(ModuleManager modules) {
        if (!Files.exists(filePath)) {
            return;
        }
        try {
            JsonObject root = GSON.fromJson(Files.readString(filePath), JsonObject.class);
            deserializeModules(root.get("modules"), modules);
            deserializeGui(root.get("gui"));
        } catch (IOException | RuntimeException e) {
            // A corrupt config must never block the client from starting;
            // the defaults survive and the next save repairs the file.
            LOGGER.error("Failed to read Metel Visuals config from {}", filePath, e);
        }
        modules.clearDirty();
    }

    private com.google.gson.JsonElement serializeModules(ModuleManager modules) {
        JsonObject byName = new JsonObject();
        for (Module module : modules.all()) {
            JsonObject moduleJson = new JsonObject();
            moduleJson.addProperty("enabled", module.isEnabled());
            moduleJson.addProperty("bind", module.keyBind());
            JsonObject settingsJson = new JsonObject();
            for (var setting : module.settings()) {
                setting.save(settingsJson);
            }
            moduleJson.add("settings", settingsJson);
            byName.add(module.name(), moduleJson);
        }
        return byName;
    }

    private void deserializeModules(com.google.gson.JsonElement element, ModuleManager modules) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        for (Module module : modules.all()) {
            if (!element.getAsJsonObject().has(module.name())) {
                continue;
            }
            JsonObject moduleJson = element.getAsJsonObject().get(module.name()).getAsJsonObject();
            module.setKeyBind(moduleJson.has("bind") ? moduleJson.get("bind").getAsInt() : 0);
            if (moduleJson.has("settings") && moduleJson.get("settings").isJsonObject()) {
                for (var setting : module.settings()) {
                    setting.load(moduleJson.getAsJsonObject("settings"));
                }
            }
            // Enabled last so settings are in place before listeners attach.
            if (moduleJson.has("enabled") && moduleJson.get("enabled").getAsBoolean()) {
                module.setEnabled(true);
            }
        }
    }

    private com.google.gson.JsonElement serializeGui() {
        JsonObject gui = new JsonObject();
        JsonObject panels = new JsonObject();
        for (Map.Entry<String, int[]> entry : panelPositions.entrySet()) {
            JsonObject position = new JsonObject();
            position.addProperty("x", entry.getValue()[0]);
            position.addProperty("y", entry.getValue()[1]);
            panels.add(entry.getKey(), position);
        }
        gui.add("panels", panels);
        return gui;
    }

    private void deserializeGui(com.google.gson.JsonElement element) {
        if (element == null || !element.isJsonObject()
                || !element.getAsJsonObject().has("panels")
                || !element.getAsJsonObject().get("panels").isJsonObject()) {
            return;
        }
        JsonObject panels = element.getAsJsonObject().getAsJsonObject("panels");
        for (String category : panels.keySet()) {
            JsonObject position = panels.getAsJsonObject(category);
            if (position.has("x") && position.has("y")) {
                panelPositions.put(category, new int[] {
                        position.get("x").getAsInt(), position.get("y").getAsInt() });
            }
        }
    }
}
