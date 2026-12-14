package com.metel.visuals.mixin;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.ClientLevelData.class)
public class ClientLevelDataMixin {
    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
    private void metel$onGetDayTime(CallbackInfoReturnable<Long> cir) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.TimeChanger tc = ModuleManager.get().getModule(VisualModules.TimeChanger.class);
        if (tc != null && tc.isEnabled()) {
            cir.setReturnValue(tc.time.getValue().longValue());
        }
    }
}
