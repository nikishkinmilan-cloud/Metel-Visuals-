package cloud.nikishkinmilan.metelvisuals.events;

import net.minecraft.client.MinecraftClient;

/** Fired once per client tick. */
public record TickEvent(MinecraftClient client) {
}
