package com.metel.visuals.mixin;

import com.metel.visuals.MetelClient;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Unique
    private float metel$zoomFactor = 0f;

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void metel$onBobHurt(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.NoHurtCam mod = ModuleManager.get().getModule(VisualModules.NoHurtCam.class);
        if (mod != null && mod.isEnabled()) {
            ci.cancel();
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void metel$onGetFov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
        if (!useFovSetting || !MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.OpticalZoom zoom = ModuleManager.get().getModule(VisualModules.OpticalZoom.class);
        boolean active = zoom != null && zoom.isEnabled()
                && ("Всегда".equals(zoom.mode.getValue()) || MetelClient.isZoomKeyDown());

        float target = active ? 1f : 0f;
        metel$zoomFactor += (target - metel$zoomFactor) * 0.22f;

        if (metel$zoomFactor > 0.005f && zoom != null) {
            float baseFov = cir.getReturnValue();
            float targetFov = zoom.zoomFov.getValue().floatValue();
            cir.setReturnValue(baseFov + (targetFov - baseFov) * metel$zoomFactor);
        }
    }

    @Inject(method = "getProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void metel$onGetProjectionMatrix(float fov, CallbackInfoReturnable<Matrix4f> cir) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.AspectRatio ar = ModuleManager.get().getModule(VisualModules.AspectRatio.class);
        if (ar != null && ar.isEnabled()) {
            float targetRatio = ar.ratio.getValue().floatValue();
            if (Math.abs(targetRatio - 1.7777f) > 0.01f) {
                Matrix4f mat = new Matrix4f(cir.getReturnValue());
                mat.m00(mat.m00() * (1.7777778f / targetRatio));
                cir.setReturnValue(mat);
            }
        }
    }
}