package cloud.nikishkinmilan.metelvisuals;

import java.util.HashSet;
import java.util.Set;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import cloud.nikishkinmilan.metelvisuals.config.ConfigManager;
import cloud.nikishkinmilan.metelvisuals.events.EventBus;
import cloud.nikishkinmilan.metelvisuals.events.RenderHudEvent;
import cloud.nikishkinmilan.metelvisuals.events.RenderWorldEvent;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.gui.ClickGuiScreen;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleManager;
import cloud.nikishkinmilan.metelvisuals.util.Projector;

/**
 * Client entrypoint: owns the event bus, the module manager and the config,
 * and bridges vanilla/Fabric hooks into the mod's own events.
 */
@Environment(EnvType.CLIENT)
public class MetelVisualsClient implements ClientModInitializer {
    public static final String MOD_ID = "metelvisuals";
    private static final Logger LOGGER = LoggerFactory.getLogger("MetelVisuals");
    /** Seconds between config autosaves while the state is dirty. */
    private static final int AUTOSAVE_INTERVAL_TICKS = 100;

    private static ModuleManager moduleManager;
    private static EventBus eventBus;
    private static ConfigManager configManager;
    private static KeyBinding openGuiKey;
    private final Set<Integer> heldBinds = new HashSet<>();
    private int autosaveCounter;

    public static ModuleManager modules() {
        return moduleManager;
    }

    public static EventBus bus() {
        return eventBus;
    }

    public static ConfigManager config() {
        return configManager;
    }

    @Override
    public void onInitializeClient() {
        eventBus = new EventBus();
        moduleManager = new ModuleManager();
        configManager = new ConfigManager(
                net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());
        moduleManager.registerDefaults();
        // Key binds are polled against the current screen; restore the last
        // session's modules, binds and settings before anything else.
        configManager.load(moduleManager);

        KeyBinding.Category keyCategory = new KeyBinding.Category(
                Identifier.of(MOD_ID, "main"));
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.metelvisuals.opengui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                keyCategory));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> configManager.save(moduleManager));

        // World render end: build the frame projector for ESP-style modules.
        WorldRenderEvents.END_MAIN.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            Projector projector = Projector.of(client.gameRenderer, client.gameRenderer.getCamera(),
                    client.getWindow());
            eventBus.post(new RenderWorldEvent(projector));
        });

        // HUD layer registered after every vanilla element, so overlays draw
        // on top of the standard HUD.
        HudElementRegistry.addLast(
                Identifier.of(MOD_ID, "modules_hud"),
                (graphics, tickCounter) -> eventBus.post(new RenderHudEvent(
                        graphics, MinecraftClient.getInstance())));

        LOGGER.info("Metel Visuals initialized with {} modules", moduleManager.all().size());
    }

    private void onClientTick(MinecraftClient client) {
        eventBus.post(new TickEvent(client));
        pollModuleBinds(client);
        while (openGuiKey.wasPressed()) {
            client.setScreen(new ClickGuiScreen(moduleManager, configManager));
        }
        autosaveIfDirty();
    }

    /** Toggles modules with a bound key, outside the GUI, on press edge. */
    private void pollModuleBinds(MinecraftClient client) {
        // GUI owns the keyboard; binds must not fire while typing or dragging.
        if (client.currentScreen != null || client.player == null) {
            return;
        }
        for (Module module : moduleManager.all()) {
            int bind = module.keyBind();
            if (bind == 0) {
                continue;
            }
            boolean pressed = InputUtil.isKeyPressed(client.getWindow(), bind);
            if (pressed && heldBinds.add(bind)) {
                module.toggle();
            } else if (!pressed) {
                heldBinds.remove(bind);
            }
        }
    }

    private void autosaveIfDirty() {
        if (!moduleManager.isDirty()) {
            return;
        }
        autosaveCounter++;
        if (autosaveCounter >= AUTOSAVE_INTERVAL_TICKS) {
            autosaveCounter = 0;
            configManager.save(moduleManager);
        }
    }
}
