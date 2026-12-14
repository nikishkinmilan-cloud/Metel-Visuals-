package com.metel.visuals.ui;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.joml.Vector3fc;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import java.util.Optional;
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
 * 3D World Visuals & Combat renderer.
 */
public final class WorldVisualsRenderer {
    private static final List<JumpCircle> CIRCLES = new ArrayList<>();
    private static final List<TrailPoint> TRAIL = new ArrayList<>();
    private static final List<HitParticle> HIT_PARTICLES = new ArrayList<>();
    private static final List<HitBubble> HIT_BUBBLES = new ArrayList<>();
    private static final List<WorldParticle> WORLD_PARTICLES = new ArrayList<>();
    private static final List<KillBurst> KILL_BURSTS = new ArrayList<>();
    private static final Random RNG = new Random();

    private static final Identifier TEX_GLOW = Identifier.fromNamespaceAndPath("metel", "textures/effects/glow.png");
    private static final Identifier TEX_RUNE = Identifier.fromNamespaceAndPath("metel", "textures/effects/circle_rune.png");
    private static final Identifier TEX_STAR = Identifier.fromNamespaceAndPath("metel", "textures/effects/star.png");
    private static final Identifier TEX_SPARKLE = Identifier.fromNamespaceAndPath("metel", "textures/effects/sparkle.png");
    private static final Identifier TEX_SNOW = Identifier.fromNamespaceAndPath("metel", "textures/effects/snowflake.png");

    private static boolean wasOnGround = true;
    private static LivingEntity lastTarget = null;
    private static Vec3 lastTargetPos = null;
    private static long lastTargetTime = 0L;
    private static LivingEntity aimTarget = null;
    private static long aimTargetTime = 0L;
    private static long hitColorEndTime = 0L;
    private static boolean killTriggeredForTarget = false;

    private WorldVisualsRenderer() {
    }

    public static void onPlayerAttack(Entity target) {
        if (target instanceof LivingEntity living) {
            if (lastTarget != living) {
                killTriggeredForTarget = false;
            }
            lastTarget = living;
            lastTargetPos = living.position();
            lastTargetTime = System.currentTimeMillis();

            VisualModules.HitColor hc = ModuleManager.get().getModule(VisualModules.HitColor.class);
            if (hc != null && hc.isEnabled()) {
                hitColorEndTime = lastTargetTime + hc.duration.getValue().longValue();
            }

            double cx = target.getX();
            double cy = target.getY() + target.getBbHeight() * 0.55;
            double cz = target.getZ();

            VisualModules.HitParticles hp = ModuleManager.get().getModule(VisualModules.HitParticles.class);
            if (hp != null && hp.isEnabled()) {
                int count = hp.amount.getValue().intValue();
                double spd = hp.speed.getValue() * 0.14;
                double spr = hp.spread.getValue();
                for (int i = 0; i < count; i++) {
                    double vx = (RNG.nextDouble() - 0.5) * spd * spr * 1.4;
                    double vy = (RNG.nextDouble() * 0.8 + 0.15) * spd;
                    double vz = (RNG.nextDouble() - 0.5) * spd * spr * 1.4;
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
        long now = System.currentTimeMillis();
        if (aimTarget != null && aimTarget.isAlive() && now - aimTargetTime <= 1500L) {
            return aimTarget;
        }
        if (lastTarget != null && lastTarget.isAlive() && now - lastTargetTime <= 3500L) {
            return lastTarget;
        }
        return null;
    }

    public static LivingEntity getTargetEspTarget(boolean onlyOnAim) {
        long now = System.currentTimeMillis();
        if (aimTarget != null && aimTarget.isAlive() && now - aimTargetTime <= 350L) {
            return aimTarget;
        }
        if (!onlyOnAim && lastTarget != null && lastTarget.isAlive() && now - lastTargetTime <= 3500L) {
            return lastTarget;
        }
        return null;
    }

    private static LivingEntity getAimedLivingEntity(Minecraft mc, double maxDist) {
        if (mc.crosshairPickEntity instanceof LivingEntity direct && direct.isAlive() && direct != mc.player) {
            return direct;
        }
        if (mc.player == null || mc.level == null) return null;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Vec3 end = eye.add(look.scale(maxDist));
        LivingEntity best = null;
        double bestDistSq = maxDist * maxDist;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity living) || !living.isAlive()) continue;
            double dSq = living.distanceToSqr(mc.player);
            if (dSq > bestDistSq + 9.0) continue;
            AABB box = living.getBoundingBox().inflate(0.28);
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isPresent()) {
                double hd = eye.distanceToSqr(hit.get());
                if (hd < bestDistSq) {
                    bestDistSq = hd;
                    best = living;
                }
            }
        }
        return best;
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        long now = System.currentTimeMillis();

        LivingEntity aimed = getAimedLivingEntity(mc, 8.0);
        if (aimed != null) {
            aimTarget = aimed;
            aimTargetTime = now;
        }

        // Check if attacked target died or disappeared/teleported on server -> trigger Kill Effect
        if (lastTarget != null && !killTriggeredForTarget && now - lastTargetTime < 5000L) {
            boolean died = !lastTarget.isAlive() || lastTarget.getHealth() <= 0f || lastTarget.isRemoved();
            boolean teleportedOnDeath = lastTargetPos != null && lastTarget.position().distanceToSqr(lastTargetPos) > 64.0;
            if (died || teleportedOnDeath) {
                killTriggeredForTarget = true;
                VisualModules.KillEffect ke = ModuleManager.get().getModule(VisualModules.KillEffect.class);
                if (ke != null && ke.isEnabled()) {
                    Vec3 burstPos = (teleportedOnDeath && lastTargetPos != null)
                            ? lastTargetPos.add(0, lastTarget.getBbHeight() * 0.5, 0)
                            : lastTarget.position().add(0, lastTarget.getBbHeight() * 0.5, 0);
                    spawnKillBurst(mc.player.position().add(0, 1.2, 0), burstPos, ke);
                }
            } else {
                lastTargetPos = lastTarget.position();
            }
        }

        boolean onGround = mc.player.onGround();
        if (wasOnGround && !onGround && mc.player.getDeltaMovement().y > 0.08) {
            VisualModules.JumpCircles jc = ModuleManager.get().getModule(VisualModules.JumpCircles.class);
            if (jc != null && jc.isEnabled()) {
                CIRCLES.add(new JumpCircle(mc.player.getX(), mc.player.getY() + 0.02, mc.player.getZ(), now));
            }
        }
        wasOnGround = onGround;

        VisualModules.Trails trails = ModuleManager.get().getModule(VisualModules.Trails.class);
        if (trails != null && trails.isEnabled()) {
            Vec3 pos = mc.player.position();
            if (TRAIL.isEmpty() || TRAIL.get(TRAIL.size() - 1).pos.distanceToSqr(pos) > 0.015) {
                TRAIL.add(new TrailPoint(pos.add(0, 0.22, 0), now));
            }
            int maxLen = trails.length.getValue().intValue();
            while (TRAIL.size() > maxLen) {
                TRAIL.remove(0);
            }
        } else if (!TRAIL.isEmpty()) {
            TRAIL.clear();
        }

        // Update Hit Particles
        VisualModules.HitParticles hp = ModuleManager.get().getModule(VisualModules.HitParticles.class);
        long hpLife = hp != null ? (long) (hp.duration.getValue() * 1000.0) : 850L;
        Iterator<HitParticle> it = HIT_PARTICLES.iterator();
        while (it.hasNext()) {
            HitParticle p = it.next();
            if (now - p.spawnTime > hpLife) {
                it.remove();
                continue;
            }
            p.x += p.vx;
            p.y += p.vy;
            p.z += p.vz;
            p.vy -= 0.0055;
        }

        // Update Kill Bursts (Хашед shards physics)
        Iterator<KillBurst> kit = KILL_BURSTS.iterator();
        while (kit.hasNext()) {
            KillBurst kb = kit.next();
            if (now - kb.spawnTime > kb.durationMs) {
                kit.remove();
                continue;
            }
            if (now - kb.spawnTime >= kb.detonateDelayMs) {
                for (KillShard s : kb.shards) {
                    s.prevX = s.x;
                    s.prevY = s.y;
                    s.prevZ = s.z;
                    s.x += s.vx;
                    s.y += s.vy;
                    s.z += s.vz;
                    s.vy -= 0.014;
                    s.vx *= 0.96;
                    s.vz *= 0.96;
                }
            }
        }

        // Ambient World Particles
        VisualModules.WorldParticles wp = ModuleManager.get().getModule(VisualModules.WorldParticles.class);
        if (wp != null && wp.isEnabled()) {
            int targetCount = wp.count.getValue().intValue();
            double spdMul = wp.speed.getValue();
            while (WORLD_PARTICLES.size() < targetCount) {
                WORLD_PARTICLES.add(spawnWorldParticle(mc.player.getX(), mc.player.getY(), mc.player.getZ(), spdMul));
            }
            while (WORLD_PARTICLES.size() > targetCount) {
                WORLD_PARTICLES.remove(WORLD_PARTICLES.size() - 1);
            }
            for (int i = 0; i < WORLD_PARTICLES.size(); i++) {
                WorldParticle p = WORLD_PARTICLES.get(i);
                p.x += (p.vx + Math.sin(now * 0.0018 + p.phase) * 0.005) * spdMul;
                p.y += p.vy * spdMul;
                p.z += (p.vz + Math.cos(now * 0.0018 + p.phase) * 0.005) * spdMul;
                double dx = p.x - mc.player.getX();
                double dy = p.y - mc.player.getY();
                double dz = p.z - mc.player.getZ();
                if (dx * dx + dz * dz > 144.0 || dy < -2.0 || dy > 8.0 || now - p.spawnTime > 7000L) {
                    WORLD_PARTICLES.set(i, spawnWorldParticle(mc.player.getX(), mc.player.getY(), mc.player.getZ(), spdMul));
                }
            }
        } else if (!WORLD_PARTICLES.isEmpty()) {
            WORLD_PARTICLES.clear();
        }
    }

    private static void spawnKillBurst(Vec3 from, Vec3 targetPos, VisualModules.KillEffect ke) {
        String mode = ke.style.getValue();
        long delay = ("Шахед".equals(mode) || "Хашед".equals(mode)) ? 520L : 0L;
        long dur = (long) (ke.duration.getValue() * 1000.0) + delay;
        float sc = ke.size.getValue().floatValue();
        int shardCount = ("Шахед".equals(mode) || "Супернова".equals(mode)) ? 38 : 28;
        List<KillShard> shards = new ArrayList<>(shardCount);
        for (int i = 0; i < shardCount; i++) {
            double theta = RNG.nextDouble() * Math.PI * 2.0;
            double phi = (RNG.nextDouble() - 0.35) * Math.PI;
            double speed = (0.14 + RNG.nextDouble() * 0.24) * sc;
            double vx = Math.cos(theta) * Math.cos(phi) * speed;
            double vy = (Math.sin(phi) + 0.45) * speed;
            double vz = Math.sin(theta) * Math.cos(phi) * speed;
            shards.add(new KillShard(targetPos.x, targetPos.y, targetPos.z, vx, vy, vz));
        }
        Vec3 launchFrom = ("Шахед".equals(mode) || "Хашед".equals(mode))
                ? new Vec3(targetPos.x - 5.5, targetPos.y + 7.5, targetPos.z - 4.5)
                : from;
        KILL_BURSTS.add(new KillBurst(launchFrom, targetPos, mode, ke.color.getValue(), sc, delay, dur, ke.trails.getValue(), System.currentTimeMillis(), shards));
    }

    private static WorldParticle spawnWorldParticle(double px, double py, double pz, double spdMul) {
        double angle = RNG.nextDouble() * Math.PI * 2.0;
        double dist = 1.2 + RNG.nextDouble() * 9.0;
        return new WorldParticle(
                px + Math.cos(angle) * dist,
                py + 0.5 + RNG.nextDouble() * 5.5,
                pz + Math.sin(angle) * dist,
                (RNG.nextDouble() - 0.5) * 0.014,
                -0.012 - RNG.nextDouble() * 0.016,
                (RNG.nextDouble() - 0.5) * 0.014,
                RNG.nextDouble() * Math.PI * 2.0,
                System.currentTimeMillis()
        );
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

        Camera cam = mc.gameRenderer.getMainCamera();
        VertexConsumer quads = consumers.getBuffer(RenderTypes.debugQuads());

        renderWorldCustomizer(mat, quads, camPos);
        renderJumpCircles(mat, quads, consumers);
        renderTrails(mat, quads, consumers, cam);
        renderTargetEsp(mat, quads, consumers, cam);
        renderHitColor(mat, quads);
        renderHitRange(mat, quads, mc);
        renderKillBursts(mat, quads, consumers, cam);
        renderChinaHat(mat, quads, mc);
        renderNimb(mat, quads, consumers, cam, mc);
        renderAngelWings(mat, quads, mc);
        renderCosmetics(mat, quads, consumers, cam, mc);
        renderBodyGlow(mat, quads, mc);
        renderTracerLines(mat, quads, mc);
        renderWorldParticles(mat, consumers, cam);
        renderHitParticles(mat, consumers, cam);
        renderHitBubbles(mat, quads, consumers, cam);
        renderEntityHitboxes(mat, quads, mc);
        renderBlockHighlight(mat, quads, mc);
        renderPredictions(mat, quads, mc);
        renderFtHelper(mat, quads, mc);
        renderTntTimer(mat, quads, mc);

        poseStack.popPose();
    }

    private static void renderWorldCustomizer(Matrix4f mat, VertexConsumer vc, Vec3 camPos) {
        VisualModules.WorldCustomizer wc = ModuleManager.get().getModule(VisualModules.WorldCustomizer.class);
        if (wc == null || !wc.isEnabled()) return;
        String sky = wc.skyMode.getValue();
        if ("Выкл".equals(sky)) return;

        int col1 = wc.color.getValue();
        int col2 = switch (sky) {
            case "Aurora" -> 0xFF22D3EE;
            case "Nebula" -> 0xFFEC4899;
            case "Galaxy" -> 0xFF6366F1;
            case "Sunset" -> 0xFFF59E0B;
            case "Lava" -> 0xFFEF4444;
            default -> 0xFF8B5CF6;
        };
        int r1 = (col1 >> 16) & 0xFF, g1 = (col1 >> 8) & 0xFF, b1 = col1 & 0xFF;
        int r2 = (col2 >> 16) & 0xFF, g2 = (col2 >> 8) & 0xFF, b2 = col2 & 0xFF;
        int alpha = Math.round(wc.density.getValue().floatValue() * 0.9f);

        double t = System.currentTimeMillis() * 0.0006;
        float cy = (float) camPos.y + 46f;
        int segs = 28;
        for (int band = 0; band < 2; band++) {
            float rad = 52f + band * 18f;
            for (int i = 0; i < segs; i++) {
                double a1 = (Math.PI * 2.0 * i) / segs + t * (band == 0 ? 0.3 : -0.2);
                double a2 = (Math.PI * 2.0 * (i + 1)) / segs + t * (band == 0 ? 0.3 : -0.2);
                float wave1 = (float) Math.sin(a1 * 3.0 + t * 2.0) * 6f;
                float wave2 = (float) Math.sin(a2 * 3.0 + t * 2.0) * 6f;

                float x1 = (float) camPos.x + (float) Math.cos(a1) * rad;
                float z1 = (float) camPos.z + (float) Math.sin(a1) * rad;
                float x2 = (float) camPos.x + (float) Math.cos(a2) * rad;
                float z2 = (float) camPos.z + (float) Math.sin(a2) * rad;

                vc.addVertex(mat, x1, cy + wave1, z1).setColor(r1, g1, b1, alpha);
                vc.addVertex(mat, x1, cy + wave1 + 10f, z1).setColor(r2, g2, b2, alpha / 3);
                vc.addVertex(mat, x2, cy + wave2 + 10f, z2).setColor(r2, g2, b2, alpha / 3);
                vc.addVertex(mat, x2, cy + wave2, z2).setColor(r1, g1, b1, alpha);
            }
        }

        if (wc.meteors.getValue()) {
            // Twinkling stars
            for (int s = 0; s < 24; s++) {
                double sa = s * 2.39996 + t * 0.05;
                double sRad = 38.0 + (s % 5) * 7.5;
                float sx = (float) (camPos.x + Math.cos(sa) * sRad);
                float sy = (float) (camPos.y + 24.0 + (s % 7) * 4.5);
                float sz = (float) (camPos.z + Math.sin(sa) * sRad);
                float twinkle = 0.5f + 0.5f * (float) Math.sin(t * 4.0 + s * 1.7);
                int saAlpha = Math.round(180 * twinkle);
                float szS = 0.16f + 0.12f * twinkle;
                drawCube(mat, vc, sx - szS, sy - szS, sz - szS, sx + szS, sy + szS, sz + szS, 240, 249, 255, saAlpha);
            }
            // Shooting meteors across the sky
            for (int m = 0; m < 4; m++) {
                double cycle = ((System.currentTimeMillis() + m * 1750L) % 5200L) / 5200.0;
                if (cycle > 0.45) continue;
                double p = cycle / 0.45;
                double baseAng = m * 1.57 + 0.4;
                double startX = camPos.x + Math.cos(baseAng) * 44.0;
                double startZ = camPos.z + Math.sin(baseAng) * 44.0;
                double dirX = -Math.sin(baseAng) * 28.0;
                double dirZ = Math.cos(baseAng) * 28.0;
                float mx1 = (float) (startX + dirX * p);
                float my1 = (float) (camPos.y + 42.0 - p * 18.0);
                float mz1 = (float) (startZ + dirZ * p);
                float mx2 = (float) (startX + dirX * Math.max(0.0, p - 0.14));
                float my2 = (float) (camPos.y + 42.0 - Math.max(0.0, p - 0.14) * 18.0);
                float mz2 = (float) (startZ + dirZ * Math.max(0.0, p - 0.14));
                int mAlpha = Math.round(230 * (float) Math.sin(p * Math.PI));
                vc.addVertex(mat, mx1, my1, mz1).setColor(255, 255, 255, mAlpha);
                vc.addVertex(mat, mx1, my1 + 0.28f, mz1).setColor(r2, g2, b2, mAlpha);
                vc.addVertex(mat, mx2, my2 + 0.08f, mz2).setColor(r1, g1, b1, 0);
                vc.addVertex(mat, mx2, my2, mz2).setColor(r1, g1, b1, 0);
            }
        }
    }

    private static void renderKillBursts(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers, Camera cam) {
        if (KILL_BURSTS.isEmpty()) return;
        long now = System.currentTimeMillis();
        VertexConsumer glowVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_GLOW));
        VertexConsumer starVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_STAR));
        VertexConsumer runeVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_RUNE));
        VertexConsumer snowVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_SNOW));

        for (KillBurst kb : KILL_BURSTS) {
            long elapsed = now - kb.spawnTime;
            int col = kb.color;
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            String mode = kb.mode;

            if (("Шахед".equals(mode) || "Хашед".equals(mode)) && elapsed < kb.detonateDelayMs) {
                float p = (float) elapsed / Math.max(1f, kb.detonateDelayMs);
                float ease = p * p * (3f - 2f * p);
                double dx = kb.target.x - kb.from.x;
                double dy = kb.target.y - kb.from.y;
                double dz = kb.target.z - kb.from.z;
                float px = (float) (kb.from.x + dx * ease);
                float py = (float) (kb.from.y + dy * ease);
                float pz = (float) (kb.from.z + dz * ease);

                drawShahedModel(mat, vc, px, py, pz, (float) dx, (float) dy, (float) dz, 0.52f * kb.scale, now, r, g, b);
                // Engine flame glow behind drone
                double len = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
                float fx = px - (float) (dx / len) * 0.45f * kb.scale;
                float fy = py - (float) (dy / len) * 0.45f * kb.scale;
                float fz = pz - (float) (dz / len) * 0.45f * kb.scale;
                drawBillboard(mat, glowVc, cam, fx, fy, fz, 0.48f * kb.scale, 255, 140, 40, 220);
                drawBillboard(mat, starVc, cam, fx, fy, fz, 0.30f * kb.scale, 255, 240, 180, 240);
                // Target lock-on rune on ground
                drawGroundDecal(mat, runeVc, (float) kb.target.x, (float) kb.target.y - 0.88f, (float) kb.target.z,
                        0.85f * kb.scale * (1.2f - p * 0.4f), p * 4.5f, r, g, b, Math.round(180 * p));
                continue;
            }

            float postFrac = Math.max(0f, Math.min(1f,
                    (float) (elapsed - kb.detonateDelayMs) / Math.max(1f, kb.durationMs - kb.detonateDelayMs)));
            float tx = (float) kb.target.x, ty = (float) kb.target.y, tz = (float) kb.target.z;

            if ("Молния".equals(mode)) {
                int fadeA = Math.max(0, Math.round(255 * (1f - postFrac)));
                if (postFrac < 0.72f) {
                    drawLightningBolt3D(mat, vc, tx, ty - 0.85f, tz, tx, ty + 12.5f * kb.scale, tz, kb.scale, r, g, b, fadeA);
                    drawBillboard(mat, glowVc, cam, tx, ty + 0.1f, tz, 1.8f * kb.scale * (1f - postFrac), r, g, b, fadeA);
                }
                drawGroundDecal(mat, runeVc, tx, ty - 0.85f, tz, (0.5f + postFrac * 2.4f) * kb.scale, postFrac * 3f, r, g, b, fadeA);
            } else if ("Сингулярность".equals(mode)) {
                float pulse = postFrac < 0.75f
                        ? (float) Math.sin((postFrac / 0.75f) * Math.PI * 0.5)
                        : Math.max(0f, 1f - (postFrac - 0.75f) / 0.25f);
                float coreR = 0.46f * kb.scale * pulse;
                int ringA = Math.max(0, Math.round(235 * (1f - postFrac * 0.6f)));
                // Pitch-black 3D event horizon sphere
                drawSphere3D(mat, vc, tx, ty + 0.35f, tz, coreR, 12, 16, 8, 6, 18, 250);
                // Glowing purple/accent accretion aura + tilted rings
                drawBillboard(mat, glowVc, cam, tx, ty + 0.35f, tz, coreR * 4.4f, r, g, b, Math.round(200 * pulse));
                float rot = now * 0.005f;
                drawTiltedRing3D(mat, vc, tx, ty + 0.35f, tz, coreR * 1.6f, coreR * 1.85f, 0.45f, rot, r, g, b, ringA);
                drawTiltedRing3D(mat, vc, tx, ty + 0.35f, tz, coreR * 2.1f, coreR * 2.3f, -0.65f, -rot * 1.3f, 224, 242, 254, ringA / 2);
                // Sucked-in stars spiraling inward
                for (int i = 0; i < 14; i++) {
                    double ang = rot * 1.4 + i * (Math.PI * 2.0 / 14.0);
                    float dist = (1f - postFrac) * 2.4f * kb.scale + 0.25f;
                    float sx = tx + (float) Math.cos(ang) * dist;
                    float sy = ty + 0.35f + (float) Math.sin(ang * 2.0) * 0.4f * (1f - postFrac);
                    float sz = tz + (float) Math.sin(ang) * dist;
                    drawBillboard(mat, starVc, cam, sx, sy, sz, 0.22f * kb.scale, 240, 249, 255, ringA);
                }
            } else if ("Кристаллы".equals(mode)) {
                int crystA = Math.max(0, Math.round(225 * (1f - postFrac)));
                float rise = Math.min(1f, postFrac * 2.5f);
                for (int i = 0; i < 6; i++) {
                    double ang = i * (Math.PI / 3.0) + 0.3;
                    float cx = tx + (float) Math.cos(ang) * (0.45f + postFrac * 0.6f) * kb.scale;
                    float cz = tz + (float) Math.sin(ang) * (0.45f + postFrac * 0.6f) * kb.scale;
                    float h = (0.9f + (i % 2) * 0.45f) * kb.scale * rise;
                    drawCone3D(mat, vc, cx, ty - 0.85f, cz, 0.16f * kb.scale, h, 6, r, g, b, crystA);
                }
                drawGroundDecal(mat, snowVc, tx, ty - 0.84f, tz, (0.7f + postFrac * 1.8f) * kb.scale, postFrac * 2f, 224, 242, 254, crystA);
            } else if ("Супернова".equals(mode)) {
                int novaA = Math.max(0, Math.round(240 * (1f - postFrac)));
                float coreR = (0.35f + (float) Math.sin(postFrac * Math.PI) * 0.35f) * kb.scale;
                drawSphere3D(mat, vc, tx, ty + 0.3f, tz, coreR, 10, 14, 255, 250, 240, novaA);
                drawBillboard(mat, glowVc, cam, tx, ty + 0.3f, tz, coreR * 5.2f, r, g, b, novaA);
                float rot = now * 0.006f;
                drawTiltedRing3D(mat, vc, tx, ty + 0.3f, tz, (0.6f + postFrac * 2.2f) * kb.scale, (0.68f + postFrac * 2.2f) * kb.scale, 0.55f, rot, r, g, b, novaA);
                drawTiltedRing3D(mat, vc, tx, ty + 0.3f, tz, (0.6f + postFrac * 2.2f) * kb.scale, (0.68f + postFrac * 2.2f) * kb.scale, -0.55f, -rot, 224, 242, 254, novaA);
            } else {
                // "Столб света" or "Шахед" post-detonation
                int ringA = Math.max(0, Math.round(230 * (1f - postFrac)));
                drawGroundDecal(mat, runeVc, tx, ty - 0.84f, tz, (0.4f + postFrac * 2.9f) * kb.scale, postFrac * 3.2f, r, g, b, ringA);
                if (postFrac < 0.35f) {
                    float flashF = 1f - postFrac / 0.35f;
                    drawBillboard(mat, glowVc, cam, tx, ty + 0.1f, tz, 2.8f * kb.scale * flashF, 255, 220, 180, Math.round(235 * flashF));
                }
                if (postFrac < 0.70f) {
                    float pilA = 155 * (1f - postFrac / 0.70f);
                    float pw = (0.32f * (1f - postFrac * 0.6f)) * kb.scale;
                    float ph = (5.0f + postFrac * 5.5f) * kb.scale;
                    drawCone3D(mat, vc, tx, ty - 0.85f, tz, pw, ph, 16, r, g, b, Math.round(pilA));
                }
            }

            // Star Glow shards for all detonation modes (except Singularity which pulls inward)
            if (!"Сингулярность".equals(mode)) {
                int shardA = Math.max(0, Math.round(240 * (1f - postFrac * postFrac)));
                float sSize = 0.24f * kb.scale * (1f - postFrac * 0.45f);
                VertexConsumer pVc = "Кристаллы".equals(mode) ? snowVc : starVc;
                for (KillShard s : kb.shards) {
                    drawBillboard(mat, pVc, cam, (float) s.x, (float) s.y, (float) s.z, sSize, r, g, b, shardA);
                    if (kb.trails) {
                        drawBillboard(mat, glowVc, cam, (float) s.prevX, (float) s.prevY, (float) s.prevZ, sSize * 0.9f, 240, 249, 255, shardA / 2);
                    }
                }
            }
        }
    }

    private static void renderHitColor(Matrix4f mat, VertexConsumer vc) {
        VisualModules.HitColor hc = ModuleManager.get().getModule(VisualModules.HitColor.class);
        if (hc == null || !hc.isEnabled() || lastTarget == null || !lastTarget.isAlive()) return;
        long now = System.currentTimeMillis();
        if (now >= hitColorEndTime) return;

        float rem = (float) (hitColorEndTime - now) / Math.max(1f, hc.duration.getValue().floatValue());
        int alpha = Math.round(hc.intensity.getValue().floatValue() * 1.4f * rem);
        int col = hc.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        AABB box = lastTarget.getBoundingBox().inflate(0.04);
        drawCube(mat, vc, (float) box.minX, (float) box.minY, (float) box.minZ,
                (float) box.maxX, (float) box.maxY, (float) box.maxZ, r, g, b, alpha);
    }

    private static void renderHitRange(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.HitRange hr = ModuleManager.get().getModule(VisualModules.HitRange.class);
        if (hr == null || !hr.isEnabled()) return;

        float range = hr.range.getValue().floatValue();
        boolean hasTargetInRange = false;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e != mc.player && e instanceof LivingEntity le && le.isAlive() && mc.player.distanceTo(le) <= range) {
                hasTargetInRange = true;
                break;
            }
        }
        if (!hasTargetInRange && !hr.alwaysShow.getValue()) return;

        int r = hasTargetInRange ? 34 : 239;
        int g = hasTargetInRange ? 197 : 68;
        int b = hasTargetInRange ? 94 : 68;
        float thick = hr.thickness.getValue().floatValue() * 0.035f;
        drawRing(mat, vc, (float) mc.player.getX(), (float) mc.player.getY() + 0.03f, (float) mc.player.getZ(),
                range, range + thick, 48, r, g, b, 175);
    }

    private static void renderJumpCircles(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers) {
        VisualModules.JumpCircles jc = ModuleManager.get().getModule(VisualModules.JumpCircles.class);
        if (jc == null || !jc.isEnabled()) return;

        long now = System.currentTimeMillis();
        float maxR = jc.radius.getValue().floatValue();
        float durMs = jc.duration.getValue().floatValue() * 1000f;
        String style = jc.style.getValue();
        boolean doubled = "Двойное".equals(style);
        int col = jc.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

        VertexConsumer runeVc = consumers.getBuffer(RenderTypes.entityTranslucent("Снег".equals(style) ? TEX_SNOW : TEX_RUNE));
        VertexConsumer glowVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_GLOW));

        Iterator<JumpCircle> it = CIRCLES.iterator();
        while (it.hasNext()) {
            JumpCircle c = it.next();
            float age = (now - c.time) / durMs;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            float rad = 0.25f + age * maxR;
            int alpha = Math.round(220 * (1f - age));
            drawGroundDecal(mat, runeVc, (float) c.x, (float) c.y, (float) c.z, rad, age * 2.2f, r, g, b, alpha);
            drawGroundDecal(mat, glowVc, (float) c.x, (float) c.y - 0.005f, (float) c.z, rad * 1.15f, 0f, r, g, b, Math.round(alpha * 0.45f));
            if (doubled) {
                drawGroundDecal(mat, runeVc, (float) c.x, (float) c.y + 0.01f, (float) c.z, rad * 0.65f, -age * 3.1f, 224, 242, 254, Math.round(alpha * 0.8f));
            }
        }
    }

    private static void renderTrails(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers, Camera cam) {
        VisualModules.Trails trails = ModuleManager.get().getModule(VisualModules.Trails.class);
        if (trails == null || !trails.isEnabled() || TRAIL.size() < 2) return;

        int col = trails.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float height = trails.size.getValue().floatValue();
        int maxA = Math.round(trails.glow.getValue().floatValue() * 2.1f);
        String mode = trails.style.getValue();
        boolean drawRibbon = !"Частицы".equals(mode);
        boolean drawParticles = !"Лента".equals(mode);
        VertexConsumer starVc = drawParticles ? consumers.getBuffer(RenderTypes.entityTranslucent(TEX_STAR)) : null;

        for (int i = 0; i < TRAIL.size() - 1; i++) {
            float t1 = (float) i / TRAIL.size();
            float t2 = (float) (i + 1) / TRAIL.size();
            Vec3 p1 = TRAIL.get(i).pos;
            Vec3 p2 = TRAIL.get(i + 1).pos;
            int a1 = Math.round(maxA * t1 * t1);
            int a2 = Math.round(maxA * t2 * t2);

            if (drawRibbon) {
                vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a1);
                vc.addVertex(mat, (float) p1.x, (float) p1.y + height * t1, (float) p1.z).setColor(224, 242, 254, a1);
                vc.addVertex(mat, (float) p2.x, (float) p2.y + height * t2, (float) p2.z).setColor(224, 242, 254, a2);
                vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a2);
            }
            if (drawParticles && i % 2 == 0) {
                float ps = 0.14f * (0.35f + t1 * 0.85f);
                float offY = (float) Math.sin(i * 1.3 + System.currentTimeMillis() * 0.005) * 0.14f + height * 0.35f;
                drawBillboard(mat, starVc, cam, (float) p1.x, (float) p1.y + offY, (float) p1.z, ps, 240, 249, 255, Math.min(255, a1));
            }
        }
    }

    private static void renderTargetEsp(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers, Camera cam) {
        VisualModules.TargetEsp esp = ModuleManager.get().getModule(VisualModules.TargetEsp.class);
        if (esp == null || !esp.isEnabled()) return;
        LivingEntity target = getTargetEspTarget(esp.onlyOnAim.getValue());
        if (target == null) return;

        double t = System.currentTimeMillis() * 0.003 * esp.speed.getValue();
        int col = esp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float rad = target.getBbWidth() * 0.85f * esp.size.getValue().floatValue();
        double tx = target.getX();
        double ty = target.getY();
        double tz = target.getZ();
        float h = target.getBbHeight();

        VertexConsumer glowVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_GLOW));
        VertexConsumer starVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_STAR));
        VertexConsumer runeVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_RUNE));

        String mode = esp.style.getValue();
        if ("Спираль".equals(mode)) {
            int strands = 2;
            int segs = 40;
            for (int st = 0; st < strands; st++) {
                double phase = st * Math.PI;
                for (int i = 0; i < segs; i++) {
                    double f1 = (double) i / segs;
                    double f2 = (double) (i + 1) / segs;
                    double a1 = t * 2.1 + phase + f1 * Math.PI * 4.0;
                    double a2 = t * 2.1 + phase + f2 * Math.PI * 4.0;
                    double r1 = rad * (1.05 - f1 * 0.45);
                    double r2 = rad * (1.05 - f2 * 0.45);
                    float y1 = (float) (ty + 0.08 + f1 * (h + 0.12));
                    float y2 = (float) (ty + 0.08 + f2 * (h + 0.12));
                    float x1 = (float) (tx + Math.cos(a1) * r1);
                    float z1 = (float) (tz + Math.sin(a1) * r1);
                    float x2 = (float) (tx + Math.cos(a2) * r2);
                    float z2 = (float) (tz + Math.sin(a2) * r2);
                    int alpha = Math.round(230 * (float) Math.sin(f1 * Math.PI));
                    vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, alpha);
                    vc.addVertex(mat, x1, y1 + 0.065f, z1).setColor(240, 249, 255, alpha);
                    vc.addVertex(mat, x2, y2 + 0.065f, z2).setColor(240, 249, 255, alpha);
                    vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, alpha);
                }
            }
            float starY = (float) (ty + h + 0.28 + Math.sin(t * 2.0) * 0.04);
            drawBillboard(mat, glowVc, cam, (float) tx, starY, (float) tz, 0.46f, r, g, b, 195);
            drawBillboard(mat, starVc, cam, (float) tx, starY, (float) tz, 0.30f, 255, 255, 255, 245);
            drawGroundDecal(mat, runeVc, (float) tx, (float) ty + 0.03f, (float) tz, rad * 1.15f, (float) t * 0.8f, r, g, b, 145);
        } else if ("Ленты".equals(mode)) {
            int count = Math.max(1, Math.min(4, esp.ribbons.getValue().intValue()));
            int segs = 28;
            for (int rb = 0; rb < count; rb++) {
                double phase = (Math.PI * 2.0 * rb) / count;
                for (int i = 0; i < segs; i++) {
                    double frac1 = (double) i / segs;
                    double frac2 = (double) (i + 1) / segs;
                    double a1 = t * 1.6 + phase + frac1 * Math.PI * 1.4;
                    double a2 = t * 1.6 + phase + frac2 * Math.PI * 1.4;
                    float y1 = (float) (ty + h * (0.15 + 0.72 * (Math.sin(t + phase + frac1 * 2.0) * 0.5 + 0.5)));
                    float y2 = (float) (ty + h * (0.15 + 0.72 * (Math.sin(t + phase + frac2 * 2.0) * 0.5 + 0.5)));
                    float x1 = (float) (tx + Math.cos(a1) * rad);
                    float z1 = (float) (tz + Math.sin(a1) * rad);
                    float x2 = (float) (tx + Math.cos(a2) * rad);
                    float z2 = (float) (tz + Math.sin(a2) * rad);
                    int a = Math.round(215 * (float) Math.sin(frac1 * Math.PI));
                    vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
                    vc.addVertex(mat, x1, y1 + 0.11f, z1).setColor(240, 249, 255, a);
                    vc.addVertex(mat, x2, y2 + 0.11f, z2).setColor(240, 249, 255, a);
                    vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
                }
            }
        } else if ("Призраки".equals(mode)) {
            int ghosts = 3;
            int trailSteps = 14;
            for (int gIdx = 0; gIdx < ghosts; gIdx++) {
                double phase = (Math.PI * 2.0 * gIdx) / ghosts;
                for (int step = trailSteps; step >= 0; step--) {
                    double ts = t - step * 0.11;
                    double ang = ts * 1.55 + phase;
                    double gy = ty + h * (0.22 + 0.60 * (Math.sin(ts * 1.8 + phase) * 0.5 + 0.5));
                    double gx = tx + Math.cos(ang) * rad;
                    double gz = tz + Math.sin(ang) * rad;

                    float frac = 1f - (float) step / (trailSteps + 1);
                    float size = (0.07f + 0.24f * frac) * esp.size.getValue().floatValue();
                    int alpha = Math.round(235 * frac * frac);
                    drawBillboard(mat, glowVc, cam, (float) gx, (float) gy, (float) gz, size, r, g, b, alpha);
                    if (step <= 1) {
                        drawBillboard(mat, starVc, cam, (float) gx, (float) gy, (float) gz, size * 0.85f, 255, 255, 255, alpha);
                    }
                }
            }
        } else if ("Уголки".equals(mode)) {
            AABB box = target.getBoundingBox().inflate(0.12);
            drawCornerBrackets(mat, vc, box, 0.028f, 0.30f, r, g, b, 225);
        } else {
            drawGroundDecal(mat, runeVc, (float) tx, (float) ty + 0.03f, (float) tz, rad * 1.25f, (float) t * 0.9f, r, g, b, 210);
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
        float rad = 0.58f;
        float tipY = cy + 0.30f;

        int segs = 36;
        for (int i = 0; i < segs; i++) {
            double a1 = (Math.PI * 2.0 * i) / segs;
            double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
            float x1 = cx + (float) Math.cos(a1) * rad;
            float z1 = cz + (float) Math.sin(a1) * rad;
            float x2 = cx + (float) Math.cos(a2) * rad;
            float z2 = cz + (float) Math.sin(a2) * rad;

            vc.addVertex(mat, cx, tipY, cz).setColor(245, 250, 255, alpha);
            vc.addVertex(mat, x1, cy, z1).setColor(r, g, b, alpha);
            vc.addVertex(mat, x2, cy, z2).setColor(r, g, b, alpha);
            vc.addVertex(mat, cx, tipY, cz).setColor(245, 250, 255, alpha);
        }
        drawRing(mat, vc, cx, cy, cz, rad * 0.96f, rad * 1.03f, 36, 240, 249, 255, Math.min(255, alpha + 30));
    }

    private static void renderNimb(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers, Camera cam, Minecraft mc) {
        VisualModules.Nimb nimb = ModuleManager.get().getModule(VisualModules.Nimb.class);
        if (nimb == null || !nimb.isEnabled() || mc.options.getCameraType().isFirstPerson()) return;

        int col = nimb.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float rad = nimb.radius.getValue().floatValue();
        double t = System.currentTimeMillis() * 0.004;
        float bob = (float) Math.sin(t) * 0.03f;

        float cx = (float) mc.player.getX();
        float cy = (float) (mc.player.getY() + mc.player.getBbHeight() + 0.25 + bob);
        float cz = (float) mc.player.getZ();

        drawRing(mat, vc, cx, cy, cz, rad, rad + 0.055f, 40, r, g, b, 235);
        drawRing(mat, vc, cx, cy + 0.008f, cz, rad * 0.94f, rad + 0.08f, 40, 224, 242, 254, 100);
        VertexConsumer sparkVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_SPARKLE));
        for (int i = 0; i < 4; i++) {
            double ang = t * 0.9 + i * (Math.PI * 0.5);
            drawBillboard(mat, sparkVc, cam, cx + (float) Math.cos(ang) * (rad + 0.03f), cy + 0.01f,
                    cz + (float) Math.sin(ang) * (rad + 0.03f), 0.14f, 255, 255, 255, 225);
        }
    }

    private static void renderAngelWings(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.AngelWings wings = ModuleManager.get().getModule(VisualModules.AngelWings.class);
        if (wings == null || !wings.isEnabled() || mc.options.getCameraType().isFirstPerson()) return;

        int col = wings.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float sc = wings.scale.getValue().floatValue();
        double flapSpd = wings.flapSpeed.getValue();
        String style = wings.style.getValue();

        double yawRad = Math.toRadians(-mc.player.getYRot());
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);
        double flap = Math.sin(System.currentTimeMillis() * 0.0045 * flapSpd) * 0.24;

        double baseX = mc.player.getX() - sinY * 0.16;
        double baseY = mc.player.getY() + mc.player.getBbHeight() * 0.66;
        double baseZ = mc.player.getZ() + cosY * 0.16;

        int feathers = "Паук".equals(style) ? 5 : 8;
        float depth = 0.025f * sc;
        for (int side = -1; side <= 1; side += 2) {
            for (int f = 0; f < feathers; f++) {
                float frac = f / (float) Math.max(1, feathers - 1);
                double spanMul = "Дракон".equals(style) ? (0.45 + Math.sin(frac * 2.2) * 0.65)
                        : ("Паук".equals(style) ? (0.55 + frac * 0.45) : (0.38 + (1.0 - frac * 0.45) * 0.68));
                double span = spanMul * sc;
                double lift = ("Паук".equals(style) ? (0.48 - frac * 0.65) : (0.46 - frac * 0.72 + flap * (0.35 + (1.0 - frac) * 0.65))) * sc;
                double sweepBack = -(0.20 + frac * 0.22 + Math.abs(flap) * 0.18) * sc;
                double thickness = ("Сияние".equals(style) ? 0.16 : 0.11) * sc;

                double lx1 = side * 0.08 * sc, ly1 = (0.16 - frac * 0.26) * sc;
                double lx2 = side * span, ly2 = lift;
                double lx3 = side * (span * 0.90), ly3 = lift - thickness;
                double lx4 = side * 0.08 * sc, ly4 = ly1 - thickness * 0.75;

                float wx1 = (float) (baseX + lx1 * cosY), wz1 = (float) (baseZ + lx1 * sinY);
                float wx2 = (float) (baseX + lx2 * cosY - sweepBack * sinY), wz2 = (float) (baseZ + lx2 * sinY + sweepBack * cosY);
                float wx3 = (float) (baseX + lx3 * cosY - (sweepBack - 0.05 * sc) * sinY), wz3 = (float) (baseZ + lx3 * sinY + (sweepBack - 0.05 * sc) * cosY);
                float wx4 = (float) (baseX + lx4 * cosY), wz4 = (float) (baseZ + lx4 * sinY);

                float wy1 = (float) (baseY + ly1), wy2 = (float) (baseY + ly2), wy3 = (float) (baseY + ly3), wy4 = (float) (baseY + ly4);
                int a1 = Math.round(210 - frac * 55);
                int a2 = Math.round(145 - frac * 45);
                float nx = (float) (-sinY * depth), nz = (float) (cosY * depth);

                // Front & back faces for 3D thickness
                vc.addVertex(mat, wx1, wy1, wz1).setColor(240, 249, 255, a1);
                vc.addVertex(mat, wx2, wy2, wz2).setColor(r, g, b, a2);
                vc.addVertex(mat, wx3, wy3, wz3).setColor(r, g, b, a2);
                vc.addVertex(mat, wx4, wy4, wz4).setColor(240, 249, 255, a1);

                vc.addVertex(mat, wx1 + nx, wy1, wz1 + nz).setColor(220, 235, 255, a1);
                vc.addVertex(mat, wx2 + nx, wy2, wz2 + nz).setColor(r, g, b, a2);
                vc.addVertex(mat, wx3 + nx, wy3, wz3 + nz).setColor(r, g, b, a2);
                vc.addVertex(mat, wx4 + nx, wy4, wz4 + nz).setColor(220, 235, 255, a1);
            }
        }
    }

    private static void renderCosmetics(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers, Camera cam, Minecraft mc) {
        if (mc.options.getCameraType().isFirstPerson()) return;
        double yawRad = Math.toRadians(-mc.player.getYRot());
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);
        VertexConsumer glowVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_GLOW));

        // Backpacks (3D faceted crystal pack)
        VisualModules.Backpacks bp = ModuleManager.get().getModule(VisualModules.Backpacks.class);
        if (bp != null && bp.isEnabled()) {
            int col = bp.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            float bx = (float) (mc.player.getX() - sinY * 0.27);
            float by = (float) (mc.player.getY() + mc.player.getBbHeight() * 0.56);
            float bz = (float) (mc.player.getZ() + cosY * 0.27);
            drawOctahedron(mat, vc, bx, by, bz, 0.22f, 0.30f, r, g, b, 200);
            drawBillboard(mat, glowVc, cam, bx, by, bz, 0.45f, r, g, b, 120);
        }

        // Pets (orbiting 3D rotating crystal + glow aura)
        VisualModules.Pets pets = ModuleManager.get().getModule(VisualModules.Pets.class);
        if (pets != null && pets.isEnabled()) {
            int col = pets.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            double t = System.currentTimeMillis() * 0.0022 * pets.speed.getValue();
            float px = (float) (mc.player.getX() + Math.cos(t) * 1.15);
            float py = (float) (mc.player.getY() + 1.35 + Math.sin(t * 2.0) * 0.18);
            float pz = (float) (mc.player.getZ() + Math.sin(t) * 1.15);
            drawOctahedron(mat, vc, px, py, pz, 0.14f, 0.22f, r, g, b, 235);
            drawBillboard(mat, glowVc, cam, px, py, pz, 0.42f, r, g, b, 150);
        }

        // Capes (multi-segment waving 3D energy cape)
        VisualModules.Capes capes = ModuleManager.get().getModule(VisualModules.Capes.class);
        if (capes != null && capes.isEnabled()) {
            int col = capes.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            double nowT = System.currentTimeMillis() * 0.005;
            float topY = (float) (mc.player.getY() + mc.player.getBbHeight() * 0.78);
            float botY = (float) (mc.player.getY() + 0.24);
            float hw = 0.26f;
            int segs = 6;
            for (int i = 0; i < segs; i++) {
                float f1 = (float) i / segs;
                float f2 = (float) (i + 1) / segs;
                double d1 = 0.18 + f1 * 0.20 + Math.sin(nowT - f1 * 2.4) * 0.05 * f1;
                double d2 = 0.18 + f2 * 0.20 + Math.sin(nowT - f2 * 2.4) * 0.05 * f2;
                float x1 = (float) (mc.player.getX() - sinY * d1), z1 = (float) (mc.player.getZ() + cosY * d1);
                float x2 = (float) (mc.player.getX() - sinY * d2), z2 = (float) (mc.player.getZ() + cosY * d2);
                float y1 = topY + (botY - topY) * f1;
                float y2 = topY + (botY - topY) * f2;
                int a1 = Math.round(205 - f1 * 70);
                int a2 = Math.round(205 - f2 * 70);
                vc.addVertex(mat, x1 - (float) cosY * hw, y1, z1 - (float) sinY * hw).setColor(240, 249, 255, a1);
                vc.addVertex(mat, x1 + (float) cosY * hw, y1, z1 + (float) sinY * hw).setColor(240, 249, 255, a1);
                vc.addVertex(mat, x2 + (float) cosY * hw, y2, z2 + (float) sinY * hw).setColor(r, g, b, a2);
                vc.addVertex(mat, x2 - (float) cosY * hw, y2, z2 - (float) sinY * hw).setColor(r, g, b, a2);
            }
        }
    }

    private static void renderBodyGlow(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.BodyGlow bg = ModuleManager.get().getModule(VisualModules.BodyGlow.class);
        if (bg == null || !bg.isEnabled()) return;

        int col = bg.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        int alpha = Math.round(bg.intensity.getValue().floatValue() * 0.85f);

        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity)) continue;
            if (bg.playersOnly.getValue() && !(e instanceof Player)) continue;
            if (e.distanceToSqr(mc.player) > 2500.0) continue;

            float rad = e.getBbWidth() * 0.72f;
            drawRing(mat, vc, (float) e.getX(), (float) e.getY() + 0.04f, (float) e.getZ(),
                    rad * 0.75f, rad, 24, r, g, b, Math.min(220, alpha * 2));
        }
    }

    private static void renderTracerLines(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.TracerLines tl = ModuleManager.get().getModule(VisualModules.TracerLines.class);
        if (tl == null || !tl.isEnabled()) return;

        int col = tl.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        double maxDistSq = tl.distance.getValue() * tl.distance.getValue();
        Vec3 start = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(0.6));

        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity)) continue;
            if (tl.playersOnly.getValue() && !(e instanceof Player)) continue;
            if (e.distanceToSqr(mc.player) > maxDistSq) continue;

            float x1 = (float) start.x, y1 = (float) start.y, z1 = (float) start.z;
            float x2 = (float) e.getX(), y2 = (float) (e.getY() + e.getBbHeight() * 0.5), z2 = (float) e.getZ();
            vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, 175);
            vc.addVertex(mat, x1, y1 + 0.004f, z1).setColor(r, g, b, 175);
            vc.addVertex(mat, x2, y2 + 0.004f, z2).setColor(r, g, b, 90);
            vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, 90);
        }
    }

    private static void renderWorldParticles(Matrix4f mat, MultiBufferSource consumers, Camera cam) {
        VisualModules.WorldParticles wp = ModuleManager.get().getModule(VisualModules.WorldParticles.class);
        if (wp == null || !wp.isEnabled() || WORLD_PARTICLES.isEmpty()) return;

        int col = wp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float sc = wp.size.getValue().floatValue();
        String type = wp.type.getValue();
        long now = System.currentTimeMillis();

        Identifier tex = "Звёзды".equals(type) ? TEX_STAR
                : ("Кольца".equals(type) ? TEX_RUNE
                : ("Искры".equals(type) ? TEX_SPARKLE : TEX_SNOW));
        VertexConsumer pVc = consumers.getBuffer(RenderTypes.entityTranslucent(tex));

        for (WorldParticle p : WORLD_PARTICLES) {
            float life = (now - p.spawnTime) / 7000f;
            float fade = life < 0.15f ? (life / 0.15f) : (life > 0.85f ? (1f - life) / 0.15f : 1f);
            int alpha = Math.max(10, Math.round(205 * fade));
            float s = 0.16f * sc;
            drawBillboard(mat, pVc, cam, (float) p.x, (float) p.y, (float) p.z, s, r, g, b, alpha);
        }
    }

    private static void renderHitParticles(Matrix4f mat, MultiBufferSource consumers, Camera cam) {
        VisualModules.HitParticles hp = ModuleManager.get().getModule(VisualModules.HitParticles.class);
        if (hp == null || !hp.isEnabled() || HIT_PARTICLES.isEmpty()) return;

        int col = hp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float sc = hp.size.getValue().floatValue();
        float durMs = hp.duration.getValue().floatValue() * 1000f;
        long now = System.currentTimeMillis();
        VertexConsumer starVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_STAR));

        for (HitParticle p : HIT_PARTICLES) {
            float age = (now - p.spawnTime) / durMs;
            int a = Math.max(0, Math.round(240 * (1f - age)));
            float s = 0.18f * sc * (1f - age * 0.4f);
            drawBillboard(mat, starVc, cam, (float) p.x, (float) p.y, (float) p.z, s, r, g, b, a);
        }
    }

    private static void renderHitBubbles(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers, Camera cam) {
        VisualModules.HitBubbles hb = ModuleManager.get().getModule(VisualModules.HitBubbles.class);
        if (hb == null || !hb.isEnabled() || HIT_BUBBLES.isEmpty()) return;

        int col = hb.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float maxS = hb.size.getValue().floatValue();
        float durMs = hb.duration.getValue().floatValue() * 1000f;
        long now = System.currentTimeMillis();
        VertexConsumer glowVc = consumers.getBuffer(RenderTypes.entityTranslucent(TEX_GLOW));

        Iterator<HitBubble> it = HIT_BUBBLES.iterator();
        while (it.hasNext()) {
            HitBubble bubble = it.next();
            float age = (now - bubble.time) / durMs;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            float rad = 0.15f + age * maxS;
            int a = Math.round(135 * (1f - age));
            drawSphere3D(mat, vc, (float) bubble.x, (float) bubble.y, (float) bubble.z, rad, 8, 12, r, g, b, a);
            drawBillboard(mat, glowVc, cam, (float) bubble.x, (float) bubble.y, (float) bubble.z, rad * 2.2f, r, g, b, Math.round(a * 0.7f));
        }
    }

    private static void renderEntityHitboxes(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.EntityHitboxes eh = ModuleManager.get().getModule(VisualModules.EntityHitboxes.class);
        if (eh == null || !eh.isEnabled()) return;

        int col = eh.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        boolean cornersMode = "Уголки".equals(eh.style.getValue());
        boolean doFill = eh.fill.getValue();
        float thick = eh.thickness.getValue().floatValue() * 0.01f;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity)) continue;
            if (eh.playersOnly.getValue() && !(e instanceof Player)) continue;
            if (e.distanceToSqr(mc.player) > 2500.0) continue;

            AABB box = e.getBoundingBox();
            if (doFill) {
                drawCube(mat, vc, (float) box.minX, (float) box.minY, (float) box.minZ,
                        (float) box.maxX, (float) box.maxY, (float) box.maxZ, r, g, b, 34);
            }
            if (cornersMode) {
                drawCornerBrackets(mat, vc, box, thick, 0.24f, r, g, b, 215);
            } else {
                drawWireBox(mat, vc, box, thick, r, g, b, 195);
            }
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
        AABB box = new AABB(pos.getX() - e, pos.getY() - e, pos.getZ() - e,
                pos.getX() + 1 + e, pos.getY() + 1 + e, pos.getZ() + 1 + e);
        if (bh.fill.getValue()) {
            drawCube(mat, vc, (float) box.minX, (float) box.minY, (float) box.minZ,
                    (float) box.maxX, (float) box.maxY, (float) box.maxZ, r, g, b, 45);
        }
        if (bh.outline.getValue()) {
            drawCornerBrackets(mat, vc, box, 0.015f, 0.25f, r, g, b, 210);
        }
    }

    private static void renderPredictions(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.Predictions pred = ModuleManager.get().getModule(VisualModules.Predictions.class);
        if (pred == null || !pred.isEnabled() || mc.player == null) return;

        ItemStack stack = mc.player.getMainHandItem();
        boolean isPearl = stack.is(Items.ENDER_PEARL) || stack.is(Items.SNOWBALL) || stack.is(Items.EGG);
        boolean isPotion = stack.getItem() instanceof ThrowablePotionItem;
        boolean isBow = stack.getItem() instanceof BowItem && mc.player.isUsingItem();
        boolean isCrossbow = stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack);
        boolean isTrident = stack.getItem() instanceof TridentItem && mc.player.isUsingItem();

        if (!isPearl && !isPotion && !isBow && !isCrossbow && !isTrident) return;

        float speed = isBow ? 3.0f : (isCrossbow ? 3.15f : (isTrident ? 2.5f : (isPotion ? 0.5f : 1.5f)));
        float gravity = isBow || isCrossbow || isTrident ? 0.05f : 0.03f;
        Vec3 pos = mc.player.getEyePosition().add(0, -0.1, 0);
        Vec3 vel = mc.player.getLookAngle().scale(speed);
        int col = pred.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

        Vec3 prev = pos;
        for (int step = 0; step < 55; step++) {
            pos = pos.add(vel);
            vel = vel.scale(0.99).add(0, -gravity, 0);

            if (step % 2 == 0) {
                float s = 0.035f;
                drawCube(mat, vc, (float) pos.x - s, (float) pos.y - s, (float) pos.z - s,
                        (float) pos.x + s, (float) pos.y + s, (float) pos.z + s, r, g, b, 210);
            }
            BlockPos bp = BlockPos.containing(pos);
            if (!mc.level.getBlockState(bp).isAir()) {
                drawRing(mat, vc, (float) prev.x, (float) bp.getY() + 1.02f, (float) prev.z,
                        0.28f, 0.36f, 24, r, g, b, 225);
                break;
            }
            prev = pos;
        }
    }

    private static void renderFtHelper(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.FtHelper ft = ModuleManager.get().getModule(VisualModules.FtHelper.class);
        if (ft == null || !ft.isEnabled() || mc.player == null) return;

        ItemStack main = mc.player.getMainHandItem();
        ItemStack off = mc.player.getOffhandItem();
        float radius = 0f;
        int col = 0xFFA855F7;
        if (main.is(Items.ENDER_EYE) || off.is(Items.ENDER_EYE)) {
            radius = 10.0f;
        } else if (main.is(Items.SUGAR) || off.is(Items.SUGAR)) {
            radius = 10.0f;
            col = 0xFF38BDF8;
        } else if (main.is(Items.NETHERITE_SCRAP) || main.is(Items.DRIED_KELP)) {
            radius = 3.5f;
            col = 0xFFF59E0B;
        }
        if (radius <= 0f) return;

        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        drawRing(mat, vc, (float) mc.player.getX(), (float) mc.player.getY() + 0.05f, (float) mc.player.getZ(),
                radius, radius + 0.09f, 44, r, g, b, 195);
    }

    private static void renderTntTimer(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof PrimedTnt tnt)) continue;
            if (tnt.distanceToSqr(mc.player) > 1600.0) continue;
            int fuse = tnt.getFuse();
            float pulse = (float) (Math.sin(System.currentTimeMillis() * 0.02) * 0.5 + 0.5);
            int r = 239;
            int g = fuse < 25 ? 68 : 158;
            int b = 68;
            drawWireBox(mat, vc, tnt.getBoundingBox().inflate(0.05), 0.025f, r, g, b, Math.round(170 + pulse * 85));
            drawRing(mat, vc, (float) tnt.getX(), (float) tnt.getY() + 0.03f, (float) tnt.getZ(),
                    3.8f, 3.88f, 32, r, g, b, 110);
        }
    }

    private static void drawCornerBrackets(Matrix4f mat, VertexConsumer vc, AABB box, float t, float lenFrac,
                                           int r, int g, int b, int a) {
        float x1 = (float) box.minX, y1 = (float) box.minY, z1 = (float) box.minZ;
        float x2 = (float) box.maxX, y2 = (float) box.maxY, z2 = (float) box.maxZ;
        float lx = Math.min(0.28f, (x2 - x1) * lenFrac);
        float ly = Math.min(0.32f, (y2 - y1) * lenFrac);
        float lz = Math.min(0.28f, (z2 - z1) * lenFrac);

        float[] xs = {x1, x2};
        float[] ys = {y1, y2};
        float[] zs = {z1, z2};
        for (int xi = 0; xi < 2; xi++) {
            float cx = xs[xi];
            float dx = xi == 0 ? lx : -lx;
            for (int yi = 0; yi < 2; yi++) {
                float cy = ys[yi];
                float dy = yi == 0 ? ly : -ly;
                for (int zi = 0; zi < 2; zi++) {
                    float cz = zs[zi];
                    float dz = zi == 0 ? lz : -lz;
                    drawCube(mat, vc, Math.min(cx, cx + dx), cy - t, cz - t, Math.max(cx, cx + dx), cy + t, cz + t, r, g, b, a);
                    drawCube(mat, vc, cx - t, Math.min(cy, cy + dy), cz - t, cx + t, Math.max(cy, cy + dy), cz + t, r, g, b, a);
                    drawCube(mat, vc, cx - t, cy - t, Math.min(cz, cz + dz), cx + t, cy + t, Math.max(cz, cz + dz), r, g, b, a);
                }
            }
        }
    }

    private static void drawWireBox(Matrix4f mat, VertexConsumer vc, AABB box, float t, int r, int g, int b, int a) {
        float x1 = (float) box.minX, y1 = (float) box.minY, z1 = (float) box.minZ;
        float x2 = (float) box.maxX, y2 = (float) box.maxY, z2 = (float) box.maxZ;
        drawCube(mat, vc, x1 - t, y1, z1 - t, x1 + t, y2, z1 + t, r, g, b, a);
        drawCube(mat, vc, x2 - t, y1, z1 - t, x2 + t, y2, z1 + t, r, g, b, a);
        drawCube(mat, vc, x1 - t, y1, z2 - t, x1 + t, y2, z2 + t, r, g, b, a);
        drawCube(mat, vc, x2 - t, y1, z2 - t, x2 + t, y2, z2 + t, r, g, b, a);
        drawCube(mat, vc, x1, y1 - t, z1 - t, x2, y1 + t, z1 + t, r, g, b, a);
        drawCube(mat, vc, x1, y1 - t, z2 - t, x2, y1 + t, z2 + t, r, g, b, a);
        drawCube(mat, vc, x1 - t, y1 - t, z1, x1 + t, y1 + t, z2, r, g, b, a);
        drawCube(mat, vc, x2 - t, y1 - t, z1, x2 + t, y1 + t, z2, r, g, b, a);
        drawCube(mat, vc, x1, y2 - t, z1 - t, x2, y2 + t, z1 + t, r, g, b, a);
        drawCube(mat, vc, x1, y2 - t, z2 - t, x2, y2 + t, z2 + t, r, g, b, a);
        drawCube(mat, vc, x1 - t, y2 - t, z1, x1 + t, y2 + t, z2, r, g, b, a);
        drawCube(mat, vc, x2 - t, y2 - t, z1, x2 + t, y2 + t, z2, r, g, b, a);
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

    private static void drawBillboard(Matrix4f mat, VertexConsumer vc, Camera cam,
                                      float cx, float cy, float cz, float size, int r, int g, int b, int a) {
        if (a <= 2 || size <= 0.001f) return;
        Vector3fc left = cam.leftVector();
        Vector3fc up = cam.upVector();
        float rx = -left.x() * size, ry = -left.y() * size, rz = -left.z() * size;
        float ux = up.x() * size, uy = up.y() * size, uz = up.z() * size;

        vc.addVertex(mat, cx - rx - ux, cy - ry - uy, cz - rz - uz).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, cx - rx + ux, cy - ry + uy, cz - rz + uz).setColor(r, g, b, a).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, cx + rx + ux, cy + ry + uy, cz + rz + uz).setColor(r, g, b, a).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, cx + rx - ux, cy + ry - uy, cz + rz - uz).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }

    private static void drawGroundDecal(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                        float radius, float angleRad, int r, int g, int b, int a) {
        if (a <= 2 || radius <= 0.001f) return;
        float cos = (float) Math.cos(angleRad) * radius;
        float sin = (float) Math.sin(angleRad) * radius;
        vc.addVertex(mat, cx - cos + sin, cy, cz - sin - cos).setColor(r, g, b, a).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, cx - cos - sin, cy, cz - sin + cos).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, cx + cos - sin, cy, cz + sin + cos).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, cx + cos + sin, cy, cz + sin - cos).setColor(r, g, b, a).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }

    private static void drawSphere3D(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                     float rad, int stacks, int slices, int r, int g, int b, int a) {
        for (int i = 0; i < stacks; i++) {
            double phi1 = Math.PI * i / stacks;
            double phi2 = Math.PI * (i + 1) / stacks;
            float y1 = cy + (float) Math.cos(phi1) * rad;
            float y2 = cy + (float) Math.cos(phi2) * rad;
            float r1 = (float) Math.sin(phi1) * rad;
            float r2 = (float) Math.sin(phi2) * rad;
            for (int j = 0; j < slices; j++) {
                double th1 = 2.0 * Math.PI * j / slices;
                double th2 = 2.0 * Math.PI * (j + 1) / slices;
                float c1 = (float) Math.cos(th1), s1 = (float) Math.sin(th1);
                float c2 = (float) Math.cos(th2), s2 = (float) Math.sin(th2);
                vc.addVertex(mat, cx + c1 * r1, y1, cz + s1 * r1).setColor(r, g, b, a);
                vc.addVertex(mat, cx + c1 * r2, y2, cz + s1 * r2).setColor(r, g, b, a);
                vc.addVertex(mat, cx + c2 * r2, y2, cz + s2 * r2).setColor(r, g, b, a);
                vc.addVertex(mat, cx + c2 * r1, y1, cz + s2 * r1).setColor(r, g, b, a);
            }
        }
    }

    private static void drawOctahedron(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                       float rad, float halfH, int r, int g, int b, int a) {
        float[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int i = 0; i < 4; i++) {
            float[] d1 = dirs[i], d2 = dirs[(i + 1) % 4];
            vc.addVertex(mat, cx, cy + halfH, cz).setColor(240, 249, 255, a);
            vc.addVertex(mat, cx + d1[0] * rad, cy, cz + d1[1] * rad).setColor(r, g, b, a);
            vc.addVertex(mat, cx + d2[0] * rad, cy, cz + d2[1] * rad).setColor(r, g, b, a);
            vc.addVertex(mat, cx, cy + halfH, cz).setColor(240, 249, 255, a);

            vc.addVertex(mat, cx, cy - halfH, cz).setColor(r / 2, g / 2, b / 2, a);
            vc.addVertex(mat, cx + d2[0] * rad, cy, cz + d2[1] * rad).setColor(r, g, b, a);
            vc.addVertex(mat, cx + d1[0] * rad, cy, cz + d1[1] * rad).setColor(r, g, b, a);
            vc.addVertex(mat, cx, cy - halfH, cz).setColor(r / 2, g / 2, b / 2, a);
        }
    }

    private static void drawCone3D(Matrix4f mat, VertexConsumer vc, float cx, float baseY, float cz,
                                   float rad, float height, int segs, int r, int g, int b, int a) {
        float tipY = baseY + height;
        for (int i = 0; i < segs; i++) {
            double a1 = (Math.PI * 2.0 * i) / segs;
            double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
            vc.addVertex(mat, cx, tipY, cz).setColor(240, 249, 255, a);
            vc.addVertex(mat, cx + (float) Math.cos(a1) * rad, baseY, cz + (float) Math.sin(a1) * rad).setColor(r, g, b, a);
            vc.addVertex(mat, cx + (float) Math.cos(a2) * rad, baseY, cz + (float) Math.sin(a2) * rad).setColor(r, g, b, a);
            vc.addVertex(mat, cx, tipY, cz).setColor(240, 249, 255, a);
        }
    }

    private static void drawTiltedRing3D(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                         float innerR, float outerR, float tiltX, float rotY, int r, int g, int b, int a) {
        int segs = 36;
        float cosT = (float) Math.cos(tiltX), sinT = (float) Math.sin(tiltX);
        float cosR = (float) Math.cos(rotY), sinR = (float) Math.sin(rotY);
        for (int i = 0; i < segs; i++) {
            double a1 = (Math.PI * 2.0 * i) / segs;
            double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
            float[] p1i = tiltPt((float) Math.cos(a1) * innerR, (float) Math.sin(a1) * innerR, cosT, sinT, cosR, sinR);
            float[] p1o = tiltPt((float) Math.cos(a1) * outerR, (float) Math.sin(a1) * outerR, cosT, sinT, cosR, sinR);
            float[] p2o = tiltPt((float) Math.cos(a2) * outerR, (float) Math.sin(a2) * outerR, cosT, sinT, cosR, sinR);
            float[] p2i = tiltPt((float) Math.cos(a2) * innerR, (float) Math.sin(a2) * innerR, cosT, sinT, cosR, sinR);
            vc.addVertex(mat, cx + p1i[0], cy + p1i[1], cz + p1i[2]).setColor(r, g, b, a);
            vc.addVertex(mat, cx + p1o[0], cy + p1o[1], cz + p1o[2]).setColor(240, 249, 255, a);
            vc.addVertex(mat, cx + p2o[0], cy + p2o[1], cz + p2o[2]).setColor(240, 249, 255, a);
            vc.addVertex(mat, cx + p2i[0], cy + p2i[1], cz + p2i[2]).setColor(r, g, b, a);
        }
    }

    private static float[] tiltPt(float x, float z, float cosT, float sinT, float cosR, float sinR) {
        float y1 = z * sinT;
        float z1 = z * cosT;
        return new float[]{x * cosR - z1 * sinR, y1, x * sinR + z1 * cosR};
    }

    private static void drawShahedModel(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                        float dx, float dy, float dz, float sc, long now, int r, int g, int b) {
        double len = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float fx = (float) (dx / len), fy = (float) (dy / len), fz = (float) (dz / len);
        // Right vector = normalize(forward x (0,1,0))
        float rx = -fz, rz = fx;
        double rLen = Math.max(0.001, Math.sqrt(rx * rx + rz * rz));
        rx /= (float) rLen;
        rz /= (float) rLen;
        // Up vector = right x forward
        float ux = rz * fy, uy = -(rz * fx - rx * fz), uz = -rx * fy;

        // 3D fuselage nose & body
        float noseX = cx + fx * 0.72f * sc, noseY = cy + fy * 0.72f * sc, noseZ = cz + fz * 0.72f * sc;
        float tailX = cx - fx * 0.65f * sc, tailY = cy - fy * 0.65f * sc, tailZ = cz - fz * 0.65f * sc;
        float bodyW = 0.11f * sc;
        // Fuselage 4 sides
        for (int s = 0; s < 4; s++) {
            float a1 = s == 0 ? 1 : (s == 2 ? -1 : 0);
            float b1 = s == 1 ? 1 : (s == 3 ? -1 : 0);
            int ns = (s + 1) % 4;
            float a2 = ns == 0 ? 1 : (ns == 2 ? -1 : 0);
            float b2 = ns == 1 ? 1 : (ns == 3 ? -1 : 0);
            vc.addVertex(mat, noseX, noseY, noseZ).setColor(235, 240, 248, 255);
            vc.addVertex(mat, tailX + (rx * a1 + ux * b1) * bodyW, tailY + (ux * b1) * bodyW, tailZ + (rz * a1 + uz * b1) * bodyW).setColor(85, 92, 108, 255);
            vc.addVertex(mat, tailX + (rx * a2 + ux * b2) * bodyW, tailY + (ux * b2) * bodyW, tailZ + (rz * a2 + uz * b2) * bodyW).setColor(85, 92, 108, 255);
            vc.addVertex(mat, noseX, noseY, noseZ).setColor(235, 240, 248, 255);
        }

        // Delta wings (left & right with thickness)
        float wingSpan = 0.92f * sc;
        float wingMidX = cx + fx * 0.15f * sc, wingMidY = cy + fy * 0.15f * sc, wingMidZ = cz + fz * 0.15f * sc;
        for (int side = -1; side <= 1; side += 2) {
            float tipX = tailX + rx * side * wingSpan, tipY = tailY, tipZ = tailZ + rz * side * wingSpan;
            float inX = tailX + rx * side * bodyW, inY = tailY, inZ = tailZ + rz * side * bodyW;
            vc.addVertex(mat, wingMidX, wingMidY, wingMidZ).setColor(160, 170, 185, 255);
            vc.addVertex(mat, tipX, tipY, tipZ).setColor(r, g, b, 255);
            vc.addVertex(mat, inX, inY, inZ).setColor(70, 76, 90, 255);
            vc.addVertex(mat, wingMidX, wingMidY, wingMidZ).setColor(160, 170, 185, 255);
        }

        // Vertical tail fin
        vc.addVertex(mat, cx - fx * 0.25f * sc, cy - fy * 0.25f * sc, cz - fz * 0.25f * sc).setColor(150, 160, 175, 255);
        vc.addVertex(mat, tailX + ux * 0.34f * sc, tailY + uy * 0.34f * sc, tailZ + uz * 0.34f * sc).setColor(r, g, b, 255);
        vc.addVertex(mat, tailX, tailY, tailZ).setColor(60, 65, 78, 255);
        vc.addVertex(mat, cx - fx * 0.25f * sc, cy - fy * 0.25f * sc, cz - fz * 0.25f * sc).setColor(150, 160, 175, 255);

        // Spinning rear propeller
        double propAng = now * 0.045;
        float px = (float) Math.cos(propAng) * 0.26f * sc;
        float py = (float) Math.sin(propAng) * 0.26f * sc;
        float bw = 0.03f * sc;
        vc.addVertex(mat, tailX - rx * px - ux * py - ux * bw, tailY - uy * py - uy * bw, tailZ - rz * px - uz * py - uz * bw).setColor(240, 249, 255, 230);
        vc.addVertex(mat, tailX + rx * px + ux * py - ux * bw, tailY + uy * py - uy * bw, tailZ + rz * px + uz * py - uz * bw).setColor(240, 249, 255, 230);
        vc.addVertex(mat, tailX + rx * px + ux * py + ux * bw, tailY + uy * py + uy * bw, tailZ + rz * px + uz * py + uz * bw).setColor(240, 249, 255, 230);
        vc.addVertex(mat, tailX - rx * px - ux * py + ux * bw, tailY - uy * py + uy * bw, tailZ - rz * px - uz * py + uz * bw).setColor(240, 249, 255, 230);
    }

    private static void drawLightningBolt3D(Matrix4f mat, VertexConsumer vc, float x1, float y1, float z1,
                                            float x2, float y2, float z2, float sc, int r, int g, int b, int a) {
        int segs = 10;
        float px = x2, py = y2, pz = z2;
        for (int i = 1; i <= segs; i++) {
            float f = (float) i / segs;
            float jx = i == segs ? 0f : (float) Math.sin(i * 4.7) * 0.65f * sc;
            float jz = i == segs ? 0f : (float) Math.cos(i * 6.3) * 0.65f * sc;
            float nx = x2 + (x1 - x2) * f + jx;
            float ny = y2 + (y1 - y2) * f;
            float nz = z2 + (z1 - z2) * f + jz;
            drawBoltSeg(mat, vc, px, py, pz, nx, ny, nz, 0.055f * sc, 255, 255, 255, a);
            drawBoltSeg(mat, vc, px, py, pz, nx, ny, nz, 0.13f * sc, r, g, b, a / 2);
            if (i % 3 == 0 && i < segs) {
                float bx = nx + (float) Math.cos(i * 2.1) * 1.4f * sc;
                float by = ny - 1.5f * sc;
                float bz = nz + (float) Math.sin(i * 2.1) * 1.4f * sc;
                drawBoltSeg(mat, vc, nx, ny, nz, bx, by, bz, 0.04f * sc, r, g, b, a);
            }
            px = nx;
            py = ny;
            pz = nz;
        }
    }

    private static void drawBoltSeg(Matrix4f mat, VertexConsumer vc, float x1, float y1, float z1,
                                    float x2, float y2, float z2, float w, int r, int g, int b, int a) {
        vc.addVertex(mat, x1 - w, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x1 + w, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2 + w, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x2 - w, y2, z2).setColor(r, g, b, a);

        vc.addVertex(mat, x1, y1, z1 - w).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1 + w).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2 + w).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2 - w).setColor(r, g, b, a);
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

    private static final class WorldParticle {
        double x, y, z, vx, vy, vz, phase;
        final long spawnTime;

        WorldParticle(double x, double y, double z, double vx, double vy, double vz, double phase, long spawnTime) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.phase = phase;
            this.spawnTime = spawnTime;
        }
    }

    private static final class KillShard {
        double x, y, z, prevX, prevY, prevZ, vx, vy, vz;

        KillShard(double x, double y, double z, double vx, double vy, double vz) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.prevX = x;
            this.prevY = y;
            this.prevZ = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
        }
    }

    private record KillBurst(Vec3 from, Vec3 target, String mode, int color, float scale,
                             long detonateDelayMs, long durationMs, boolean trails, long spawnTime,
                             List<KillShard> shards) {
    }
}
