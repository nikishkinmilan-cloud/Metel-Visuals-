package com.metel.visuals.mixin;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AtmosphericFogEnvironment.class)
public class AtmosphericFogEnvironmentMixin {
    @Inject(method = "getBaseColor", at = @At("RETURN"), cancellable = true)
    private void metel$onGetBaseColor(ClientLevel level, Camera camera, int renderDistance, float partialTick,
                                      CallbackInfoReturnable<Integer> cir) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.WorldCustomizer wc = ModuleManager.get().getModule(VisualModules.WorldCustomizer.class);
        if (wc == null || !wc.isEnabled() || !wc.fog.getValue()) {
            return;
        }
        int base = cir.getReturnValue();
        int target = wc.color.getValue();
        float mix = Math.max(0.25f, Math.min(0.95f, wc.fogDensity.getValue().floatValue() / 100f));

        int br = (base >> 16) & 0xFF, bg = (base >> 8) & 0xFF, bb = base & 0xFF;
        int tr = (target >> 16) & 0xFF, tg = (target >> 8) & 0xFF, tb = target & 0xFF;
        int r = Math.round(br + (tr - br) * mix);
        int g = Math.round(bg + (tg - bg) * mix);
        int b = Math.round(bb + (tb - bb) * mix);
        cir.setReturnValue((0xFF << 24) | (r << 16) | (g << 8) | b);
    }

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void metel$onSetupFog(FogData fogData, Camera camera, ClientLevel level, float renderDistance,
                                  DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.WorldCustomizer wc = ModuleManager.get().getModule(VisualModules.WorldCustomizer.class);
        if (wc == null || !wc.isEnabled() || !wc.fog.getValue()) {
            return;
        }
        float d = Math.max(0.15f, Math.min(1.0f, wc.fogDensity.getValue().floatValue() / 100f));
        float dist = Math.max(32f, renderDistance);
        float targetStart = Math.max(2f, dist * (0.28f - d * 0.22f));
        float targetEnd = Math.max(targetStart + 16f, dist * (1.05f - d * 0.62f));
        fogData.environmentalStart = Math.min(fogData.environmentalStart, targetStart);
        fogData.environmentalEnd = Math.min(fogData.environmentalEnd, targetEnd);
        fogData.renderDistanceStart = Math.min(fogData.renderDistanceStart, targetStart);
        fogData.renderDistanceEnd = Math.min(fogData.renderDistanceEnd, targetEnd);
        fogData.skyEnd = Math.min(fogData.skyEnd, targetEnd * 1.15f);
    }
}
