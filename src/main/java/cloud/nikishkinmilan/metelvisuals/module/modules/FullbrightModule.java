package cloud.nikishkinmilan.metelvisuals.module.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;

import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;

/**
 * Brightness boost through the vanilla gamma option. Remembers the value the
 * player had before enabling and restores it on disable.
 */
public final class FullbrightModule extends Module {
    private static final double BOOSTED_GAMMA = 16.0;

    private Double previousGamma;

    public FullbrightModule() {
        super("Fullbright", "Maximum brightness without potions", ModuleCategory.MISC);
    }

    @Override
    public void tick(MinecraftClient client) {
        gammaOption(client.options).setValue(BOOSTED_GAMMA);
    }

    @Override
    protected void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        SimpleOption<Double> gamma = gammaOption(client.options);
        previousGamma = gamma.getValue();
        gamma.setValue(BOOSTED_GAMMA);
    }

    @Override
    protected void onDisable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (previousGamma != null) {
            gammaOption(client.options).setValue(previousGamma);
            previousGamma = null;
        }
    }

    @SuppressWarnings("unchecked")
    private static SimpleOption<Double> gammaOption(GameOptions options) {
        // Yarn exposes gamma as SimpleOption<Double>; the cast documents the
        // generic type the option registry actually stores.
        return (SimpleOption<Double>) (SimpleOption<?>) options.getGamma();
    }
}
