package com.metel.visuals.mixin;

import com.metel.visuals.ui.MetelTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
public class MinecraftScreenMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen metel$replaceTitleScreen(Screen screen) {
        if (screen instanceof TitleScreen && !(screen instanceof MetelTitleScreen)) {
            if (!MetelTitleScreen.consumeBypass()) {
                return new MetelTitleScreen();
            }
        }
        return screen;
    }
}
