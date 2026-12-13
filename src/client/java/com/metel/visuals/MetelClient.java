package com.metel.visuals;

import com.metel.visuals.config.ModuleConfig;
import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import com.metel.visuals.ui.ClickGuiScreen;
import com.metel.visuals.ui.HudOverlay;
import com.metel.visuals.ui.WorldVisualsRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MetelClient implements ClientModInitializer {
    public static final String MOD_ID = "metel";
    private static final Logger LOGGER = LoggerFactory.getLogger("MetelVisuals");

    private static KeyMapping openGuiKey;
    private static KeyMapping zoomKey;

    @Override
    public void onInitializeClient() {
        if (!MetelSecurity.verify()) {
            LOGGER.error("[Metel] Защита: запуск возможен только через официальный лаунчер Metel.");
            return;
        }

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

        WorldRenderEvents.AFTER_ENTITIES.register(WorldVisualsRenderer::render);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!MetelSecurity.isVerified()) {
                return InteractionResult.PASS;
            }
            if (world.isClientSide() && player == Minecraft.getInstance().player) {
                WorldVisualsRenderer.onPlayerAttack(entity);
                if (entity instanceof LivingEntity) {
                    boolean crit = player.fallDistance > 0.0F && !player.onGround() && !player.isInWater();
                    float estDmg = crit ? 9.0f : 6.0f;
                    HudOverlay.addDamagePopup(estDmg, crit);

                    VisualModules.HitSounds hs = ModuleManager.get().getModule(VisualModules.HitSounds.class);
                    if (hs != null && hs.isEnabled() && (!hs.critOnly.getValue() || crit)) {
                        String sound = hs.soundType.getValue();
                        if ("Orb".equals(sound)) {
                            player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.85f, 1.25f);
                        } else if ("Pop".equals(sound)) {
                            player.playSound(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1.0f, 1.15f);
                        } else {
                            player.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 0.9f, 1.2f);
                        }
                    }
                }
            }
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!MetelSecurity.isVerified() || client.player == null) return;

            while (openGuiKey.consumeClick()) {
                if (client.screen instanceof ClickGuiScreen) {
                    client.setScreen(null);
                } else {
                    MetelFontRenderer.get();
                    client.setScreen(new ClickGuiScreen());
                }
            }

            WorldVisualsRenderer.onClientTick();
            ModuleManager.get().onTick();
        });
    }

    public static boolean isZoomKeyDown() {
        if (!MetelSecurity.isVerified()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) {
            return false;
        }
        return (zoomKey != null && zoomKey.isDown())
                || InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_C);
    }
}
