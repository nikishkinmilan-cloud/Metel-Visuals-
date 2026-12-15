package com.metel.visuals.mixin;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import com.metel.visuals.ui.ClickGuiScreen;
import com.metel.visuals.ui.HudLayout;
import com.metel.visuals.ui.WorldVisualsRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "renderPlayerArm", at = @At("HEAD"))
    private void metel$onRenderPlayerArmHead(PoseStack poseStack, SubmitNodeCollector nodeCollector, int packedLight,
                                             float equippedProgress, float swingProgress, HumanoidArm arm, CallbackInfo ci) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
        if (ch == null || !ch.isEnabled()) {
            return;
        }
        boolean right = arm == HumanoidArm.RIGHT;
        float ox = (right ? ch.rightX.getValue() : ch.leftX.getValue()).floatValue();
        float oy = (right ? ch.rightY.getValue() : ch.leftY.getValue()).floatValue();
        float sc = (right ? ch.rightScale.getValue() : ch.leftScale.getValue()).floatValue();
        float rx = (right ? ch.rightRotX.getValue() : ch.leftRotX.getValue()).floatValue();
        float ry = (right ? ch.rightRotY.getValue() : ch.leftRotY.getValue()).floatValue();
        float rz = (right ? ch.rightRotZ.getValue() : ch.leftRotZ.getValue()).floatValue();
        poseStack.translate(ox * 0.65f, oy * 0.55f, 0.0f);
        poseStack.mulPose(Axis.XP.rotationDegrees(rx));
        poseStack.mulPose(Axis.YP.rotationDegrees(ry));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
        poseStack.scale(sc, sc, sc);
    }

    @Inject(method = "renderPlayerArm", at = @At("TAIL"))
    private void metel$onRenderPlayerArmTail(PoseStack poseStack, SubmitNodeCollector nodeCollector, int packedLight,
                                             float equippedProgress, float swingProgress, HumanoidArm arm, CallbackInfo ci) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
        if (ch == null || !ch.isEnabled() || !ch.outline.getValue()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int handEdit = HudLayout.getActiveHandEdit();
        boolean editingScreen = mc.screen instanceof ChatScreen || mc.screen instanceof ClickGuiScreen;
        boolean right = arm == HumanoidArm.RIGHT;
        if (handEdit != 0 && editingScreen && ((right && handEdit == 1) || (!right && handEdit == 2))) {
            WorldVisualsRenderer.renderArmOutline3D(poseStack, right, ch.color.getValue());
        }
    }

    @Inject(method = "applyItemArmTransform", at = @At("TAIL"))
    private void metel$onApplyItemArmTransform(PoseStack poseStack, HumanoidArm arm, float equipProgress, CallbackInfo ci) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.CustomHand ch = ModuleManager.get().getModule(VisualModules.CustomHand.class);
        if (ch == null || !ch.isEnabled()) {
            return;
        }
        boolean right = arm == HumanoidArm.RIGHT;
        float ox = (right ? ch.rightX.getValue() : ch.leftX.getValue()).floatValue();
        float oy = (right ? ch.rightY.getValue() : ch.leftY.getValue()).floatValue();
        float sc = (right ? ch.rightScale.getValue() : ch.leftScale.getValue()).floatValue();
        float rx = (right ? ch.rightRotX.getValue() : ch.leftRotX.getValue()).floatValue();
        float ry = (right ? ch.rightRotY.getValue() : ch.leftRotY.getValue()).floatValue();
        float rz = (right ? ch.rightRotZ.getValue() : ch.leftRotZ.getValue()).floatValue();
        poseStack.translate(ox * 0.65f, oy * 0.55f, 0.0f);
        poseStack.mulPose(Axis.XP.rotationDegrees(rx));
        poseStack.mulPose(Axis.YP.rotationDegrees(ry));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
        poseStack.scale(sc, sc, sc);

        Minecraft mc = Minecraft.getInstance();
        int handEdit = HudLayout.getActiveHandEdit();
        boolean editingScreen = mc.screen instanceof ChatScreen || mc.screen instanceof ClickGuiScreen;
        if (handEdit != 0 && editingScreen && ch.outline.getValue()) {
            boolean matches = (right && handEdit == 1) || (!right && handEdit == 2);
            if (matches) {
                WorldVisualsRenderer.renderHandHighlight3D(poseStack, right, ch.color.getValue());
            }
        }
    }

    @Inject(method = "applyItemArmAttackTransform", at = @At("HEAD"), cancellable = true)
    private void metel$onApplyItemArmAttackTransform(PoseStack poseStack, HumanoidArm arm, float swingProgress, CallbackInfo ci) {
        if (!MetelSecurity.isVerified()) {
            return;
        }
        VisualModules.Animations anim = ModuleManager.get().getModule(VisualModules.Animations.class);
        if (anim == null || !anim.isEnabled()) {
            return;
        }
        String style = anim.style.getValue();
        if ("Обычный".equals(style)) {
            return;
        }
        int dir = arm == HumanoidArm.RIGHT ? 1 : -1;
        float spd = anim.speed.getValue().floatValue();
        float ang = anim.angle.getValue().floatValue();
        float p = Math.min(1f, swingProgress * spd);
        float sin = (float) Math.sin(p * Math.PI);
        float sqrtSin = (float) Math.sin(Math.sqrt(p) * Math.PI);

        if ("1.7".equals(style)) {
            poseStack.translate(dir * (-0.15f * sqrtSin), 0.12f * sin, -0.18f * sin);
            poseStack.mulPose(Axis.YP.rotationDegrees(dir * (45.0f - sqrtSin * 35.0f * ang)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(dir * (-28.0f * sqrtSin * ang)));
            poseStack.mulPose(Axis.XP.rotationDegrees(-62.0f * sqrtSin * ang));
            ci.cancel();
        } else if ("Плавный".equals(style)) {
            poseStack.translate(dir * (-0.10f * sin), 0.08f * sin, -0.14f * sin);
            poseStack.mulPose(Axis.XP.rotationDegrees(-48.0f * sin * ang));
            poseStack.mulPose(Axis.ZP.rotationDegrees(dir * (-18.0f * sin * ang)));
            ci.cancel();
        } else if ("Откидывание".equals(style)) {
            poseStack.translate(dir * (-0.18f * sqrtSin), 0.14f * sin, -0.22f * sqrtSin);
            poseStack.mulPose(Axis.YP.rotationDegrees(dir * (52.0f - sqrtSin * 42.0f * ang)));
            poseStack.mulPose(Axis.XP.rotationDegrees(-70.0f * sqrtSin * ang));
            poseStack.mulPose(Axis.ZP.rotationDegrees(dir * (14.0f * sin * ang)));
            ci.cancel();
        } else if ("Импульс".equals(style)) {
            poseStack.translate(dir * (-0.06f * sin), 0.04f * sin, -0.26f * sqrtSin);
            poseStack.mulPose(Axis.XP.rotationDegrees(-32.0f * sqrtSin * ang));
            poseStack.mulPose(Axis.YP.rotationDegrees(dir * (-16.0f * sin * ang)));
            ci.cancel();
        } else if ("Вращение".equals(style)) {
            poseStack.translate(0.0f, 0.06f * sin, -0.12f * sin);
            poseStack.mulPose(Axis.XP.rotationDegrees(-p * 360.0f * ang));
            ci.cancel();
        }
    }
}
