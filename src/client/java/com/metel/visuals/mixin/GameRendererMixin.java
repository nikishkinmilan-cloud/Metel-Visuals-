package com.metel.visuals.mixin;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void metel$onBobHurt(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        VisualModules.NoHurtCam mod = ModuleManager.get().getModule(VisualModules.NoHurtCam.class);
        if (mod != null && mod.isEnabled() && mod.intensity.getValue() <= 0.1) {
            ci.cancel();
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void metel$onGetFov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
        VisualModules.OpticalZoom zoom = ModuleManager.get().getModule(VisualModules.OpticalZoom.class);
        if (zoom != null && zoom.isEnabled()) {
            cir.setReturnValue(zoom.zoomFov.getValue().floatValue());
        }
    }
}
