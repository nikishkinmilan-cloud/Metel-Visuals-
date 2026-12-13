package com.metel.visuals.ui;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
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
        long delay = "Хашед".equals(mode) ? 280L : 0L;
        long dur = (long) (ke.duration.getValue() * 1000.0) + delay;
        float sc = ke.size.getValue().floatValue();
        int shardCount = "Хашед".equals(mode) ? 38 : 26;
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
        KILL_BURSTS.add(new KillBurst(from, targetPos, mode, ke.color.getValue(), sc, delay, dur, ke.trails.getValue(), System.currentTimeMillis(), shards));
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

        VertexConsumer quads = consumers.getBuffer(RenderTypes.debugQuads());

        renderWorldCustomizer(mat, quads, camPos);
        renderJumpCircles(mat, quads);
        renderTrails(mat, quads);
        renderTargetEsp(mat, quads);
        renderHitColor(mat, quads);
        renderHitRange(mat, quads, mc);
        renderKillBursts(mat, quads);
        renderChinaHat(mat, quads, mc);
        renderNimb(mat, quads, mc);
        renderAngelWings(mat, quads, mc);
        renderCosmetics(mat, quads, mc);
        renderBodyGlow(mat, quads, mc);
        renderTracerLines(mat, quads, mc);
        renderWorldParticles(mat, quads);
        renderHitParticles(mat, quads);
        renderHitBubbles(mat, quads);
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

    private static void renderKillBursts(Matrix4f mat, VertexConsumer vc) {
        if (KILL_BURSTS.isEmpty()) return;
        long now = System.currentTimeMillis();

        for (KillBurst kb : KILL_BURSTS) {
            long elapsed = now - kb.spawnTime;
            int col = kb.color;
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

            if (elapsed < kb.detonateDelayMs) {
                // Phase 1 of "Хашед": glowing projectile flying into target
                float p = (float) elapsed / Math.max(1f, kb.detonateDelayMs);
                float px = (float) (kb.from.x + (kb.target.x - kb.from.x) * p);
                float py = (float) (kb.from.y + (kb.target.y - kb.from.y) * p + Math.sin(p * Math.PI) * 1.4);
                float pz = (float) (kb.from.z + (kb.target.z - kb.from.z) * p);
                float s = 0.14f * kb.scale;
                drawCube(mat, vc, px - s, py - s, pz - s, px + s, py + s, pz + s, 255, 255, 255, 240);
                drawCube(mat, vc, px - s * 1.7f, py - s * 1.7f, pz - s * 1.7f, px + s * 1.7f, py + s * 1.7f, pz + s * 1.7f, r, g, b, 150);
            } else {
                // Phase 2: detonation shockwave ring + flying shards
                float postFrac = (float) (elapsed - kb.detonateDelayMs) / Math.max(1f, kb.durationMs - kb.detonateDelayMs);
                float ringR = (0.3f + postFrac * 3.1f) * kb.scale;
                int ringA = Math.max(0, Math.round(230 * (1f - postFrac)));
                drawRing(mat, vc, (float) kb.target.x, (float) kb.target.y - 0.7f, (float) kb.target.z,
                        ringR, ringR + 0.14f * kb.scale, 32, r, g, b, ringA);
                // Rising glowing light pillar
                if (postFrac < 0.65f) {
                    float pilA = Math.round(145 * (1f - postFrac / 0.65f));
                    float pw = (0.28f * (1f - postFrac)) * kb.scale;
                    float ph = (4.5f + postFrac * 6.0f) * kb.scale;
                    drawCube(mat, vc, (float) kb.target.x - pw, (float) kb.target.y - 0.8f, (float) kb.target.z - pw,
                            (float) kb.target.x + pw, (float) kb.target.y + ph, (float) kb.target.z + pw, r, g, b, (int) pilA);
                }

                int shardA = Math.max(0, Math.round(240 * (1f - postFrac * postFrac)));
                float sSize = 0.085f * kb.scale * (1f - postFrac * 0.45f);
                for (KillShard s : kb.shards) {
                    drawCube(mat, vc, (float) s.x - sSize, (float) s.y - sSize, (float) s.z - sSize,
                            (float) s.x + sSize, (float) s.y + sSize, (float) s.z + sSize, r, g, b, shardA);
                    if (kb.trails) {
                        float ts = sSize * 0.55f;
                        drawCube(mat, vc, (float) s.prevX - ts, (float) s.prevY - ts, (float) s.prevZ - ts,
                                (float) s.prevX + ts, (float) s.prevY + ts, (float) s.prevZ + ts, 240, 249, 255, shardA / 2);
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

    private static void renderJumpCircles(Matrix4f mat, VertexConsumer vc) {
        VisualModules.JumpCircles jc = ModuleManager.get().getModule(VisualModules.JumpCircles.class);
        if (jc == null || !jc.isEnabled()) return;

        long now = System.currentTimeMillis();
        float maxR = jc.radius.getValue().floatValue();
        float durMs = jc.duration.getValue().floatValue() * 1000f;
        boolean doubled = "Двойное".equals(jc.style.getValue());
        int col = jc.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

        Iterator<JumpCircle> it = CIRCLES.iterator();
        while (it.hasNext()) {
            JumpCircle c = it.next();
            float age = (now - c.time) / durMs;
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
        float height = trails.size.getValue().floatValue();
        int maxA = Math.round(trails.glow.getValue().floatValue() * 2.1f);
        String mode = trails.style.getValue();
        boolean drawRibbon = !"Частицы".equals(mode);
        boolean drawParticles = !"Лента".equals(mode);

        for (int i = 0; i < TRAIL.size() - 1; i++) {
            float t1 = (float) i / TRAIL.size();
            float t2 = (float) (i + 1) / TRAIL.size();
            Vec3 p1 = TRAIL.get(i).pos;
            Vec3 p2 = TRAIL.get(i + 1).pos;
            int a1 = Math.round(maxA * t1);
            int a2 = Math.round(maxA * t2);

            if (drawRibbon) {
                vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a1);
                vc.addVertex(mat, (float) p1.x, (float) p1.y + height * t1, (float) p1.z).setColor(224, 242, 254, a1);
                vc.addVertex(mat, (float) p2.x, (float) p2.y + height * t2, (float) p2.z).setColor(224, 242, 254, a2);
                vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a2);
            }
            if (drawParticles && i % 2 == 0) {
                float ps = 0.032f * (0.4f + t1 * 0.8f);
                float offY = (float) Math.sin(i * 1.3 + System.currentTimeMillis() * 0.005) * 0.14f + height * 0.35f;
                drawCube(mat, vc, (float) p1.x - ps, (float) p1.y + offY - ps, (float) p1.z - ps,
                        (float) p1.x + ps, (float) p1.y + offY + ps, (float) p1.z + ps, 240, 249, 255, Math.min(255, a1));
            }
        }
    }

    private static void renderTargetEsp(Matrix4f mat, VertexConsumer vc) {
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

        String mode = esp.style.getValue();
        if ("Спираль".equals(mode)) {
            int strands = 2;
            int segs = 38;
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
            // Glowing star core above head
            float starY = (float) (ty + h + 0.24 + Math.sin(t * 2.0) * 0.04);
            float ss = 0.075f;
            drawCube(mat, vc, (float) tx - ss, starY - ss, (float) tz - ss, (float) tx + ss, starY + ss, (float) tz + ss, 255, 255, 255, 240);
            drawCube(mat, vc, (float) tx - ss * 1.8f, starY - ss * 1.8f, (float) tz - ss * 1.8f, (float) tx + ss * 1.8f, starY + ss * 1.8f, (float) tz + ss * 1.8f, r, g, b, 110);
        } else if ("Ленты".equals(mode)) {
            int count = Math.max(1, Math.min(4, esp.ribbons.getValue().intValue()));
            int segs = 26;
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

                    int a = Math.round(210 * (float) Math.sin(frac1 * Math.PI));
                    vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
                    vc.addVertex(mat, x1, y1 + 0.11f, z1).setColor(240, 249, 255, a);
                    vc.addVertex(mat, x2, y2 + 0.11f, z2).setColor(240, 249, 255, a);
                    vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
                }
            }
        } else if ("Призраки".equals(mode)) {
            int ghosts = 3;
            int trailSteps = 12;
            for (int gIdx = 0; gIdx < ghosts; gIdx++) {
                double phase = (Math.PI * 2.0 * gIdx) / ghosts;
                for (int step = trailSteps; step >= 0; step--) {
                    double ts = t - step * 0.14;
                    double ang = ts * 1.45 + phase;
                    double gy = ty + h * (0.25 + 0.55 * (Math.sin(ts * 1.8 + phase) * 0.5 + 0.5));
                    double gx = tx + Math.cos(ang) * rad;
                    double gz = tz + Math.sin(ang) * rad;

                    float frac = 1f - (float) step / (trailSteps + 1);
                    float size = 0.025f + 0.065f * frac;
                    int alpha = Math.round(230 * frac * frac);
                    drawCube(mat, vc, (float) gx - size, (float) gy - size, (float) gz - size,
                            (float) gx + size, (float) gy + size, (float) gz + size, r, g, b, alpha);
                }
            }
        } else if ("Уголки".equals(mode)) {
            AABB box = target.getBoundingBox().inflate(0.12);
            drawCornerBrackets(mat, vc, box, 0.028f, 0.30f, r, g, b, 225);
        } else {
            float y1 = (float) ((Math.sin(t) * 0.5 + 0.5) * h);
            float y2 = (float) ((Math.cos(t) * 0.5 + 0.5) * h);
            drawRing(mat, vc, (float) tx, (float) ty + y1, (float) tz, rad, rad + 0.075f, 32, r, g, b, 220);
            drawRing(mat, vc, (float) tx, (float) ty + y2, (float) tz, rad * 0.85f, rad * 0.85f + 0.045f, 28, 224, 242, 254, 155);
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

    private static void renderNimb(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.Nimb nimb = ModuleManager.get().getModule(VisualModules.Nimb.class);
        if (nimb == null || !nimb.isEnabled() || mc.options.getCameraType().isFirstPerson()) return;

        int col = nimb.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float rad = nimb.radius.getValue().floatValue();
        float bob = (float) Math.sin(System.currentTimeMillis() * 0.004) * 0.03f;

        float cx = (float) mc.player.getX();
        float cy = (float) (mc.player.getY() + mc.player.getBbHeight() + 0.24 + bob);
        float cz = (float) mc.player.getZ();

        drawRing(mat, vc, cx, cy, cz, rad, rad + 0.055f, 36, r, g, b, 230);
        drawRing(mat, vc, cx, cy + 0.005f, cz, rad * 0.94f, rad + 0.08f, 36, 224, 242, 254, 95);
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
        for (int side = -1; side <= 1; side += 2) {
            for (int f = 0; f < feathers; f++) {
                float frac = f / (float) Math.max(1, feathers - 1);
                double spanMul = "Дракон".equals(style) ? (0.45 + Math.sin(frac * 2.2) * 0.65)
                        : ("Паук".equals(style) ? (0.55 + frac * 0.45) : (0.38 + (1.0 - frac * 0.45) * 0.68));
                double span = spanMul * sc;
                double lift = ("Паук".equals(style) ? (0.48 - frac * 0.65) : (0.46 - frac * 0.72 + flap * (0.35 + (1.0 - frac) * 0.65))) * sc;
                double sweepBack = -(0.20 + frac * 0.22 + Math.abs(flap) * 0.18) * sc;
                double thickness = ("Сияние".equals(style) ? 0.16 : 0.11) * sc;

                double lx1 = side * 0.08 * sc;
                double ly1 = (0.16 - frac * 0.26) * sc;
                double lx2 = side * span;
                double ly2 = lift;
                double lx3 = side * (span * 0.90);
                double ly3 = lift - thickness;
                double lx4 = side * 0.08 * sc;
                double ly4 = ly1 - thickness * 0.75;

                float wx1 = (float) (baseX + lx1 * cosY);
                float wz1 = (float) (baseZ + lx1 * sinY);
                float wx2 = (float) (baseX + lx2 * cosY - sweepBack * sinY);
                float wz2 = (float) (baseZ + lx2 * sinY + sweepBack * cosY);
                float wx3 = (float) (baseX + lx3 * cosY - (sweepBack - 0.05 * sc) * sinY);
                float wz3 = (float) (baseZ + lx3 * sinY + (sweepBack - 0.05 * sc) * cosY);
                float wx4 = (float) (baseX + lx4 * cosY);
                float wz4 = (float) (baseZ + lx4 * sinY);

                int a1 = Math.round(200 - frac * 55);
                int a2 = Math.round(135 - frac * 45);
                vc.addVertex(mat, wx1, (float) (baseY + ly1), wz1).setColor(240, 249, 255, a1);
                vc.addVertex(mat, wx2, (float) (baseY + ly2), wz2).setColor(r, g, b, a2);
                vc.addVertex(mat, wx3, (float) (baseY + ly3), wz3).setColor(r, g, b, a2);
                vc.addVertex(mat, wx4, (float) (baseY + ly4), wz4).setColor(240, 249, 255, a1);
            }
        }
    }

    private static void renderCosmetics(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        if (mc.options.getCameraType().isFirstPerson()) return;
        double yawRad = Math.toRadians(-mc.player.getYRot());
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);

        // Backpacks (3D glowing crystal pack)
        VisualModules.Backpacks bp = ModuleManager.get().getModule(VisualModules.Backpacks.class);
        if (bp != null && bp.isEnabled()) {
            int col = bp.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            float bx = (float) (mc.player.getX() - sinY * 0.25);
            float by = (float) (mc.player.getY() + mc.player.getBbHeight() * 0.56);
            float bz = (float) (mc.player.getZ() + cosY * 0.25);
            drawCube(mat, vc, bx - 0.14f, by - 0.22f, bz - 0.14f, bx + 0.14f, by + 0.22f, bz + 0.14f, r, g, b, 175);
        }

        // Pets (orbiting glowing companion)
        VisualModules.Pets pets = ModuleManager.get().getModule(VisualModules.Pets.class);
        if (pets != null && pets.isEnabled()) {
            int col = pets.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            double t = System.currentTimeMillis() * 0.0022 * pets.speed.getValue();
            float px = (float) (mc.player.getX() + Math.cos(t) * 1.15);
            float py = (float) (mc.player.getY() + 1.35 + Math.sin(t * 2.0) * 0.18);
            float pz = (float) (mc.player.getZ() + Math.sin(t) * 1.15);
            drawCube(mat, vc, px - 0.11f, py - 0.11f, pz - 0.11f, px + 0.11f, py + 0.11f, pz + 0.11f, r, g, b, 215);
        }

        // Capes (energy cape behind player)
        VisualModules.Capes capes = ModuleManager.get().getModule(VisualModules.Capes.class);
        if (capes != null && capes.isEnabled()) {
            int col = capes.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            double sway = Math.sin(System.currentTimeMillis() * 0.004) * 0.08 + 0.25;
            float topX = (float) (mc.player.getX() - sinY * 0.18);
            float topZ = (float) (mc.player.getZ() + cosY * 0.18);
            float botX = (float) (mc.player.getX() - sinY * (0.35 + sway));
            float botZ = (float) (mc.player.getZ() + cosY * (0.35 + sway));
            float topY = (float) (mc.player.getY() + mc.player.getBbHeight() * 0.78);
            float botY = (float) (mc.player.getY() + 0.25);

            float hw = 0.25f;
            vc.addVertex(mat, topX - (float) cosY * hw, topY, topZ - (float) sinY * hw).setColor(240, 249, 255, 190);
            vc.addVertex(mat, topX + (float) cosY * hw, topY, topZ + (float) sinY * hw).setColor(240, 249, 255, 190);
            vc.addVertex(mat, botX + (float) cosY * hw, botY, botZ + (float) sinY * hw).setColor(r, g, b, 130);
            vc.addVertex(mat, botX - (float) cosY * hw, botY, botZ - (float) sinY * hw).setColor(r, g, b, 130);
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

    private static void renderWorldParticles(Matrix4f mat, VertexConsumer vc) {
        VisualModules.WorldParticles wp = ModuleManager.get().getModule(VisualModules.WorldParticles.class);
        if (wp == null || !wp.isEnabled() || WORLD_PARTICLES.isEmpty()) return;

        int col = wp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float sc = wp.size.getValue().floatValue();
        String type = wp.type.getValue();
        long now = System.currentTimeMillis();

        for (WorldParticle p : WORLD_PARTICLES) {
            float life = (now - p.spawnTime) / 7000f;
            float fade = life < 0.15f ? (life / 0.15f) : (life > 0.85f ? (1f - life) / 0.15f : 1f);
            int alpha = Math.max(10, Math.round(185 * fade));
            float s = 0.04f * sc;
            float x = (float) p.x, y = (float) p.y, z = (float) p.z;
            if ("Кольца".equals(type)) {
                drawRing(mat, vc, x, y, z, s * 1.4f, s * 2.1f, 10, r, g, b, alpha);
            } else if ("Лучи".equals(type) || "Кометы".equals(type)) {
                drawCube(mat, vc, x - s * 0.6f, y - s * 2.2f, z - s * 0.6f, x + s * 0.6f, y + s * 2.2f, z + s * 0.6f, r, g, b, alpha);
            } else {
                drawCube(mat, vc, x - s, y - s, z - s, x + s, y + s, z + s, r, g, b, alpha);
            }
        }
    }

    private static void renderHitParticles(Matrix4f mat, VertexConsumer vc) {
        VisualModules.HitParticles hp = ModuleManager.get().getModule(VisualModules.HitParticles.class);
        if (hp == null || !hp.isEnabled() || HIT_PARTICLES.isEmpty()) return;

        int col = hp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float sc = hp.size.getValue().floatValue();
        float durMs = hp.duration.getValue().floatValue() * 1000f;
        long now = System.currentTimeMillis();

        for (HitParticle p : HIT_PARTICLES) {
            float age = (now - p.spawnTime) / durMs;
            int a = Math.max(0, Math.round(235 * (1f - age)));
            float s = 0.055f * sc * (1f - age * 0.4f);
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
        float durMs = hb.duration.getValue().floatValue() * 1000f;
        long now = System.currentTimeMillis();

        Iterator<HitBubble> it = HIT_BUBBLES.iterator();
        while (it.hasNext()) {
            HitBubble bubble = it.next();
            float age = (now - bubble.time) / durMs;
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
        int col = ft.color.getValue();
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
