package com.metel.visuals;

import com.metel.visuals.config.ModuleConfig;
import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import com.metel.visuals.ui.ClickGuiScreen;
import com.metel.visuals.ui.HudLayout;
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
import net.minecraft.client.gui.screens.ChatScreen;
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
    private static KeyMapping shahedTestKey;
    private static boolean chatMouseWasDown = false;
    private static double prevChatMouseX = 0.0;
    private static double prevChatMouseY = 0.0;
    private static final java.util.Set<Integer> PRESSED_BINDS = new java.util.HashSet<>();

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

        shahedTestKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.metel.shahed_test",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F8,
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
                HudOverlay.recordClick();
                WorldVisualsRenderer.onPlayerAttack(entity);
                if (entity instanceof LivingEntity living) {
                    boolean crit = player.fallDistance > 0.0F && !player.onGround() && !player.isInWater();
                    float estDmg = crit ? 9.0f : 6.0f;
                    HudOverlay.addDamagePopup(estDmg, crit);
                    HudOverlay.recordHit(living);

                    VisualModules.HitSound hs = ModuleManager.get().getModule(VisualModules.HitSound.class);
                    if (hs != null && hs.isEnabled() && (!hs.critOnly.getValue() || crit)) {
                        String sound = hs.soundType.getValue();
                        float vol = hs.volume.getValue().floatValue();
                        if ("Orb".equals(sound)) {
                            player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, vol, 1.25f);
                        } else if ("Pop".equals(sound)) {
                            player.playSound(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, vol, 1.15f);
                        } else if ("Amethyst".equals(sound)) {
                            player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, vol, 1.2f);
                        } else {
                            player.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), vol, 1.2f);
                        }
                    }
                }
            }
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!MetelSecurity.isVerified() || client.player == null) return;

            while (shahedTestKey.consumeClick()) {
                WorldVisualsRenderer.triggerShahedDemo();
            }

            while (openGuiKey.consumeClick()) {
                if (client.screen instanceof ClickGuiScreen) {
                    client.setScreen(null);
                } else {
                    MetelFontRenderer.get();
                    client.setScreen(new ClickGuiScreen());
                }
            }

            // Double-click & drag hands in ChatScreen
            if (client.screen instanceof ChatScreen) {
                long winHandle = GLFW.glfwGetCurrentContext();
                if (winHandle != 0L) {
                    boolean down = GLFW.glfwGetMouseButton(winHandle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                    boolean rightDown = GLFW.glfwGetMouseButton(winHandle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
                    double[] xs = new double[1];
                    double[] ys = new double[1];
                    GLFW.glfwGetCursorPos(winHandle, xs, ys);
                    double w = Math.max(1.0, client.getWindow().getScreenWidth());
                    double h = Math.max(1.0, client.getWindow().getScreenHeight());
                    double nx = xs[0] / w;
                    double ny = ys[0] / h;

                    if (down && !chatMouseWasDown) {
                        HudLayout.handleHandDoubleClick(nx, ny);
                    } else if (down && HudLayout.getActiveHandEdit() != 0) {
                        HudLayout.dragActiveHand(nx - prevChatMouseX, ny - prevChatMouseY);
                    } else if (rightDown && HudLayout.getActiveHandEdit() != 0) {
                        HudLayout.rotateActiveHand(nx - prevChatMouseX, ny - prevChatMouseY);
                    } else if (!down && chatMouseWasDown && HudLayout.getActiveHandEdit() != 0) {
                        ModuleConfig.saveDefault();
                    }

                    if (HudLayout.getActiveHandEdit() != 0) {
                        if (InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_EQUAL)) {
                            HudLayout.scaleActiveHand(0.5);
                        } else if (InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_MINUS)) {
                            HudLayout.scaleActiveHand(-0.5);
                        } else if (InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_R)) {
                            HudLayout.resetActiveHand();
                            ModuleConfig.saveDefault();
                        }
                    }

                    chatMouseWasDown = down || rightDown;
                    prevChatMouseX = nx;
                    prevChatMouseY = ny;
                }
            } else {
                chatMouseWasDown = false;
                if (!(client.screen instanceof ClickGuiScreen)) {
                    HudLayout.setActiveHandEdit(0);
                }
            }

            // Handle custom module keybinds in-game
            if (client.screen == null) {
                for (com.metel.visuals.module.Module m : ModuleManager.get().getModules()) {
                    int key = m.getKeyBind();
                    if (key > 0) {
                        boolean down = InputConstants.isKeyDown(client.getWindow(), key);
                        if (down && PRESSED_BINDS.add(key)) {
                            m.toggle();
                        } else if (!down) {
                            PRESSED_BINDS.remove(key);
                        }
                    }
                }
            } else {
                PRESSED_BINDS.clear();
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
