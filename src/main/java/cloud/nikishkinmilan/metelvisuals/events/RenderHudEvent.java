package cloud.nikishkinmilan.metelvisuals.events;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Fired every HUD frame after vanilla HUD elements have rendered. */
public record RenderHudEvent(DrawContext graphics, MinecraftClient client) {
}
