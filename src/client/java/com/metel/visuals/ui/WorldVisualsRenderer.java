package com.metel.visuals.ui;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.security.MetelSecurity;
import com.metel.visuals.module.impl.VisualModules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * 3D World Visuals renderer (Jump Circles, Trails, Target ESP, China Hat, Hit Particles,
 * Hit Bubbles, Entity Hitboxes, and Block Highlight).
 */
public final class WorldVisualsRenderer {
    private static final List<JumpCircle> CIRCLES = new ArrayList<>();
    private static final List<TrailPoint> TRAIL = new ArrayList<>();
    private static final List<HitParticle> HIT_PARTICLES = new ArrayList<>();
    private static final List<HitBubble> HIT_BUBBLES = new ArrayList<>();
    private static final Random RNG = new Random();

    private static boolean wasOnGround = true;
    private static LivingEntity lastTarget = null;
    private static long lastTargetTime = 0L;

    private WorldVisualsRenderer() {
    }

    public static void onPlayerAttack(Entity target) {
        if (target instanceof LivingEntity living) {
            lastTarget = living;
            lastTargetTime = System.currentTimeMillis();

            double cx = target.getX();
            double cy = target.getY() + target.getBbHeight() * 0.55;
            double cz = target.getZ();

            VisualModules.HitParticles hp = ModuleManager.get().getModule(VisualModules.HitParticles.class);
            if (hp != null && hp.isEnabled()) {
                int count = hp.amount.getValue().intValue();
                for (int i = 0; i < count; i++) {
                    double vx = (RNG.nextDouble() - 0.5) * 0.16;
                    double vy = RNG.nextDouble() * 0.12 + 0.02;
                    double vz = (RNG.nextDouble() - 0.5) * 0.16;
                    HIT_PARTICLES.add(new HitParticle(cx, cy, cz, vx, vy, vz, System.currentTimeMillis()));
                }
            }

            VisualModules.HitBubbles hb = ModuleManager.get().getModule(VisualModules.HitBubbles.class);
            if (hb != null && hb.isEnabled()) {
                HIT_BUBBLES.add(new HitBubble(cx, cy, cz, System.currentTimeMillis()));
            }
        }
    }

    public static LivingEntity getActiveTarget() {
        if (lastTarget == null || !lastTarget.isAlive() || System.currentTimeMillis() - lastTargetTime > 4500L) {
            return null;
        }
        return lastTarget;
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean onGround = mc.player.onGround();
        if (wasOnGround && !onGround && mc.player.getDeltaMovement().y > 0.08) {
            VisualModules.JumpCircles jc = ModuleManager.get().getModule(VisualModules.JumpCircles.class);
            if (jc != null && jc.isEnabled()) {
                CIRCLES.add(new JumpCircle(mc.player.getX(), mc.player.getY() + 0.02, mc.player.getZ(), System.currentTimeMillis()));
            }
        }
        wasOnGround = onGround;

        VisualModules.Trails trails = ModuleManager.get().getModule(VisualModules.Trails.class);
        if (trails != null && trails.isEnabled()) {
            Vec3 pos = mc.player.position();
            if (TRAIL.isEmpty() || TRAIL.get(TRAIL.size() - 1).pos.distanceToSqr(pos) > 0.015) {
                TRAIL.add(new TrailPoint(pos.add(0, 0.25, 0), System.currentTimeMillis()));
            }
            int maxLen = trails.length.getValue().intValue();
            while (TRAIL.size() > maxLen) {
                TRAIL.remove(0);
            }
        } else if (!TRAIL.isEmpty()) {
            TRAIL.clear();
        }

        Iterator<HitParticle> it = HIT_PARTICLES.iterator();
        long now = System.currentTimeMillis();
        while (it.hasNext()) {
            HitParticle p = it.next();
            if (now - p.spawnTime > 750L) {
                it.remove();
                continue;
            }
            p.x += p.vx;
            p.y += p.vy;
            p.z += p.vz;
            p.vy -= 0.006;
        }
    }

    public static void render(WorldRenderContext context) {
        if (!MetelSecurity.isVerified()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        PoseStack poseStack = context.matrices();
        MultiBufferSource consumers = context.consumers();
        if (poseStack == null || consumers == null) return;

        Vec3 camPos = mc.gameRenderer.getMainCamera().position();
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();

        VertexConsumer quads = consumers.getBuffer(RenderTypes.debugQuads());

        renderJumpCircles(mat, quads);
        renderTrails(mat, quads);
        renderTargetEsp(mat, quads);
        renderChinaHat(mat, quads, mc);
        renderHitParticles(mat, quads);
        renderHitBubbles(mat, quads);
        renderEntityHitboxes(mat, quads, mc);
        renderBlockHighlight(mat, quads, mc);

        poseStack.popPose();
    }

    private static void renderJumpCircles(Matrix4f mat, VertexConsumer vc) {
        VisualModules.JumpCircles jc = ModuleManager.get().getModule(VisualModules.JumpCircles.class);
        if (jc == null || !jc.isEnabled()) return;

        long now = System.currentTimeMillis();
        float maxR = jc.radius.getValue().floatValue();
        boolean doubled = "Двойное".equals(jc.style.getValue());
        int col = jc.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

        Iterator<JumpCircle> it = CIRCLES.iterator();
        while (it.hasNext()) {
            JumpCircle c = it.next();
            float age = (now - c.time) / 900f;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            float rad = 0.2f + age * maxR;
            float thickness = 0.09f * (1f - age * 0.6f);
            int alpha = Math.round(210 * (1f - age));
            drawRing(mat, vc, (float) c.x, (float) c.y, (float) c.z, rad, rad + thickness, 32, r, g, b, alpha);
            if (doubled) {
                float inner = Math.max(0.08f, rad * 0.68f);
                drawRing(mat, vc, (float) c.x, (float) c.y + 0.01f, (float) c.z, inner, inner + thickness * 0.7f, 28, 224, 242, 254, Math.round(alpha * 0.7f));
            }
        }
    }

    private static void renderTrails(Matrix4f mat, VertexConsumer vc) {
        VisualModules.Trails trails = ModuleManager.get().getModule(VisualModules.Trails.class);
        if (trails == null || !trails.isEnabled() || TRAIL.size() < 2) return;

        int col = trails.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float height = 0.45f;

        for (int i = 0; i < TRAIL.size() - 1; i++) {
            float t1 = (float) i / TRAIL.size();
            float t2 = (float) (i + 1) / TRAIL.size();
            Vec3 p1 = TRAIL.get(i).pos;
            Vec3 p2 = TRAIL.get(i + 1).pos;
            int a1 = Math.round(160 * t1);
            int a2 = Math.round(160 * t2);

            vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a1);
            vc.addVertex(mat, (float) p1.x, (float) p1.y + height * t1, (float) p1.z).setColor(224, 242, 254, a1);
            vc.addVertex(mat, (float) p2.x, (float) p2.y + height * t2, (float) p2.z).setColor(224, 242, 254, a2);
            vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a2);
        }
    }

    private static void renderTargetEsp(Matrix4f mat, VertexConsumer vc) {
        VisualModules.TargetEsp esp = ModuleManager.get().getModule(VisualModules.TargetEsp.class);
        LivingEntity target = getActiveTarget();
        if (esp == null || !esp.isEnabled() || target == null) return;

        double t = System.currentTimeMillis() * 0.003 * esp.speed.getValue();
        float y1 = (float) ((Math.sin(t) * 0.5 + 0.5) * target.getBbHeight());
        float rad = target.getBbWidth() * 0.78f;

        int col = esp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        drawRing(mat, vc, (float) target.getX(), (float) target.getY() + y1, (float) target.getZ(),
                rad, rad + 0.07f, 32, r, g, b, 215);

        if ("Двойное".equals(esp.style.getValue())) {
            float y2 = (float) ((Math.cos(t) * 0.5 + 0.5) * target.getBbHeight());
            drawRing(mat, vc, (float) target.getX(), (float) target.getY() + y2, (float) target.getZ(),
                    rad * 0.85f, rad * 0.85f + 0.05f, 28, 224, 242, 254, 175);
        }
    }

    private static void renderChinaHat(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.ChinaHat hat = ModuleManager.get().getModule(VisualModules.ChinaHat.class);
        if (hat == null || !hat.isEnabled() || mc.options.getCameraType().isFirstPerson()) return;

        int col = hat.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        int alpha = Math.round(hat.opacity.getValue().floatValue() * 2.2f);

        float cx = (float) mc.player.getX();
        float cy = (float) (mc.player.getY() + mc.player.getBbHeight() + 0.08);
        float cz = (float) mc.player.getZ();
        float rad = 0.56f;
        float tipY = cy + 0.28f;

        int segs = 28;
        for (int i = 0; i < segs; i++) {
            double a1 = (Math.PI * 2.0 * i) / segs;
            double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
            float x1 = cx + (float) Math.cos(a1) * rad;
            float z1 = cz + (float) Math.sin(a1) * rad;
            float x2 = cx + (float) Math.cos(a2) * rad;
            float z2 = cz + (float) Math.sin(a2) * rad;

            vc.addVertex(mat, cx, tipY, cz).setColor(240, 249, 255, alpha);
            vc.addVertex(mat, x1, cy, z1).setColor(r, g, b, alpha);
            vc.addVertex(mat, x2, cy, z2).setColor(r, g, b, alpha);
            vc.addVertex(mat, cx, tipY, cz).setColor(240, 249, 255, alpha);
        }
    }

    private static void renderHitParticles(Matrix4f mat, VertexConsumer vc) {
        VisualModules.HitParticles hp = ModuleManager.get().getModule(VisualModules.HitParticles.class);
        if (hp == null || !hp.isEnabled() || HIT_PARTICLES.isEmpty()) return;

        int col = hp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        long now = System.currentTimeMillis();

        for (HitParticle p : HIT_PARTICLES) {
            float age = (now - p.spawnTime) / 750f;
            int a = Math.round(230 * (1f - age));
            float s = 0.055f * (1f - age * 0.4f);
            float x = (float) p.x, y = (float) p.y, z = (float) p.z;
            drawCube(mat, vc, x - s, y - s, z - s, x + s, y + s, z + s, r, g, b, a);
        }
    }

    private static void renderHitBubbles(Matrix4f mat, VertexConsumer vc) {
        VisualModules.HitBubbles hb = ModuleManager.get().getModule(VisualModules.HitBubbles.class);
        if (hb == null || !hb.isEnabled() || HIT_BUBBLES.isEmpty()) return;

        int col = hb.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float maxS = hb.size.getValue().floatValue();
        long now = System.currentTimeMillis();

        Iterator<HitBubble> it = HIT_BUBBLES.iterator();
        while (it.hasNext()) {
            HitBubble bubble = it.next();
            float age = (now - bubble.time) / 550f;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            float rad = 0.15f + age * maxS;
            int a = Math.round(180 * (1f - age));
            drawRing(mat, vc, (float) bubble.x, (float) bubble.y, (float) bubble.z,
                    rad, rad + 0.06f, 24, r, g, b, a);
        }
    }

    private static void renderEntityHitboxes(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.EntityHitboxes eh = ModuleManager.get().getModule(VisualModules.EntityHitboxes.class);
        if (eh == null || !eh.isEnabled()) return;

        int col = eh.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity)) continue;
            if (eh.playersOnly.getValue() && !(e instanceof Player)) continue;
            if (e.distanceToSqr(mc.player) > 2500.0) continue;

            AABB box = e.getBoundingBox();
            drawCube(mat, vc, (float) box.minX, (float) box.minY, (float) box.minZ,
                    (float) box.maxX, (float) box.maxY, (float) box.maxZ, r, g, b, 42);
        }
    }

    private static void renderBlockHighlight(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.BlockHighlight bh = ModuleManager.get().getModule(VisualModules.BlockHighlight.class);
        if (bh == null || !bh.isEnabled()) return;
        if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK) return;

        BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
        int col = bh.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float e = 0.004f;
        drawCube(mat, vc, pos.getX() - e, pos.getY() - e, pos.getZ() - e,
                pos.getX() + 1 + e, pos.getY() + 1 + e, pos.getZ() + 1 + e, r, g, b, 55);
    }

    private static void drawRing(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                 float innerR, float outerR, int segs, int r, int g, int b, int a) {
        for (int i = 0; i < segs; i++) {
            double a1 = (Math.PI * 2.0 * i) / segs;
            double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
            float cos1 = (float) Math.cos(a1), sin1 = (float) Math.sin(a1);
            float cos2 = (float) Math.cos(a2), sin2 = (float) Math.sin(a2);

            vc.addVertex(mat, cx + cos1 * innerR, cy, cz + sin1 * innerR).setColor(r, g, b, a);
            vc.addVertex(mat, cx + cos1 * outerR, cy, cz + sin1 * outerR).setColor(224, 242, 254, a);
            vc.addVertex(mat, cx + cos2 * outerR, cy, cz + sin2 * outerR).setColor(224, 242, 254, a);
            vc.addVertex(mat, cx + cos2 * innerR, cy, cz + sin2 * innerR).setColor(r, g, b, a);
        }
    }

    private static void drawCube(Matrix4f mat, VertexConsumer vc, float x1, float y1, float z1,
                                 float x2, float y2, float z2, int r, int g, int b, int a) {
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y1, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z2).setColor(r, g, b, a);

        vc.addVertex(mat, x1, y2, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z1).setColor(r, g, b, a);

        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y2, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y1, z1).setColor(r, g, b, a);

        vc.addVertex(mat, x1, y1, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y1, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y2, z2).setColor(r, g, b, a);

        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y2, z1).setColor(r, g, b, a);

        vc.addVertex(mat, x2, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y1, z2).setColor(r, g, b, a);
    }

    private record JumpCircle(double x, double y, double z, long time) {
    }

    private record TrailPoint(Vec3 pos, long time) {
    }

    private record HitBubble(double x, double y, double z, long time) {
    }

    private static final class HitParticle {
        double x, y, z, vx, vy, vz;
        final long spawnTime;

        HitParticle(double x, double y, double z, double vx, double vy, double vz, long spawnTime) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.spawnTime = spawnTime;
        }
    }
}
