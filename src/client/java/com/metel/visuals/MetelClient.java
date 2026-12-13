package com.metel.visuals;

import com.metel.visuals.config.ModuleConfig;
import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.ui.ClickGuiScreen;
import com.metel.visuals.ui.HudOverlay;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class MetelClient implements ClientModInitializer {
    public static final String MOD_ID = "metel";

    private static KeyMapping openGuiKey;
    private static KeyMapping zoomKey;

    @Override
    public void onInitializeClient() {
        ModuleManager.get();
        ModuleConfig.loadDefault();

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.metel.clickgui",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
        ));

        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.metel.zoom",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                KeyMapping.Category.MISC
        ));

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
                HudOverlay::render
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            while (openGuiKey.consumeClick()) {
                if (client.screen instanceof ClickGuiScreen) {
                    client.setScreen(null);
                } else {
                    MetelFontRenderer.get();
                    client.setScreen(new ClickGuiScreen());
                }
            }

            VisualModules.OpticalZoom zoom = ModuleManager.get().getModule(VisualModules.OpticalZoom.class);
            if (zoom != null) {
                zoom.setEnabled(zoomKey.isDown());
            }

            ModuleManager.get().onTick();
        });
    }
}
