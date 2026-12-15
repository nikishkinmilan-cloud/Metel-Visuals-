package cloud.nikishkinmilan.metelvisuals.module.modules.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.events.TickEvent;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.module.settings.SliderSetting;

/**
 * AutoTotem: swaps a totem of undying into the offhand when the player's
 * health drops below the threshold. Uses the vanilla inventory swap action
 * (button 40 = offhand), exactly like pressing the inventory swap key.
 */
public final class AutoTotemModule extends Module {
    /** Ticks between swap attempts, so a failed swap never spams clicks. */
    private static final int SWAP_COOLDOWN_TICKS = 10;

    private final SliderSetting healthThreshold = addSetting(
            new SliderSetting("Health", "Swap below this health, hearts", 5, 1, 10, 0));

    private int cooldown;

    public AutoTotemModule() {
        super("AutoTotem", "Keep a totem in the offhand at low health", ModuleCategory.COMBAT);
    }

    @Subscribe
    public void onTick(TickEvent event) {
        MinecraftClient client = event.client();
        ClientPlayerEntity player = client.player;
        if (player == null || cooldown > 0) {
            cooldown = Math.max(0, cooldown - 1);
            return;
        }
        if (player.getHealth() >= healthThreshold.getInt() * 2.0f) {
            return;
        }
        if (player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
            return;
        }

        int totemSlot = findTotemSlot(player);
        if (totemSlot >= 0) {
            // SWAP with button 40 is the vanilla offhand swap.
            client.interactionManager.clickSlot(player.playerScreenHandler.syncId, totemSlot, 40,
                    SlotActionType.SWAP, player);
            cooldown = SWAP_COOLDOWN_TICKS;
        }
    }

    /** Container slot index of the first totem in the inventory, or -1. */
    private int findTotemSlot(ClientPlayerEntity player) {
        var handler = player.playerScreenHandler;
        for (int i = 0; i < handler.slots.size(); i++) {
            Item item = handler.slots.get(i).getStack().getItem();
            if (item == Items.TOTEM_OF_UNDYING) {
                return i;
            }
        }
        return -1;
    }
}
