package cloud.nikishkinmilan.metelvisuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import cloud.nikishkinmilan.metelvisuals.gui.ClickGuiScreen;
import cloud.nikishkinmilan.metelvisuals.module.ModuleManager;

/**
 * Client entrypoint: owns the module manager and the ClickGUI open key.
 */
public class MetelVisualsClient implements ClientModInitializer {
    public static final String MOD_ID = "metelvisuals";
    private static final Logger LOGGER = LoggerFactory.getLogger("MetelVisuals");

    private static ModuleManager moduleManager;
    private static KeyBinding openGuiKey;

    public static ModuleManager modules() {
        return moduleManager;
    }

    @Override
    public void onInitializeClient() {
        moduleManager = new ModuleManager();
        moduleManager.registerDefaults();

        KeyBinding.Category keyCategory = new KeyBinding.Category(
                Identifier.of(MOD_ID, "main"));
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.metelvisuals.opengui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                keyCategory));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            moduleManager.tick(client);
            while (openGuiKey.wasPressed()) {
                client.setScreen(new ClickGuiScreen(moduleManager));
            }
        });

        // HUD layer registered after every vanilla element, so the badge and
        // readouts draw on top of the standard HUD.
        HudElementRegistry.addLast(
                Identifier.of(MOD_ID, "modules_hud"),
                (graphics, tickCounter) -> moduleManager.renderHud(
                        graphics, MinecraftClient.getInstance()));

        LOGGER.info("Metel Visuals initialized with {} modules", moduleManager.all().size());
    }
}
