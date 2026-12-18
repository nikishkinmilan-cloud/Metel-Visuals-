package com.metel.visuals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.Setting;
import com.metel.visuals.ui.HudLayout;
import com.metel.visuals.ui.NotificationManager;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class ModuleConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("metel-visuals");
    private static final Path PROFILES_DIR = CONFIG_DIR.resolve("profiles");
    private static final Path DEFAULT_FILE = CONFIG_DIR.resolve("config.json");

    private ModuleConfig() {
    }

    public static void saveDefault() {
        saveToFile(DEFAULT_FILE);
    }

    public static void loadDefault() {
        if (!Files.exists(DEFAULT_FILE)) {
            ensureDefaultProfiles();
            saveDefault();
            return;
        }
        loadFromFile(DEFAULT_FILE);
        ensureDefaultProfiles();
    }

    public static void saveProfile(String name) {
        String safe = sanitize(name);
        if (safe.isEmpty()) return;
        saveToFile(PROFILES_DIR.resolve(safe + ".json"));
    }

    public static void loadProfile(String name) {
        String safe = sanitize(name);
        Path file = PROFILES_DIR.resolve(safe + ".json");
        if (Files.exists(file)) {
            loadFromFile(file);
            saveDefault();
        }
    }

    public static void deleteProfile(String name) {
        String safe = sanitize(name);
        Path file = PROFILES_DIR.resolve(safe + ".json");
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
        }
    }

    public static List<String> listProfiles() {
        List<String> names = new ArrayList<>();
        try {
            Files.createDirectories(PROFILES_DIR);
            try (Stream<Path> stream = Files.list(PROFILES_DIR)) {
                stream.filter(p -> p.toString().endsWith(".json"))
                        .map(p -> p.getFileName().toString().replace(".json", ""))
                        .sorted()
                        .forEach(names::add);
            }
        } catch (IOException ignored) {
        }
        return names;
    }

    private static void ensureDefaultProfiles() {
        try {
            Files.createDirectories(PROFILES_DIR);
            if (!Files.exists(PROFILES_DIR.resolve("Winter.json"))) {
                saveToFile(PROFILES_DIR.resolve("Winter.json"));
            }
        } catch (IOException ignored) {
        }
    }

    private static void saveToFile(Path path) {
        try {
            Files.createDirectories(path.getParent());
            JsonObject root = new JsonObject();
            JsonObject modulesObj = new JsonObject();

            for (Module m : ModuleManager.get().getModules()) {
                JsonObject mObj = new JsonObject();
                mObj.addProperty("enabled", m.isEnabled());
                mObj.addProperty("favorite", m.isFavorite());
                mObj.addProperty("keyBind", m.getKeyBind());

                JsonObject settingsObj = new JsonObject();
                for (Setting<?> s : m.getSettings()) {
                    Object v = s.getValue();
                    if (v instanceof Boolean b) {
                        settingsObj.addProperty(s.getName(), b);
                    } else if (v instanceof Number n) {
                        settingsObj.addProperty(s.getName(), n);
                    } else if (v instanceof String str) {
                        settingsObj.addProperty(s.getName(), str);
                    }
                }
                mObj.add("settings", settingsObj);
                modulesObj.add(m.getId(), mObj);
            }
            root.add("modules", modulesObj);
            JsonObject hudObj = new JsonObject();
            for (var entry : HudLayout.all().entrySet()) {
                JsonObject pos = new JsonObject();
                pos.addProperty("x", entry.getValue().nx);
                pos.addProperty("y", entry.getValue().ny);
                hudObj.add(entry.getKey(), pos);
            }
            root.add("hudLayout", hudObj);
            Files.writeString(path, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void loadFromFile(Path path) {
        NotificationManager.setSuppressed(true);
        try {
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
            if (!root.has("modules")) return;
            JsonObject modulesObj = root.getAsJsonObject("modules");

            for (Module m : ModuleManager.get().getModules()) {
                if (!modulesObj.has(m.getId())) continue;
                JsonObject mObj = modulesObj.getAsJsonObject(m.getId());
                if (mObj.has("enabled")) {
                    m.setEnabled(mObj.get("enabled").getAsBoolean());
                }
                if (mObj.has("favorite")) {
                    m.setFavorite(mObj.get("favorite").getAsBoolean());
                }
                if (mObj.has("keyBind")) {
                    m.setKeyBind(mObj.get("keyBind").getAsInt());
                }
                if (mObj.has("settings")) {
                    JsonObject settingsObj = mObj.getAsJsonObject("settings");
                    for (Setting<?> s : m.getSettings()) {
                        if (!settingsObj.has(s.getName())) continue;
                        JsonElement el = settingsObj.get(s.getName());
                        if (s instanceof Setting.BooleanSetting bs) {
                            bs.setValue(el.getAsBoolean());
                        } else if (s instanceof Setting.SliderSetting ss) {
                            ss.setValue(el.getAsDouble());
                        } else if (s instanceof Setting.ModeSetting ms) {
                            ms.setValue(el.getAsString());
                        } else if (s instanceof Setting.ColorSetting cs) {
                            cs.setValue(el.getAsInt());
                        }
                    }
                }
            }
            if (root.has("hudLayout")) {
                JsonObject hudObj = root.getAsJsonObject("hudLayout");
                for (String key : hudObj.keySet()) {
                    JsonObject pos = hudObj.getAsJsonObject(key);
                    HudLayout.WidgetPos wp = HudLayout.get(key);
                    if (pos.has("x")) wp.nx = pos.get("x").getAsFloat();
                    if (pos.has("y")) wp.ny = pos.get("y").getAsFloat();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            NotificationManager.setSuppressed(false);
        }
    }

    private static String sanitize(String name) {
        return name == null ? "" : name.replaceAll("[^a-zA-Z0-9а-яА-ЯёЁ_-]", "_").trim();
    }
}
