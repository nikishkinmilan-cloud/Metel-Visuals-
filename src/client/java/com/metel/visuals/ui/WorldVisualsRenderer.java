package com.metel.visuals.ui;

import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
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
import net.minecraft.world.entity.item.ItemEntity;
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
    private static final ByteBufferBuilder HAND_BYTE_BUFFER = new ByteBufferBuilder(4096);
    private static final MultiBufferSource.BufferSource HAND_BUFFER_SOURCE = MultiBufferSource.immediate(HAND_BYTE_BUFFER);

    private static final Identifier TEX_GLOW = Identifier.fromNamespaceAndPath("metel", "textures/effects/glow.png");
    private static final Identifier TEX_RUNE = Identifier.fromNamespaceAndPath("metel", "textures/effects/circle_rune.png");
    private static final Identifier TEX_STAR = Identifier.fromNamespaceAndPath("metel", "textures/effects/star.png");
    private static final Identifier TEX_SPARKLE = Identifier.fromNamespaceAndPath("metel", "textures/effects/sparkle.png");
    private static final Identifier TEX_SNOW = Identifier.fromNamespaceAndPath("metel", "textures/effects/snowflake.png");
    private static final Identifier TEX_VFX_BEAM = Identifier.fromNamespaceAndPath("metel", "textures/effects/vfx_beam.png");
    private static final Identifier TEX_VFX_FEATHER = Identifier.fromNamespaceAndPath("metel", "textures/effects/vfx_feather.png");
    private static final Identifier TEX_VFX_EMBER = Identifier.fromNamespaceAndPath("metel", "textures/effects/vfx_ember.png");
    private static final Identifier TEX_TARGET_CORNERS = Identifier.fromNamespaceAndPath("metel", "textures/effects/target_corners.png");
    private static final Identifier TEX_TARGET_CROSS = Identifier.fromNamespaceAndPath("metel", "textures/effects/target_cross.png");
    private static final Identifier TEX_TARGET_RING = Identifier.fromNamespaceAndPath("metel", "textures/effects/target_ring.png");
    private static final Identifier TEX_TARGET_BLADES = Identifier.fromNamespaceAndPath("metel", "textures/effects/target_blades.png");
    private static final Identifier TEX_TARGET_SHARP_CORNERS = Identifier.fromNamespaceAndPath("metel", "textures/effects/target_sharp_corners.png");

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
            long elapsedMs = now - kb.spawnTime;
            if (elapsedMs >= kb.detonateDelayMs) {
                float postP = (float) (elapsedMs - kb.detonateDelayMs) / Math.max(1f, kb.durationMs - kb.detonateDelayMs);
                boolean isBurnMode = "Сгорание".equals(kb.mode);
                boolean isFreezeMode = "Заморозка".equals(kb.mode);
                for (int si = 0; si < kb.shards.size(); si++) {
                    KillShard s = kb.shards.get(si);
                    s.prevX = s.x;
                    s.prevY = s.y;
                    s.prevZ = s.z;
                    if (isBurnMode) {
                        if (postP > 0.08f) {
                            double swirl = Math.sin(now * 0.0045 + si * 0.63) * 0.007;
                            s.vx += swirl;
                            s.vz += Math.cos(now * 0.0045 + si * 0.47) * 0.007;
                            s.x += s.vx * 0.48;
                            s.y += s.vy * 0.46;
                            s.z += s.vz * 0.48;
                            s.vx *= 0.985;
                            s.vy *= 0.992;
                            s.vz *= 0.985;
                        }
                    } else if (isFreezeMode) {
                        if (postP >= 0.42f) {
                            s.x += s.vx;
                            s.y += s.vy;
                            s.z += s.vz;
                            s.vy -= 0.016;
                            s.vx *= 0.97;
                            s.vz *= 0.97;
                        }
                    } else {
                        s.x += s.vx;
                        s.y += s.vy;
                        s.z += s.vz;
                        s.vy -= 0.014;
                        s.vx *= 0.96;
                        s.vz *= 0.96;
                    }
                }
            }
        }

        // Ambient World Particles & 3D World Snow
        VisualModules.WorldParticles wp = ModuleManager.get().getModule(VisualModules.WorldParticles.class);
        VisualModules.SnowfallEffect sf = ModuleManager.get().getModule(VisualModules.SnowfallEffect.class);
        boolean wpOn = wp != null && wp.isEnabled();
        boolean sfOn = sf != null && sf.isEnabled();
        if (wpOn || sfOn) {
            int targetCount = wpOn ? wp.count.getValue().intValue() : Math.min(90, sf.density.getValue().intValue());
            double spdMul = wpOn ? wp.speed.getValue() : 1.0;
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

    public static void clearKillBursts() {
        KILL_BURSTS.clear();
    }

    public static void triggerShahedDemo() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 look = mc.player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0, look.z);
        if (flatLook.lengthSqr() < 0.001) flatLook = new Vec3(0, 0, 1);
        else flatLook = flatLook.normalize();
        // Place dummy right on the ground in front of the player, facing slightly toward the camera
        Vec3 targetPos = new Vec3(
                mc.player.getX() + flatLook.x * 4.2,
                mc.player.getY() + 0.9,
                mc.player.getZ() + flatLook.z * 4.2
        );
        float yaw = (float) (Math.toDegrees(Math.atan2(-flatLook.x, -flatLook.z)));
        VisualModules.KillEffect ke = ModuleManager.get().getModule(VisualModules.KillEffect.class);
        String mode = ke != null ? ke.style.getValue() : "Колени";
        float sc = ke != null ? ke.size.getValue().floatValue() : 1.2f;
        int col = ke != null ? ke.color.getValue() : 0xFF7DD3FC;
        boolean trails = ke == null || ke.trails.getValue();
        double durSec = ke != null ? ke.duration.getValue() : 1.8;
        spawnKillBurstWithMode(mc.player.position().add(0, 1.2, 0), targetPos, mode, col, sc, durSec, trails, yaw, 1.8f, 0.6f);
    }

    private static void spawnKillBurst(Vec3 from, Vec3 targetPos, VisualModules.KillEffect ke) {
        float yaw = lastTarget != null ? lastTarget.getYRot() : 0f;
        float bh = lastTarget != null ? lastTarget.getBbHeight() : 1.8f;
        float bw = lastTarget != null ? lastTarget.getBbWidth() : 0.6f;
        spawnKillBurstWithMode(from, targetPos, ke.style.getValue(), ke.color.getValue(),
                ke.size.getValue().floatValue(), ke.duration.getValue(), ke.trails.getValue(), yaw, bh, bw);
    }

    private static void spawnKillBurstWithMode(Vec3 from, Vec3 targetPos, String mode, int col, float sc,
                                               double durSec, boolean trails, float bodyYaw, float bbHeight, float bbWidth) {
        boolean isShahed = "Шахед".equals(mode) || "Хашед".equals(mode);
        boolean isBurn = "Сгорание".equals(mode);
        boolean isKneel = "Колени".equals(mode);
        boolean isFreeze = "Заморозка".equals(mode);
        long delay = isShahed ? 2400L : 0L;
        double effectiveDur = isKneel ? Math.max(durSec, 3.6) : (isBurn ? Math.max(durSec, 3.2) : durSec);
        long dur = (long) (effectiveDur * 1000.0) + delay;
        List<KillShard> shards;
        if (isBurn) {
            // Spawn 96 body-shaped ash flakes + hot embers across head/torso/arms/legs
            int ashCount = 96;
            shards = new ArrayList<>(ashCount);
            double groundY = targetPos.y - bbHeight * 0.5;
            double yawRad = Math.toRadians(bodyYaw);
            double cr = Math.cos(yawRad), sr = Math.sin(yawRad);
            float hScale = bbHeight / 1.8f;
            float wScale = bbWidth / 0.6f;
            for (int i = 0; i < ashCount; i++) {
                double lx, ly, lz;
                double pick = RNG.nextDouble();
                if (pick < 0.22) {
                    // Head volume
                    lx = (RNG.nextDouble() - 0.5) * 0.48 * wScale;
                    ly = (1.42 + RNG.nextDouble() * 0.44) * hScale;
                    lz = (RNG.nextDouble() - 0.5) * 0.48 * wScale;
                } else if (pick < 0.56) {
                    // Torso volume
                    lx = (RNG.nextDouble() - 0.5) * 0.48 * wScale;
                    ly = (0.72 + RNG.nextDouble() * 0.70) * hScale;
                    lz = (RNG.nextDouble() - 0.5) * 0.26 * wScale;
                } else if (pick < 0.76) {
                    // Arms volume
                    double side = RNG.nextBoolean() ? 1.0 : -1.0;
                    lx = side * (0.26 + RNG.nextDouble() * 0.22) * wScale;
                    ly = (0.72 + RNG.nextDouble() * 0.68) * hScale;
                    lz = (RNG.nextDouble() - 0.5) * 0.24 * wScale;
                } else {
                    // Legs volume
                    double side = RNG.nextBoolean() ? 1.0 : -1.0;
                    lx = side * (0.04 + RNG.nextDouble() * 0.19) * wScale;
                    ly = RNG.nextDouble() * 0.72 * hScale;
                    lz = (RNG.nextDouble() - 0.5) * 0.24 * wScale;
                }
                double wx = targetPos.x + lx * cr - lz * sr;
                double wz = targetPos.z + lx * sr + lz * cr;
                double wy = groundY + ly;
                // Gentle wind drift + rising buoyant embers
                double windX = 0.035 + (RNG.nextDouble() - 0.35) * 0.085;
                double windY = 0.025 + RNG.nextDouble() * 0.095;
                double windZ = (RNG.nextDouble() - 0.5) * 0.085;
                shards.add(new KillShard(wx, wy, wz, windX, windY, windZ));
            }
        } else if (isFreeze) {
            int iceCount = 44;
            shards = new ArrayList<>(iceCount);
            double groundY = targetPos.y - bbHeight * 0.5;
            for (int i = 0; i < iceCount; i++) {
                double lx = (RNG.nextDouble() - 0.5) * bbWidth * 1.1;
                double ly = RNG.nextDouble() * bbHeight;
                double lz = (RNG.nextDouble() - 0.5) * bbWidth * 1.1;
                double theta = RNG.nextDouble() * Math.PI * 2.0;
                double speed = (0.09 + RNG.nextDouble() * 0.17) * sc;
                shards.add(new KillShard(targetPos.x + lx, groundY + ly, targetPos.z + lz,
                        Math.cos(theta) * speed, 0.08 + RNG.nextDouble() * 0.14, Math.sin(theta) * speed));
            }
        } else {
            int shardCount = (isShahed || "Супернова".equals(mode)) ? 48 : 28;
            shards = new ArrayList<>(shardCount);
            for (int i = 0; i < shardCount; i++) {
                double theta = RNG.nextDouble() * Math.PI * 2.0;
                double phi = (RNG.nextDouble() - 0.30) * Math.PI;
                double speed = (0.16 + RNG.nextDouble() * 0.28) * sc;
                double vx = Math.cos(theta) * Math.cos(phi) * speed;
                double vy = (Math.sin(phi) + 0.50) * speed;
                double vz = Math.sin(theta) * Math.cos(phi) * speed;
                shards.add(new KillShard(targetPos.x, targetPos.y, targetPos.z, vx, vy, vz));
            }
        }
        double launchAng = RNG.nextDouble() * Math.PI * 2.0;
        Vec3 launchFrom = isShahed
                ? new Vec3(targetPos.x + Math.cos(launchAng) * 34.0, targetPos.y + 19.0, targetPos.z + Math.sin(launchAng) * 34.0)
                : from;
        KILL_BURSTS.add(new KillBurst(launchFrom, targetPos, mode, col, sc, delay, dur, trails, System.currentTimeMillis(), shards, bodyYaw, bbHeight, bbWidth));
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
        try {
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            Camera cam = mc.gameRenderer.getMainCamera();

            renderWorldCustomizer(mat, consumers, cam, camPos);
            renderJumpCircles(mat, consumers);
            renderTrails(mat, consumers, cam);
            renderTargetEsp(mat, consumers, cam);
            renderKillBursts(mat, consumers, cam);
            renderNimb(mat, consumers, cam, mc);
            renderCosmetics(mat, consumers, cam, mc);
            renderWorldParticles(mat, consumers, cam);
            renderCustomWeather(mat, consumers, cam, mc);
            renderHitParticles(mat, consumers, cam);
            renderHitBubbles(mat, consumers, cam);

            if (hasAnyQuadModuleEnabled()) {
                VertexConsumer quads = consumers.getBuffer(RenderTypes.debugQuads());
                renderHitColor(mat, quads);
                renderHitRange(mat, quads, mc);
                renderChinaHat(mat, quads, mc);
                renderAngelWings(mat, quads, mc);
                renderBodyGlow(mat, quads, mc);
                renderBlockHighlight(mat, quads, mc);
                renderPredictions(mat, quads, mc);
                renderFtHelper(mat, quads, mc);
                renderTntTimer(mat, quads, mc);
            }
        } catch (Throwable ignored) {
            // Guard against Sodium/Fabric Rendering buffer state exceptions
        } finally {
            poseStack.popPose();
        }
    }


    private static boolean hasAnyQuadModuleEnabled() {
        ModuleManager mm = ModuleManager.get();
        return isModOn(mm, VisualModules.HitColor.class)
                || isModOn(mm, VisualModules.HitRange.class)
                || isModOn(mm, VisualModules.ChinaHat.class)
                || isModOn(mm, VisualModules.AngelWings.class)
                || isModOn(mm, VisualModules.BodyGlow.class)
                || isModOn(mm, VisualModules.BlockHighlight.class)
                || isModOn(mm, VisualModules.Predictions.class)
                || isModOn(mm, VisualModules.FtHelper.class)
;
    }

    private static boolean isModOn(ModuleManager mm, Class<? extends com.metel.visuals.module.Module> cls) {
        var m = mm.getModule(cls);
        return m != null && m.isEnabled();
    }

    private static void renderWorldCustomizer(Matrix4f mat, MultiBufferSource consumers, Camera cam, Vec3 camPos) {
        VisualModules.WorldCustomizer wc = ModuleManager.get().getModule(VisualModules.WorldCustomizer.class);
        if (wc == null || !wc.isEnabled()) return;

        String sky = wc.skyMode.getValue();
        boolean drawSky = !"Выкл".equals(sky);
        boolean drawFog = wc.fog.getValue();
        if (!drawSky && !drawFog) return;

        int col1 = wc.color.getValue();
        int col2 = switch (sky) {
            case "Aurora" -> 0xFF22D3EE;
            case "Nebula" -> 0xFFEC4899;
            case "Galaxy" -> 0xFF6366F1;
            case "Sunset" -> 0xFFF59E0B;
            case "Lava" -> 0xFFEF4444;
            default -> 0xFF38BDF8;
        };
        int zenithCol = switch (sky) {
            case "Sunset" -> 0xFF1E1B4B;
            case "Lava" -> 0xFF1F0910;
            case "Nebula" -> 0xFF1A0B2E;
            default -> 0xFF070A17;
        };
        int r1 = (col1 >> 16) & 0xFF, g1 = (col1 >> 8) & 0xFF, b1 = col1 & 0xFF;
        int r2 = (col2 >> 16) & 0xFF, g2 = (col2 >> 8) & 0xFF, b2 = col2 & 0xFF;
        int rz = (zenithCol >> 16) & 0xFF, gz = (zenithCol >> 8) & 0xFF, bz = zenithCol & 0xFF;

        float intensity = wc.density.getValue().floatValue() / 100f;
        float fogFrac = wc.fogDensity.getValue().floatValue() / 100f;
        double t = System.currentTimeMillis() * 0.00055;
        float camX = (float) camPos.x;
        float camY = (float) camPos.y;
        float camZ = (float) camPos.z;

        // PASS 1: High-altitude Aurora ribbons & meteor trails (real world fog is handled by AtmosphericFogEnvironmentMixin)
        if (drawSky) {
            VertexConsumer vc = consumers.getBuffer(RenderTypes.debugQuads());

            int segs = 44;
            for (int band = 0; band < 3; band++) {
                float rad = 42f + band * 14f;
                float baseCy = camY + 34f + band * 7f;
                int alpha = Math.round((110 - band * 22) * intensity);
                for (int i = 0; i < segs; i++) {
                    double a1 = (Math.PI * 2.0 * i) / segs + t * (band % 2 == 0 ? 0.25 : -0.18);
                    double a2 = (Math.PI * 2.0 * (i + 1)) / segs + t * (band % 2 == 0 ? 0.25 : -0.18);
                    float w1 = (float) (Math.sin(a1 * 3.0 + t * 2.2 + band) * 5.5 + Math.cos(a1 * 5.0 - t * 1.6) * 2.5);
                    float w2 = (float) (Math.sin(a2 * 3.0 + t * 2.2 + band) * 5.5 + Math.cos(a2 * 5.0 - t * 1.6) * 2.5);
                    float x1 = camX + (float) Math.cos(a1) * rad, z1 = camZ + (float) Math.sin(a1) * rad;
                    float x2 = camX + (float) Math.cos(a2) * rad, z2 = camZ + (float) Math.sin(a2) * rad;
                    vc.addVertex(mat, x1, baseCy + w1, z1).setColor(r1, g1, b1, alpha);
                    vc.addVertex(mat, x1, baseCy + w1 + 14f, z1).setColor(r2, g2, b2, 0);
                    vc.addVertex(mat, x2, baseCy + w2 + 14f, z2).setColor(r2, g2, b2, 0);
                    vc.addVertex(mat, x2, baseCy + w2, z2).setColor(r1, g1, b1, alpha);
                }
            }

            if (wc.meteors.getValue()) {
                for (int m = 0; m < 4; m++) {
                    double cycle = ((System.currentTimeMillis() + m * 1750L) % 5200L) / 5200.0;
                    if (cycle > 0.45) continue;
                    double p = cycle / 0.45;
                    double baseAng = m * 1.57 + 0.4;
                    double startX = camX + Math.cos(baseAng) * 44.0;
                    double startZ = camZ + Math.sin(baseAng) * 44.0;
                    double dirX = -Math.sin(baseAng) * 28.0;
                    double dirZ = Math.cos(baseAng) * 28.0;
                    float mx1 = (float) (startX + dirX * p), my1 = (float) (camY + 42.0 - p * 18.0), mz1 = (float) (startZ + dirZ * p);
                    float mx2 = (float) (startX + dirX * Math.max(0.0, p - 0.16)), my2 = (float) (camY + 42.0 - Math.max(0.0, p - 0.16) * 18.0), mz2 = (float) (startZ + dirZ * Math.max(0.0, p - 0.16));
                    int mAlpha = Math.round(240 * (float) Math.sin(p * Math.PI));
                    drawCylinderTube3D(mat, vc, mx1, my1, mz1, mx2, my2, mz2, 0.24f, 0.03f, 5, 240, 249, 255, mAlpha, false);
                }
            }
        }

        // PASS 2: Emissive meteor heads (RenderTypes.eyes additive bloom)
        if (drawSky && wc.meteors.getValue()) {
            VertexConsumer glowVc = consumers.getBuffer(RenderTypes.eyes(TEX_GLOW));
                for (int m = 0; m < 4; m++) {
                    double cycle = ((System.currentTimeMillis() + m * 1750L) % 5200L) / 5200.0;
                    if (cycle > 0.45) continue;
                    double p = cycle / 0.45;
                    double baseAng = m * 1.57 + 0.4;
                    float mx1 = (float) (camX + Math.cos(baseAng) * 44.0 - Math.sin(baseAng) * 28.0 * p);
                    float my1 = (float) (camY + 42.0 - p * 18.0);
                    float mz1 = (float) (camZ + Math.sin(baseAng) * 44.0 + Math.cos(baseAng) * 28.0 * p);
                    int mAlpha = Math.round(240 * (float) Math.sin(p * Math.PI));
                    drawBillboard(mat, glowVc, cam, mx1, my1, mz1, 2.8f, r2, g2, b2, Math.round(mAlpha * 0.7f));
            }
        }

        // PASS 3 & 4: TEX_STAR & TEX_SPARKLE
        if (drawSky && wc.meteors.getValue()) {
            VertexConsumer starVc = consumers.getBuffer(RenderTypes.eyes(TEX_STAR));
            for (int s = 0; s < 56; s += 4) {
                double sa = s * 2.39996 + t * 0.04;
                double sRad = 34.0 + (s % 7) * 5.8;
                float twinkle = 0.45f + 0.55f * (float) Math.sin(t * 4.5 + s * 1.7);
                int saAlpha = Math.round(225 * twinkle * intensity);
                float size = (s % 5 == 0) ? (0.85f + 0.35f * twinkle) : (0.48f + 0.25f * twinkle);
                drawBillboard(mat, starVc, cam, camX + (float) (Math.cos(sa) * sRad), camY + 18f + (s % 9) * 4.2f,
                        camZ + (float) (Math.sin(sa) * sRad), size, 240, 249, 255, saAlpha);
            }
            for (int m = 0; m < 4; m++) {
                double cycle = ((System.currentTimeMillis() + m * 1750L) % 5200L) / 5200.0;
                if (cycle > 0.45) continue;
                double p = cycle / 0.45;
                double baseAng = m * 1.57 + 0.4;
                float mx1 = (float) (camX + Math.cos(baseAng) * 44.0 - Math.sin(baseAng) * 28.0 * p);
                float my1 = (float) (camY + 42.0 - p * 18.0);
                float mz1 = (float) (camZ + Math.sin(baseAng) * 44.0 + Math.cos(baseAng) * 28.0 * p);
                int mAlpha = Math.round(240 * (float) Math.sin(p * Math.PI));
                drawBillboard(mat, starVc, cam, mx1, my1, mz1, 1.45f, 255, 255, 255, mAlpha);
            }

            VertexConsumer sparkVc = consumers.getBuffer(RenderTypes.eyes(TEX_SPARKLE));
            for (int s = 0; s < 56; s++) {
                if (s % 4 == 0) continue;
                double sa = s * 2.39996 + t * 0.04;
                double sRad = 34.0 + (s % 7) * 5.8;
                float twinkle = 0.45f + 0.55f * (float) Math.sin(t * 4.5 + s * 1.7);
                int saAlpha = Math.round(225 * twinkle * intensity);
                float size = (s % 5 == 0) ? (0.85f + 0.35f * twinkle) : (0.48f + 0.25f * twinkle);
                drawBillboard(mat, sparkVc, cam, camX + (float) (Math.cos(sa) * sRad), camY + 18f + (s % 9) * 4.2f,
                        camZ + (float) (Math.sin(sa) * sRad), size, 240, 249, 255, saAlpha);
            }
        }
    }

    private static void renderKillBursts(Matrix4f mat, MultiBufferSource consumers, Camera cam) {
        if (KILL_BURSTS.isEmpty()) return;
        long now = System.currentTimeMillis();

        for (KillBurst kb : KILL_BURSTS) {
            long elapsed = now - kb.spawnTime;
            int col = kb.color;
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            String mode = kb.mode;

            if (("Шахед".equals(mode) || "Хашед".equals(mode)) && elapsed < kb.detonateDelayMs) {
                float p = (float) elapsed / Math.max(1f, kb.detonateDelayMs);
                // Smooth accelerating curved terminal dive ("летит, летит, летит...")
                float ease = (float) Math.pow(p, 1.35);
                double dx = kb.target.x - kb.from.x;
                double dy = kb.target.y - kb.from.y;
                double dz = kb.target.z - kb.from.z;
                // Curved arc lateral sway + high cruise before diving
                double arcY = Math.sin(p * Math.PI) * 5.5;
                double perpX = -dz * 0.16;
                double perpZ = dx * 0.16;
                double sway = Math.sin(p * Math.PI);

                float px = (float) (kb.from.x + dx * ease + perpX * sway);
                float py = (float) (kb.from.y + dy * ease + arcY);
                float pz = (float) (kb.from.z + dz * ease + perpZ * sway);

                // Tangent direction for realistic pitch alignment along curved path
                float pNext = Math.min(1f, p + 0.03f);
                float eNext = (float) Math.pow(pNext, 1.35);
                float sNext = (float) Math.sin(pNext * Math.PI);
                float txDir = (float) (kb.from.x + dx * eNext + perpX * sNext) - px;
                float tyDir = (float) (kb.from.y + dy * eNext + Math.sin(pNext * Math.PI) * 5.5) - py;
                float tzDir = (float) (kb.from.z + dz * eNext + perpZ * sNext) - pz;

                float droneScale = 0.78f * kb.scale;
                drawShahedModel(mat, consumers.getBuffer(RenderTypes.debugQuads()), px, py, pz, txDir, tyDir, tzDir, droneScale, now, r, g, b);
                double len = Math.max(0.001, Math.sqrt(txDir * txDir + tyDir * tyDir + tzDir * tzDir));
                float ux = (float) (txDir / len), uy = (float) (tyDir / len), uz = (float) (tzDir / len);
                float fx = px - ux * 0.72f * kb.scale;
                float fy = py - uy * 0.72f * kb.scale;
                float fz = pz - uz * 0.72f * kb.scale;
                drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), cam, fx, fy, fz, 0.72f * kb.scale, 255, 145, 45, 240);
                drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_STAR)), cam, fx, fy, fz, 0.40f * kb.scale, 255, 245, 195, 250);
                // Long 10-sphere 3D smoke & fire contrail
                for (int tIdx = 1; tIdx <= 10; tIdx++) {
                    float dist = tIdx * 0.42f * kb.scale;
                    float sr = (0.09f + tIdx * 0.028f) * kb.scale;
                    int sa = Math.max(18, 185 - tIdx * 16);
                    boolean hot = tIdx <= 3;
                    drawShadedSphere3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), fx - ux * dist, fy - uy * dist, fz - uz * dist, sr, 5, 8,
                            hot ? 255 : 100, hot ? (160 - tIdx * 25) : 105, hot ? 40 : 120, sa);
                }
                // Shrinking target lock-on ring on the ground
                float lockR = (1.65f - p * 1.15f) * kb.scale;
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), (float) kb.target.x, (float) kb.target.y - 0.86f, (float) kb.target.z,
                        lockR, 0.042f * kb.scale, 32, 6, 0f, p * 6f, 255, 110, 35, Math.round(220 * p));
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_RUNE)), (float) kb.target.x, (float) kb.target.y - 0.88f, (float) kb.target.z,
                        lockR * 1.25f, p * 5.5f, 255, 140, 45, Math.round(190 * p));
                continue;
            }

            float postFrac = Math.max(0f, Math.min(1f,
                    (float) (elapsed - kb.detonateDelayMs) / Math.max(1f, kb.durationMs - kb.detonateDelayMs)));
            float tx = (float) kb.target.x, ty = (float) kb.target.y, tz = (float) kb.target.z;

            if ("Молния".equals(mode)) {
                int fadeA = Math.max(0, Math.round(255 * (1f - postFrac)));
                if (postFrac < 0.72f) {
                    drawLightningBolt3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty - 0.85f, tz, tx, ty + 12.5f * kb.scale, tz, kb.scale, r, g, b, fadeA);
                    drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), cam, tx, ty + 0.1f, tz, 2.0f * kb.scale * (1f - postFrac), r, g, b, fadeA);
                }
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty - 0.85f, tz, (0.4f + postFrac * 2.2f) * kb.scale, 0.045f * kb.scale * (1f - postFrac * 0.5f),
                        32, 6, 0f, 0f, r, g, b, fadeA);
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_RUNE)), tx, ty - 0.85f, tz, (0.5f + postFrac * 2.4f) * kb.scale, postFrac * 3f, r, g, b, fadeA);
            } else if ("Сингулярность".equals(mode)) {
                float pulse = postFrac < 0.75f
                        ? (float) Math.sin((postFrac / 0.75f) * Math.PI * 0.5)
                        : Math.max(0f, 1f - (postFrac - 0.75f) / 0.25f);
                float coreR = 0.48f * kb.scale * pulse;
                int ringA = Math.max(0, Math.round(235 * (1f - postFrac * 0.6f)));
                drawShadedSphere3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty + 0.35f, tz, coreR, 12, 18, 8, 6, 18, 252);
                drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), cam, tx, ty + 0.35f, tz, coreR * 4.5f, r, g, b, Math.round(205 * pulse));
                float rot = now * 0.005f;
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty + 0.35f, tz, coreR * 1.75f, 0.055f * kb.scale, 36, 8, 0.45f, rot, r, g, b, ringA);
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty + 0.35f, tz, coreR * 2.25f, 0.04f * kb.scale, 36, 8, -0.65f, -rot * 1.3f, 224, 242, 254, ringA / 2);
                for (int i = 0; i < 14; i++) {
                    double ang = rot * 1.4 + i * (Math.PI * 2.0 / 14.0);
                    float dist = (1f - postFrac) * 2.4f * kb.scale + 0.25f;
                    float sx = tx + (float) Math.cos(ang) * dist;
                    float sy = ty + 0.35f + (float) Math.sin(ang * 2.0) * 0.4f * (1f - postFrac);
                    float sz = tz + (float) Math.sin(ang) * dist;
                    drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_STAR)), cam, sx, sy, sz, 0.22f * kb.scale, 240, 249, 255, ringA);
                }
            } else if ("Колени".equals(mode)) {
                // Real kneeling + sinking into the ground animation with glowing ground portal & soft additive light
                float groundY = ty - kb.bbHeight * 0.5f;
                float kneelT = Math.min(1f, postFrac / 0.38f);
                float kneelEase = 1f - (float) Math.pow(1f - kneelT, 3.0);
                float sinkT = postFrac <= 0.34f ? 0f : Math.min(1f, (postFrac - 0.34f) / 0.66f);
                float sinkEase = sinkT * sinkT * (3f - 2f * sinkT);
                float sinkOffset = sinkEase * kb.bbHeight * 1.18f;
                int bodyA = Math.max(0, Math.round(235 * (1f - Math.max(0f, (postFrac - 0.55f) / 0.45f))));

                // Expanding glowing ground sinkhole/portal ring & frost decal
                float portalR = (0.38f + Math.min(1f, postFrac * 2.2f) * 0.95f) * kb.scale;
                int portalA = Math.max(0, Math.round(220 * (1f - Math.max(0f, (postFrac - 0.72f) / 0.28f))));
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_RUNE)), tx, groundY + 0.02f, tz,
                        portalR * 1.35f, postFrac * 1.8f, r, g, b, Math.round(portalA * 0.85f));
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), tx, groundY + 0.015f, tz, portalR * 1.8f, 0f, r, g, b, Math.round(portalA * 0.55f));
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, groundY + 0.03f, tz,
                        portalR * 0.85f, 0.028f * kb.scale, 36, 6, 0f, 0f, 210, 240, 255, portalA);

                // Dark pit core right under the kneeling body so it visibly sinks INTO something
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), tx, groundY + 0.025f, tz,
                        portalR * 0.92f, 0f, 8, 18, 36, Math.round(portalA * 0.75f));

                // Draw articulated 3D kneeling silhouette (clips cleanly under groundY as it sinks!)
                drawKneelingBody3D(mat, consumers.getBuffer(RenderTypes.debugQuads()),
                        tx, groundY, tz, kb.bodyYaw, kb.bbHeight, kb.bbWidth,
                        kneelEase, sinkOffset, r, g, b, bodyA);

                // Rising thin halo above bowed head while visible
                float headTopY = groundY + kb.bbHeight * (1f - kneelEase * 0.28f) - sinkOffset + 0.26f;
                if (headTopY > groundY + 0.05f) {
                    drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, headTopY, tz,
                            0.36f * kb.scale, 0.022f * kb.scale, 28, 6, 0f, 0f, 224, 242, 255, Math.round(bodyA * 0.9f));
                }

                // Rising slender ice crystal spikes around rim
                float spikeRise = Math.min(1f, postFrac * 2.5f) * (1f - Math.max(0f, (postFrac - 0.75f) / 0.25f));
                for (int i = 0; i < 6; i++) {
                    double ang = i * (Math.PI / 3.0) + 0.2;
                    float dist = (0.78f + (i % 2) * 0.16f) * kb.scale;
                    float cx = tx + (float) Math.cos(ang) * dist;
                    float cz = tz + (float) Math.sin(ang) * dist;
                    drawHexCrystal3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), cx, groundY, cz,
                            0.11f * kb.scale, (0.52f + (i % 2) * 0.30f) * kb.scale * spikeRise,
                            (float) Math.sin(ang) * 0.28f, (float) -Math.cos(ang) * 0.28f, 165, 228, 255, Math.round(portalA * 0.85f));
                }

                // Soft rising soul/frost wisps from the ground ring
                VertexConsumer wispVc = consumers.getBuffer(RenderTypes.eyes(TEX_STAR));
                for (int wi = 0; wi < 12; wi++) {
                    double ang = wi * 0.55 + postFrac * 3.8;
                    float wr = (0.28f + (wi % 3) * 0.18f) * kb.scale;
                    float wx = tx + (float) Math.cos(ang) * wr;
                    float wz = tz + (float) Math.sin(ang) * wr;
                    float wy = groundY + ((postFrac * 2.2f + wi * 0.19f) % 1.0f) * 2.2f * kb.scale;
                    int wa = Math.max(0, Math.round(190 * (1f - postFrac)));
                    drawBillboard(mat, wispVc, cam, wx, wy, wz, 0.16f * kb.scale, 220, 244, 255, wa);
                }
            } else if ("Сгорание".equals(mode)) {
                // Freeze in place -> char & glow incandescent -> disintegrate into drifting ash & embers
                float groundY = ty - kb.bbHeight * 0.5f;
                // Body silhouette freezes, heats up & chars, then dissolves away as ash takes over
                float charProg = Math.min(1f, postFrac / 0.38f);
                float dissolveProg = postFrac < 0.24f ? 0f : Math.min(1f, (postFrac - 0.24f) / 0.50f);
                int bodyA = Math.max(0, Math.round(240 * (1f - dissolveProg)));
                if (bodyA > 8) {
                    int br, bg, bb;
                    if (charProg < 0.35f) {
                        // Dark charcoal with hot glowing edge transition
                        float tHot = charProg / 0.35f;
                        br = Math.round(95 + tHot * 160);
                        bg = Math.round(42 + tHot * 68);
                        bb = Math.round(24 - tHot * 8);
                    } else {
                        // Cooling into deep black charred soot
                        float tChar = (charProg - 0.35f) / 0.65f;
                        br = Math.round(255 - tChar * 228);
                        bg = Math.round(110 - tChar * 88);
                        bb = Math.round(16 - tChar * 2);
                    }
                    drawStandingCharredBody3D(mat, consumers.getBuffer(RenderTypes.debugQuads()),
                            tx, groundY, tz, kb.bodyYaw, kb.bbHeight, kb.bbWidth,
                            1f - dissolveProg * 0.12f, br, bg, bb, bodyA);
                    // Subtle burning rim glow around the frozen torso (additive, no opaque plastic dome!)
                    float glowHeat = (1f - dissolveProg) * (0.4f + 0.6f * (float) Math.sin(charProg * Math.PI));
                    VertexConsumer flameVc = consumers.getBuffer(RenderTypes.eyes(TEX_VFX_EMBER));
                    for (int fi = 0; fi < 14; fi++) {
                        double ang = fi * 0.9 + postFrac * 4.2;
                        float fr = (0.18f + (fi % 3) * 0.14f) * kb.scale;
                        float fx = tx + (float) Math.cos(ang) * fr;
                        float fz = tz + (float) Math.sin(ang) * fr;
                        float fy = groundY + ((fi / 14.0f) * kb.bbHeight) + postFrac * 0.65f;
                        float fSz = (0.55f + (fi % 2) * 0.35f) * kb.scale;
                        drawBillboard(mat, flameVc, cam, fx, fy, fz, fSz, 255, 125 + (fi % 3) * 28, 30, Math.round(195 * glowHeat));
                    }
                }

                // Scorch mark & fading ember ring on the ground
                int ringA = Math.max(0, Math.round(190 * (1f - postFrac)));
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), tx, groundY + 0.02f, tz, (0.95f + postFrac * 0.85f) * kb.scale, 0f, 255, 110, 25, Math.round(ringA * 0.6f));
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, groundY + 0.025f, tz,
                        (0.45f + postFrac * 1.1f) * kb.scale, 0.024f * kb.scale, 32, 6, 0f, 0f, 255, 120, 25, ringA);

                // Drifting ash flakes (grey/charcoal) + glowing cooling embers (orange/gold -> red -> soot)
                float ashFade = Math.min(1f, postFrac / 0.14f) * (1f - Math.max(0f, (postFrac - 0.72f) / 0.28f));
                int ashCount = kb.shards.size();
                for (int si = 0; si < ashCount; si++) {
                    KillShard s = kb.shards.get(si);
                    boolean isEmber = (si % 3 == 0);
                    float life = Math.max(0f, Math.min(1f, (postFrac - (si % 7) * 0.025f) / 0.80f));
                    if (isEmber) {
                        int ea = Math.max(0, Math.round(235 * (1f - life * life)));
                        int er = 255;
                        int eg = Math.round(195 * (1f - life * 0.82f));
                        int eb = Math.round(70 * (1f - life * 0.90f));
                        drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_STAR)), cam, (float) s.x, (float) s.y, (float) s.z,
                                (0.11f - life * 0.045f) * kb.scale, er, eg, eb, ea);
                    } else {
                        int sa = Math.max(0, Math.round(205 * ashFade));
                        int tone = 42 + (si % 5) * 14;
                        float flakeSz = (0.048f + (si % 3) * 0.014f) * kb.scale;
                        drawOctahedron(mat, consumers.getBuffer(RenderTypes.debugQuads()),
                                (float) s.x, (float) s.y, (float) s.z, flakeSz, flakeSz * 0.45f,
                                tone, tone, tone + 4, sa);
                    }
                }
            } else if ("Заморозка".equals(mode)) {
                // Separate Freeze effect: frost climbs up the real body, then shatters into falling ice shards
                float groundY = ty - kb.bbHeight * 0.5f;
                float growT = Math.min(1f, postFrac / 0.45f);
                float shatterT = postFrac < 0.45f ? 0f : (postFrac - 0.45f) / 0.55f;
                if (shatterT < 0.12f) {
                    int iceA = Math.max(0, Math.round(210 * (1f - shatterT / 0.12f)));
                    drawStandingCharredBody3D(mat, consumers.getBuffer(RenderTypes.debugQuads()),
                            tx, groundY, tz, kb.bodyYaw, kb.bbHeight * growT, kb.bbWidth * 1.06f,
                            1.0f, 145, 220, 255, iceA);
                }
                int shardA = Math.max(0, Math.round(235 * (1f - shatterT)));
                if (postFrac >= 0.40f) {
                    for (KillShard s : kb.shards) {
                        drawOctahedron(mat, consumers.getBuffer(RenderTypes.debugQuads()),
                                (float) s.x, (float) s.y, (float) s.z, 0.075f * kb.scale, 0.11f * kb.scale,
                                185, 235, 255, shardA);
                    }
                }
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_SNOW)), tx, groundY + 0.02f, tz,
                        (0.65f + postFrac * 1.2f) * kb.scale, postFrac * 1.4f, 190, 238, 255, Math.round(200 * (1f - postFrac)));
            } else if ("Тюрьма".equals(mode)) {
                // Separate Ice Prison cube with beveled pillar edges
                float groundY = ty - kb.bbHeight * 0.5f;
                int iceA = Math.max(0, Math.round(200 * (1f - Math.max(0f, (postFrac - 0.72f) / 0.28f))));
                float sR = 0.68f * kb.scale;
                float sH = 1.98f * kb.scale;
                drawWireBox(mat, consumers.getBuffer(RenderTypes.debugQuads()),
                        new AABB(tx - sR, groundY, tz - sR, tx + sR, groundY + sH, tz + sR),
                        0.045f * kb.scale, 185, 235, 255, iceA);
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_RUNE)), tx, groundY + 0.02f, tz,
                        sR * 1.6f, postFrac * 0.6f, 125, 211, 252, Math.round(iceA * 0.8f));
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, groundY + 0.03f, tz, sR * 1.15f, 0.028f, 28, 6, 0f, 0f, 224, 242, 254, iceA);
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, groundY + sH, tz, sR * 1.12f, 0.028f, 28, 6, 0f, 0f, 224, 242, 254, iceA);
            } else if ("Душа".equals(mode)) {
                float riseY = ty + postFrac * 3.6f * kb.scale;
                int sA = Math.max(0, Math.round(235 * (1f - postFrac)));
                drawShadedSphere3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, riseY, tz, 0.34f * kb.scale * (1f - postFrac * 0.4f), 10, 14, 224, 242, 254, sA);
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, riseY - 0.2f, tz, 0.55f * kb.scale, 0.025f, 24, 6, 0.3f, now * 0.006f, r, g, b, sA);
            } else if ("Вихрь".equals(mode)) {
                int wA = Math.max(0, Math.round(220 * (1f - postFrac)));
                for (int i = 0; i < 4; i++) {
                    float ry = ty - 0.6f + (i * 0.55f + postFrac * 1.4f) * kb.scale;
                    float rr = (0.45f + i * 0.22f + postFrac * 0.6f) * kb.scale;
                    drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ry, tz, rr, 0.028f, 28, 6, 0.1f, now * 0.008f + i, 224, 242, 254, wA);
                }
            } else if ("Кристаллы".equals(mode) || "Распад".equals(mode) || "Лёд".equals(mode)) {
                int crystA = Math.max(0, Math.round(235 * (1f - postFrac)));
                float rise = Math.min(1f, postFrac * 2.5f);
                drawHexCrystal3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty - 0.85f, tz, 0.26f * kb.scale, 1.55f * kb.scale * rise, 0f, 0f, 220, 245, 255, crystA);
                for (int i = 0; i < 6; i++) {
                    double ang = i * (Math.PI / 3.0) + 0.3;
                    float cx = tx + (float) Math.cos(ang) * (0.48f + postFrac * 0.55f) * kb.scale;
                    float cz = tz + (float) Math.sin(ang) * (0.48f + postFrac * 0.55f) * kb.scale;
                    float h = (0.95f + (i % 2) * 0.45f) * kb.scale * rise;
                    drawHexCrystal3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), cx, ty - 0.85f, cz, 0.17f * kb.scale, h,
                            (float) Math.sin(ang) * 0.28f, (float) -Math.cos(ang) * 0.28f, r, g, b, crystA);
                }
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_SNOW)), tx, ty - 0.84f, tz, (0.7f + postFrac * 1.8f) * kb.scale, postFrac * 2f, 224, 242, 254, crystA);
            } else if ("Супернова".equals(mode)) {
                int novaA = Math.max(0, Math.round(240 * (1f - postFrac)));
                float coreR = (0.36f + (float) Math.sin(postFrac * Math.PI) * 0.36f) * kb.scale;
                drawShadedSphere3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty + 0.3f, tz, coreR, 10, 16, 255, 250, 240, novaA);
                drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), cam, tx, ty + 0.3f, tz, coreR * 5.2f, r, g, b, novaA);
                float rot = now * 0.006f;
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty + 0.3f, tz, (0.6f + postFrac * 2.2f) * kb.scale, 0.05f * kb.scale, 36, 8, 0.55f, rot, r, g, b, novaA);
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty + 0.3f, tz, (0.6f + postFrac * 2.2f) * kb.scale, 0.045f * kb.scale, 36, 8, -0.55f, -rot, 224, 242, 254, novaA);
            } else {
                // "Столб света" or "Шахед" 3D explosion
                int ringA = Math.max(0, Math.round(235 * (1f - postFrac)));
                drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty - 0.84f, tz, (0.35f + postFrac * 2.8f) * kb.scale,
                        0.08f * kb.scale * (1f - postFrac * 0.6f), 36, 8, 0f, 0f,
                        ("Шахед".equals(mode) || "Хашед".equals(mode)) ? 255 : r,
                        ("Шахед".equals(mode) || "Хашед".equals(mode)) ? 140 : g,
                        ("Шахед".equals(mode) || "Хашед".equals(mode)) ? 40 : b, ringA);
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_RUNE)), tx, ty - 0.84f, tz, (0.4f + postFrac * 2.9f) * kb.scale, postFrac * 3.2f, r, g, b, ringA);
                if (postFrac < 0.45f) {
                    float flashF = 1f - postFrac / 0.45f;
                    float expR = (0.35f + postFrac * 2.2f) * kb.scale;
                    drawShadedSphere3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty + 0.1f, tz, expR, 8, 12, 255, 165, 60, Math.round(190 * flashF));
                    drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), cam, tx, ty + 0.1f, tz, 3.0f * kb.scale * flashF, 255, 220, 180, Math.round(235 * flashF));
                }
                if (postFrac < 0.72f) {
                    float pilA = 160 * (1f - postFrac / 0.72f);
                    float pw = (0.34f * (1f - postFrac * 0.55f)) * kb.scale;
                    float ph = (5.2f + postFrac * 5.5f) * kb.scale;
                    drawCylinderTube3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), tx, ty - 0.85f, tz, tx, ty + ph, tz, pw, pw * 0.25f, 16, r, g, b, Math.round(pilA), false);
                }
            }

            if (!"Сингулярность".equals(mode) && !"Колени".equals(mode) && !"Сгорание".equals(mode) && !"Заморозка".equals(mode) && !"Тюрьма".equals(mode)) {
                int shardA = Math.max(0, Math.round(240 * (1f - postFrac * postFrac)));
                float sSize = 0.22f * kb.scale * (1f - postFrac * 0.45f);
                Identifier shardTex = "Кристаллы".equals(mode) ? TEX_SNOW : TEX_STAR;
                for (KillShard s : kb.shards) {
                    drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(shardTex)), cam, (float) s.x, (float) s.y, (float) s.z, sSize, r, g, b, shardA);
                    if (kb.trails) {
                        drawCylinderTube3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), (float) s.prevX, (float) s.prevY, (float) s.prevZ,
                                (float) s.x, (float) s.y, (float) s.z, 0.025f * kb.scale, 0.01f * kb.scale, 5, 240, 249, 255, shardA / 2, false);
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

    private static void renderJumpCircles(Matrix4f mat, MultiBufferSource consumers) {
        VisualModules.JumpCircles jc = ModuleManager.get().getModule(VisualModules.JumpCircles.class);
        if (jc == null || !jc.isEnabled()) return;

        long now = System.currentTimeMillis();
        float maxR = jc.radius.getValue().floatValue();
        float durMs = jc.duration.getValue().floatValue() * 1000f;
        float rotMul = jc.rotSpeed.getValue().floatValue();
        float glowMul = jc.glow.getValue().floatValue() / 100f;
        boolean showParticles = jc.particles.getValue();
        String style = jc.style.getValue();
        boolean doubled = "Двойное".equals(style);
        boolean pulse = "Пульс".equals(style);
        int col = jc.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

        Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();

        Iterator<JumpCircle> it = CIRCLES.iterator();
        while (it.hasNext()) {
            JumpCircle c = it.next();
            float age = (now - c.time) / durMs;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            // Smooth fade-in + easeOutExpo expansion
            float fadeIn = Math.min(1f, age / 0.12f);
            float fadeOut = 1f - age * age;
            float ease = age >= 1f ? 1f : 1f - (float) Math.pow(2.0, -7.0 * age);
            float rad = 0.20f + ease * maxR;
            int alpha = Math.round(240f * fadeIn * fadeOut);
            float cx = (float) c.x, cy = (float) c.y + 0.02f, cz = (float) c.z;

            Identifier tex = "Снег".equals(style) ? TEX_SNOW : TEX_RUNE;
            if (glowMul > 0.02f) {
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)),
                        cx, cy - 0.005f, cz, rad * 1.48f, 0f, r, g, b, Math.round(alpha * 0.72f * glowMul));
            }
            drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(tex)),
                    cx, cy + 0.002f, cz, rad * 1.12f, age * rotMul, r, g, b, alpha);

            if (doubled) {
                float liftY = cy + 0.06f + (float) Math.sin(age * Math.PI) * 0.18f;
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(tex)),
                        cx, liftY, cz, rad * 0.68f, -age * rotMul * 1.25f, 225, 245, 255, Math.round(alpha * 0.85f));
            } else if (pulse && age > 0.14f) {
                float echoAge = (age - 0.14f) / 0.86f;
                float echoEase = 1f - (float) Math.pow(2.0, -6.0 * echoAge);
                float echoRad = 0.18f + echoEase * maxR * 0.92f;
                int echoAlpha = Math.round(200f * (1f - echoAge * echoAge));
                drawGroundDecal(mat, consumers.getBuffer(RenderTypes.eyes(TEX_RUNE)),
                        cx, cy + 0.03f, cz, echoRad, -echoAge * rotMul * 0.9f, 215, 242, 255, echoAlpha);
            }

            if (showParticles) {
                VertexConsumer sparkVc = consumers.getBuffer(RenderTypes.eyes(TEX_SPARKLE));
                for (int i = 0; i < 10; i++) {
                    double ang = (Math.PI * 2.0 * i) / 10.0 + age * (0.9 + rotMul * 0.25);
                    float px = cx + (float) Math.cos(ang) * rad * 0.95f;
                    float pz = cz + (float) Math.sin(ang) * rad * 0.95f;
                    float py = cy + 0.04f + ease * 0.36f + (i % 3) * 0.06f;
                    drawBillboard(mat, sparkVc, cam, px, py, pz, 0.12f * (1f - age * 0.45f), 225, 245, 255, alpha);
                }
            }
        }
    }

    private static void renderTrails(Matrix4f mat, MultiBufferSource consumers, Camera cam) {
        VisualModules.Trails trails = ModuleManager.get().getModule(VisualModules.Trails.class);
        if (trails == null || !trails.isEnabled() || TRAIL.size() < 2) return;

        int col = trails.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        int col2 = trails.secondColor.getValue();
        int r2 = (col2 >> 16) & 0xFF, g2 = (col2 >> 8) & 0xFF, b2 = col2 & 0xFF;

        float height = trails.size.getValue().floatValue();
        int maxA = Math.round(trails.glow.getValue().floatValue() * 2.15f);
        String mode = trails.style.getValue();
        boolean drawRibbon = !"Частицы".equals(mode) && !"Снежинки".equals(mode);
        boolean drawParticles = !"Лента".equals(mode);
        boolean neon = "Неон".equals(mode);
        boolean snowMode = "Снежинки".equals(mode);
        double nowMs = System.currentTimeMillis() * 0.004;

        if (drawRibbon) {
            VertexConsumer vc = consumers.getBuffer(RenderTypes.debugQuads());
            for (int i = 0; i < TRAIL.size() - 1; i++) {
                float t1 = (float) i / TRAIL.size();
                float t2 = (float) (i + 1) / TRAIL.size();
                float s1 = t1 * t1 * (3f - 2f * t1);
                float s2 = t2 * t2 * (3f - 2f * t2);
                Vec3 p1 = TRAIL.get(i).pos;
                Vec3 p2 = TRAIL.get(i + 1).pos;
                int a1 = Math.round(maxA * s1);
                int a2 = Math.round(maxA * s2);
                vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a1);
                vc.addVertex(mat, (float) p1.x, (float) p1.y + height * s1, (float) p1.z).setColor(r2, g2, b2, a1);
                vc.addVertex(mat, (float) p2.x, (float) p2.y + height * s2, (float) p2.z).setColor(r2, g2, b2, a2);
                vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a2);

                if (neon) {
                    int na1 = Math.round(a1 * 0.35f);
                    int na2 = Math.round(a2 * 0.35f);
                    float pad1 = height * 0.25f * s1;
                    float pad2 = height * 0.25f * s2;
                    vc.addVertex(mat, (float) p1.x, (float) p1.y - pad1, (float) p1.z).setColor(r, g, b, 0);
                    vc.addVertex(mat, (float) p1.x, (float) p1.y + height * s1 + pad1, (float) p1.z).setColor(r2, g2, b2, na1);
                    vc.addVertex(mat, (float) p2.x, (float) p2.y + height * s2 + pad2, (float) p2.z).setColor(r2, g2, b2, na2);
                    vc.addVertex(mat, (float) p2.x, (float) p2.y - pad2, (float) p2.z).setColor(r, g, b, 0);
                }
            }
        }
        if (drawParticles) {
            VertexConsumer glowVc = consumers.getBuffer(RenderTypes.eyes(TEX_GLOW));
            for (int i = 0; i < TRAIL.size() - 1; i += 2) {
                float t1 = (float) i / TRAIL.size();
                float s1 = t1 * t1 * (3f - 2f * t1);
                Vec3 p1 = TRAIL.get(i).pos;
                int a1 = Math.round(maxA * s1);
                float ps = 0.16f * (0.35f + s1 * 0.85f);
                float offY = (float) Math.sin(i * 1.3 + nowMs) * 0.14f + height * 0.45f * s1;
                drawBillboard(mat, glowVc, cam, (float) p1.x, (float) p1.y + offY, (float) p1.z, ps * 1.65f, r, g, b, Math.min(200, a1));
            }
            Identifier pTex = snowMode ? TEX_SNOW : (neon ? TEX_SPARKLE : TEX_STAR);
            VertexConsumer starVc = consumers.getBuffer(RenderTypes.eyes(pTex));
            for (int i = 0; i < TRAIL.size() - 1; i += 2) {
                float t1 = (float) i / TRAIL.size();
                float s1 = t1 * t1 * (3f - 2f * t1);
                Vec3 p1 = TRAIL.get(i).pos;
                int a1 = Math.round(maxA * s1);
                float ps = (snowMode ? 0.20f : 0.16f) * (0.35f + s1 * 0.85f);
                float offY = (float) Math.sin(i * 1.3 + nowMs) * 0.14f + height * 0.45f * s1;
                drawBillboard(mat, starVc, cam, (float) p1.x, (float) p1.y + offY, (float) p1.z, ps, r2, g2, b2, Math.min(255, a1));
            }
        }
    }

    private static float targetEspAlpha = 0f;
    private static int targetEspLastId = -1;

    private static void renderTargetEsp(Matrix4f mat, MultiBufferSource consumers, Camera cam) {
        VisualModules.TargetEsp esp = ModuleManager.get().getModule(VisualModules.TargetEsp.class);
        if (esp == null || !esp.isEnabled()) {
            targetEspAlpha = 0f;
            targetEspLastId = -1;
            return;
        }
        LivingEntity target = getTargetEspTarget(esp.onlyOnAim.getValue());
        if (target == null) {
            target = getAimedLivingEntity(Minecraft.getInstance(), 12.0);
        }
        if (target == null) {
            targetEspAlpha = 0f;
            targetEspLastId = -1;
            return;
        }
        if (target.getId() != targetEspLastId) {
            targetEspLastId = target.getId();
            targetEspAlpha = 0.08f;
        }
        targetEspAlpha = Render2D.lerp(targetEspAlpha, 1f, 0.22f);

        double t = System.currentTimeMillis() * 0.003 * esp.speed.getValue();
        int col = esp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float hurtBoost = (esp.hurtFlash.getValue() && target.hurtTime > 0) ? (target.hurtTime / 10f) : 0f;
        if (hurtBoost > 0f) {
            r = Math.min(255, Math.round(r + (255 - r) * hurtBoost * 0.65f));
            g = Math.min(255, Math.round(g + (255 - g) * hurtBoost * 0.65f));
            b = Math.min(255, Math.round(b + (255 - b) * hurtBoost * 0.65f));
        }
        float scaleIn = 0.82f + 0.18f * targetEspAlpha + hurtBoost * 0.08f;
        float rad = target.getBbWidth() * 0.85f * esp.size.getValue().floatValue() * scaleIn;
        double tx = target.getX();
        double ty = target.getY();
        double tz = target.getZ();
        float h = target.getBbHeight();


        String mode = esp.style.getValue();
        float cy = (float) (ty + h * 0.52);
        Vec3 cPos = cam.position();
        double cdx = cPos.x - tx, cdy = cPos.y - cy, cdz = cPos.z - tz;
        double cdist = Math.sqrt(cdx * cdx + cdy * cdy + cdz * cdz);
        float pull = cdist > 0.05 ? Math.min(0.65f, (float) (cdist * 0.35)) : 0f;
        float bx = cdist > 0.05 ? (float) (tx + (cdx / cdist) * pull) : (float) tx;
        float by = cdist > 0.05 ? (float) (cy + (cdy / cdist) * pull) : cy;
        float bz = cdist > 0.05 ? (float) (tz + (cdz / cdist) * pull) : (float) tz;
        float markerSz = (0.62f + (float) Math.sin(t * 2.2) * 0.025f) * esp.size.getValue().floatValue() * scaleIn;
        int mainAlpha = Math.round(250 * targetEspAlpha);

        VertexConsumer vc = consumers.getBuffer(RenderTypes.debugQuads());
        Vector3fc camLeft = cam.leftVector();
        Vector3fc camUp = cam.upVector();
        float rxBase = -camLeft.x(), ryBase = -camLeft.y(), rzBase = -camLeft.z();
        float uxBase = camUp.x(), uyBase = camUp.y(), uzBase = camUp.z();

        if ("Кокон".equals(mode)) {
            float halfW = rad * 0.82f;
            float cocoonH = h * 1.03f;
            int iceA = Math.round(78 * targetEspAlpha);
            // Smooth translucent ice shell wrapping target + subtle rim rings
            drawCylinderTube3D(mat, vc, (float) tx, (float) ty, (float) tz, (float) tx, (float) (ty + cocoonH), (float) tz,
                    halfW, halfW * 0.92f, 16, r, g, b, iceA, false);
            drawCylinderTube3D(mat, vc, (float) tx, (float) (ty + 0.04f), (float) tz, (float) tx, (float) (ty + cocoonH * 0.97f), (float) tz,
                    halfW * 0.84f, halfW * 0.78f, 12, 224, 242, 254, Math.round(52 * targetEspAlpha), false);
            drawTorus3D(mat, vc, (float) tx, (float) (ty + 0.06f), (float) tz, halfW, 0.022f, 28, 6, 0f, 0f, 224, 242, 254, Math.round(210 * targetEspAlpha));
            drawTorus3D(mat, vc, (float) tx, (float) (ty + cocoonH), (float) tz, halfW * 0.92f, 0.022f, 28, 6, 0f, 0f, 224, 242, 254, Math.round(210 * targetEspAlpha));
            // Sparkles orbiting the ice cocoon
            for (int i = 0; i < 12; i++) {
                double ang = t * 1.3 + i * (Math.PI * 2.0 / 12.0);
                float sy = (float) (ty + ((i / 12.0 + t * 0.18) % 1.0) * cocoonH);
                float sx = (float) (tx + Math.cos(ang) * (halfW + 0.07f));
                float sz = (float) (tz + Math.sin(ang) * (halfW + 0.07f));
                drawOctahedron(mat, vc, sx, sy, sz, 0.032f, 0.055f, 240, 249, 255, Math.round(230 * targetEspAlpha));
            }
        } else if ("Ромб".equals(mode)) {
            float topY = (float) (ty + h + 0.52f + Math.sin(t * 2.6) * 0.08f);
            float ds = 0.24f * esp.size.getValue().floatValue();
            drawOctahedron(mat, vc, (float) tx, topY, (float) tz, ds, ds * 1.55f, r, g, b, Math.round(235 * targetEspAlpha));
            drawOctahedron(mat, vc, (float) tx, topY, (float) tz, ds * 0.65f, ds * 1.05f, 240, 249, 255, Math.round(245 * targetEspAlpha));
            drawTorus3D(mat, vc, (float) tx, topY, (float) tz, ds * 1.6f, 0.018f, 24, 6, (float) (t * 0.9), (float) (t * 1.2), 186, 230, 253, Math.round(180 * targetEspAlpha));
        } else if ("Уголки".equals(mode)) {
            float rot = (float) (t * 1.15);
            float cos = (float) Math.cos(rot), sin = (float) Math.sin(rot);
            float s = markerSz * 0.68f;
            float arm = s * 0.42f;
            float thick = s * 0.11f;
            for (int c = 0; c < 4; c++) {
                float sx = (c == 0 || c == 3) ? -s : s;
                float sy = (c < 2) ? s : -s;
                float dx = -Math.signum(sx) * arm;
                float dy = -Math.signum(sy) * arm;
                // Outer glow + bright core for horizontal & vertical bracket arms
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx + dx, sy, thick * 2.1f, r, g, b, Math.round(90 * targetEspAlpha));
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx, sy + dy, thick * 2.1f, r, g, b, Math.round(90 * targetEspAlpha));
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx + dx, sy, thick, 255, 255, 255, mainAlpha);
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx, sy + dy, thick, 255, 255, 255, mainAlpha);
            }
            // Inner cyan crosshair
            float cr = s * 0.34f;
            float ct = s * 0.045f;
            drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, -sin * 0.3f, -cr, 0f, cr, 0f, ct, 125, 211, 252, mainAlpha);
            drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, -sin * 0.3f, 0f, -cr, 0f, cr, ct, 125, 211, 252, mainAlpha);
        } else if ("Острые уголки".equals(mode)) {
            float rot = (float) (t * 1.35);
            float cos = (float) Math.cos(rot), sin = (float) Math.sin(rot);
            float s = markerSz * 0.64f;
            float arm = s * 0.48f;
            float thick = s * 0.095f;
            for (int c = 0; c < 4; c++) {
                float sx = (c == 0 || c == 3) ? -s : s;
                float sy = (c < 2) ? s : -s;
                float dx = -Math.signum(sx) * arm;
                float dy = -Math.signum(sy) * arm;
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx + dx, sy - Math.signum(sy) * arm * 0.22f, thick * 2.0f, r, g, b, Math.round(95 * targetEspAlpha));
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx - Math.signum(sx) * arm * 0.22f, sy + dy, thick * 2.0f, r, g, b, Math.round(95 * targetEspAlpha));
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx + dx, sy - Math.signum(sy) * arm * 0.22f, thick, 255, 255, 255, mainAlpha);
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, sx, sy, sx - Math.signum(sx) * arm * 0.22f, sy + dy, thick, 255, 255, 255, mainAlpha);
            }
        } else if ("Сюрикен".equals(mode)) {
            float rot = (float) (t * 1.55);
            float s = markerSz * 0.68f;
            float thick = s * 0.115f;
            for (int c = 0; c < 4; c++) {
                float baseAng = rot + (float) (c * Math.PI * 0.5);
                float cos = (float) Math.cos(baseAng), sin = (float) Math.sin(baseAng);
                // Curved boomerang blade: tip at (0, s), outer wing at (s*0.55, s*0.38), inner tail at (s*0.28, -s*0.05)
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, -s * 0.35f, s * 0.52f, s * 0.18f, s * 0.85f, thick * 2.0f, r, g, b, Math.round(105 * targetEspAlpha));
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, s * 0.18f, s * 0.85f, s * 0.58f, s * 0.18f, thick * 2.0f, r, g, b, Math.round(105 * targetEspAlpha));
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, -s * 0.35f, s * 0.52f, s * 0.18f, s * 0.85f, thick, 255, 255, 255, mainAlpha);
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, cos, sin, s * 0.18f, s * 0.85f, s * 0.58f, s * 0.18f, thick, 255, 255, 255, mainAlpha);
            }
        } else if ("Кольцо".equals(mode)) {
            float scanFrac = (float) (Math.sin(t * 1.7) * 0.5 + 0.5);
            float ringY = (float) (ty + 0.12 + scanFrac * (h - 0.18));
            float ringR = rad * 1.08f;
            int rA = Math.round(235 * targetEspAlpha);
            drawTorus3D(mat, vc, (float) tx, ringY, (float) tz, ringR, 0.030f, 36, 6, 0f, 0f, r, g, b, rA);
            drawTorus3D(mat, vc, (float) tx, ringY, (float) tz, ringR, 0.016f, 36, 6, 0f, 0f, 240, 249, 255, rA);
            // Soft trailing skirt
            int segs = 28;
            float trailH = 0.34f;
            float dir = Math.cos(t * 1.7) >= 0 ? -trailH : trailH;
            for (int i = 0; i < segs; i++) {
                double a1 = (Math.PI * 2.0 * i) / segs;
                double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
                float x1 = (float) (tx + Math.cos(a1) * ringR);
                float z1 = (float) (tz + Math.sin(a1) * ringR);
                float x2 = (float) (tx + Math.cos(a2) * ringR);
                float z2 = (float) (tz + Math.sin(a2) * ringR);
                vc.addVertex(mat, x1, ringY, z1).setColor(r, g, b, Math.round(115 * targetEspAlpha));
                vc.addVertex(mat, x2, ringY, z2).setColor(r, g, b, Math.round(115 * targetEspAlpha));
                vc.addVertex(mat, x2, ringY + dir, z2).setColor(r, g, b, 0);
                vc.addVertex(mat, x1, ringY + dir, z1).setColor(r, g, b, 0);
            }
            // 3 orbiting lights
            for (int k = 0; k < 3; k++) {
                double la = t * 2.8 + k * (Math.PI * 2.0 / 3.0);
                float lx = (float) (tx + Math.cos(la) * ringR);
                float lz = (float) (tz + Math.sin(la) * ringR);
                drawOctahedron(mat, vc, lx, ringY, lz, 0.075f, 0.11f, 255, 255, 255, rA);
            }
        } else if ("Кольцо_old".equals(mode)) {
            float rot = (float) (t * 0.65);
            float outerR = markerSz * 0.72f;
            float innerR = markerSz * 0.54f;
            int segs = 36;
            for (int i = 0; i < segs; i++) {
                double a1 = rot + (Math.PI * 2.0 * i) / segs;
                double a2 = rot + (Math.PI * 2.0 * (i + 1)) / segs;
                float x1 = (float) Math.cos(a1), y1 = (float) Math.sin(a1);
                float x2 = (float) Math.cos(a2), y2 = (float) Math.sin(a2);
                // Thin outer ring
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, 1f, 0f, x1 * outerR, y1 * outerR, x2 * outerR, y2 * outerR, outerR * 0.03f, 186, 230, 253, Math.round(180 * targetEspAlpha));
                // 4 bright arc segments
                if ((i % 9) < 5) {
                    drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, 1f, 0f, x1 * innerR, y1 * innerR, x2 * innerR, y2 * innerR, innerR * 0.13f, r, g, b, Math.round(110 * targetEspAlpha));
                    drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, 1f, 0f, x1 * innerR, y1 * innerR, x2 * innerR, y2 * innerR, innerR * 0.065f, 255, 255, 255, mainAlpha);
                }
            }
            // Inner dots
            int dots = 16;
            float dotR = markerSz * 0.40f;
            for (int i = 0; i < dots; i++) {
                double a = -rot * 0.5 + (Math.PI * 2.0 * i) / dots;
                float dx = (float) Math.cos(a) * dotR;
                float dy = (float) Math.sin(a) * dotR;
                drawCamLine(mat, vc, bx, by, bz, rxBase, ryBase, rzBase, uxBase, uyBase, uzBase, 1f, 0f, dx - 0.012f, dy, dx + 0.012f, dy, 0.024f, 224, 242, 254, mainAlpha);
            }
        } else if ("Аура".equals(mode)) {
            float auraR = rad * 1.06f;
            float baseY = (float) (ty + 0.06);
            float topY = (float) (ty + h * 0.72);
            int segs = 36;
            for (int i = 0; i < segs; i++) {
                double a1 = (Math.PI * 2.0 * i) / segs;
                double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
                float x1 = (float) (tx + Math.cos(a1) * auraR);
                float z1 = (float) (tz + Math.sin(a1) * auraR);
                float x2 = (float) (tx + Math.cos(a2) * auraR);
                float z2 = (float) (tz + Math.sin(a2) * auraR);
                int aBot = Math.round(155 * targetEspAlpha);
                vc.addVertex(mat, x1, baseY, z1).setColor(r, g, b, aBot);
                vc.addVertex(mat, x2, baseY, z2).setColor(r, g, b, aBot);
                vc.addVertex(mat, x2, topY, z2).setColor(r, g, b, 0);
                vc.addVertex(mat, x1, topY, z1).setColor(r, g, b, 0);
            }
            drawTorus3D(mat, vc, (float) tx, baseY, (float) tz, auraR, 0.022f, 36, 6, 0f, 0f, 235, 248, 255, Math.round(230 * targetEspAlpha));
        } else if ("Кристаллы".equals(mode)) {
            int count = 10;
            for (int i = 0; i < count; i++) {
                double phase = (Math.PI * 2.0 * i) / count;
                double ang = t * 1.25 + phase;
                float cr = rad * (1.05f + 0.14f * (float) Math.sin(t * 2.0 + i));
                float px = (float) (tx + Math.cos(ang) * cr);
                float pz = (float) (tz + Math.sin(ang) * cr);
                float py = (float) (ty + h * (0.14 + 0.74 * ((i + 0.5) / count) + 0.08 * Math.sin(t * 2.5 + phase)));
                int crCol = (i % 2 == 0) ? 255 : r;
                int cgCol = (i % 2 == 0) ? 248 : g;
                int cbCol = (i % 2 == 0) ? 210 : b;
                drawOctahedron(mat, vc, px, py, pz, 0.075f * esp.size.getValue().floatValue(), 0.125f * esp.size.getValue().floatValue(), crCol, cgCol, cbCol, Math.round(240 * targetEspAlpha));
            }
        } else if ("Нимб".equals(mode)) {
            float scanY = (float) (ty + h * (0.35 + 0.35 * (Math.sin(t * 1.8) * 0.5 + 0.5)));
            drawTorus3D(mat, vc, (float) tx, scanY, (float) tz, rad * 1.10f, 0.038f, 40, 8, 0f, 0f, 240, 249, 255, Math.round(240 * targetEspAlpha));
            drawTorus3D(mat, vc, (float) tx, scanY, (float) tz, rad * 1.15f, 0.068f, 36, 6, 0f, 0f, r, g, b, Math.round(90 * targetEspAlpha));
        } else if ("Круг у ног".equals(mode)) {
            float feetY = (float) (ty + 0.04);
            drawTorus3D(mat, vc, (float) tx, feetY, (float) tz, rad * 1.12f, 0.034f, 40, 8, 0f, 0f, 245, 252, 255, Math.round(240 * targetEspAlpha));
            drawTorus3D(mat, vc, (float) tx, feetY, (float) tz, rad * 1.18f, 0.070f, 36, 6, 0f, 0f, r, g, b, Math.round(95 * targetEspAlpha));
        } else if ("Цепи".equals(mode)) {
            int links = 14;
            for (int chain = 0; chain < 2; chain++) {
                float tilt = chain == 0 ? 0.42f : -0.42f;
                double dir = chain == 0 ? 1.0 : -1.15;
                float chainR = rad * 1.12f;
                for (int i = 0; i < links; i++) {
                    double ang = t * 1.1 * dir + (Math.PI * 2.0 * i) / links;
                    float lx = (float) (tx + Math.cos(ang) * chainR);
                    float lz = (float) (tz + Math.sin(ang) * chainR);
                    float ly = cy + (float) (Math.sin(ang) * chainR * Math.sin(tilt));
                    float linkTilt = (i % 2 == 0) ? 0.15f : 1.35f;
                    int cr = (i % 2 == 0) ? r : 225;
                    int cg = (i % 2 == 0) ? g : 245;
                    int cb = (i % 2 == 0) ? b : 255;
                    drawTorus3D(mat, vc, lx, ly, lz, 0.088f, 0.020f, 10, 5, linkTilt, (float) ang, cr, cg, cb, Math.round(235 * targetEspAlpha));
                }
            }
        } else {
            // Призраки (Pulse Visuals style: 3 smooth luminous swirling comet ribbon trails)
            int ghosts = 3;
            int trailSteps = 26;
            float sizeMul = esp.size.getValue().floatValue();
            Vec3 camPos = cam.position();

            // Pass 1: Continuous tapered additive comet ribbon trails
            VertexConsumer ribVc = consumers.getBuffer(RenderTypes.eyes(TEX_GLOW));
            for (int gIdx = 0; gIdx < ghosts; gIdx++) {
                double phase = (Math.PI * 2.0 * gIdx) / ghosts;
                float prevX = 0f, prevY = 0f, prevZ = 0f;
                float prevNx = 0f, prevNy = 0f, prevNz = 0f;
                float prevFrac = 0f;
                for (int step = trailSteps; step >= 0; step--) {
                    double ts = t - step * 0.048;
                    double ang = ts * 1.95 + phase;
                    double swirlR = rad * (0.94 + 0.14 * Math.sin(ts * 2.6 + phase * 1.3));
                    float gx = (float) (tx + Math.cos(ang) * swirlR);
                    float gz = (float) (tz + Math.sin(ang) * swirlR);
                    float gy = (float) (ty + h * (0.18 + 0.68 * (Math.sin(ts * 1.65 + phase * 1.15) * 0.5 + 0.5)));

                    // Tangent direction along orbit
                    double dtAng = ts * 1.95 + phase + 0.04;
                    float txv = (float) (tx + Math.cos(dtAng) * swirlR) - gx;
                    float tzv = (float) (tz + Math.sin(dtAng) * swirlR) - gz;
                    float tyv = (float) (ty + h * (0.18 + 0.68 * (Math.sin((ts + 0.02) * 1.65 + phase * 1.15) * 0.5 + 0.5))) - gy;

                    // View vector for camera-facing ribbon width
                    float vx = (float) (camPos.x - gx);
                    float vy = (float) (camPos.y - gy);
                    float vz = (float) (camPos.z - gz);
                    float nx = tyv * vz - tzv * vy;
                    float ny = tzv * vx - txv * vz;
                    float nz = txv * vy - tyv * vx;
                    float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (nLen > 1e-5f) { nx /= nLen; ny /= nLen; nz /= nLen; }

                    float frac = 1f - (float) step / trailSteps;
                    float halfW = (0.018f + 0.135f * frac * frac) * sizeMul;
                    float curNx = nx * halfW, curNy = ny * halfW, curNz = nz * halfW;

                    if (step < trailSteps) {
                        int a0 = Math.round(215 * prevFrac * prevFrac * targetEspAlpha);
                        int a1 = Math.round(215 * frac * frac * targetEspAlpha);
                        int r0 = Math.round(r + (245 - r) * prevFrac * 0.65f);
                        int g0 = Math.round(g + (252 - g) * prevFrac * 0.65f);
                        int b0 = Math.round(b + (255 - b) * prevFrac * 0.65f);
                        int r1 = Math.round(r + (245 - r) * frac * 0.65f);
                        int g1 = Math.round(g + (252 - g) * frac * 0.65f);
                        int b1 = Math.round(b + (255 - b) * frac * 0.65f);
                        // Ribbon quad (using bright middle band of TEX_GLOW for silky soft edges)
                        ribVc.addVertex(mat, prevX - prevNx, prevY - prevNy, prevZ - prevNz).setColor(r0, g0, b0, a0).setUv(0.08f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
                        ribVc.addVertex(mat, prevX + prevNx, prevY + prevNy, prevZ + prevNz).setColor(r0, g0, b0, a0).setUv(0.92f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
                        ribVc.addVertex(mat, gx + curNx, gy + curNy, gz + curNz).setColor(r1, g1, b1, a1).setUv(0.92f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
                        ribVc.addVertex(mat, gx - curNx, gy - curNy, gz - curNz).setColor(r1, g1, b1, a1).setUv(0.08f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
                    }
                    prevX = gx; prevY = gy; prevZ = gz;
                    prevNx = curNx; prevNy = curNy; prevNz = curNz;
                    prevFrac = frac;
                }
            }

            // Pass 2: Soft glowing comet head halos + inner trail beads
            VertexConsumer haloVc = consumers.getBuffer(RenderTypes.eyes(TEX_GLOW));
            for (int gIdx = 0; gIdx < ghosts; gIdx++) {
                double phase = (Math.PI * 2.0 * gIdx) / ghosts;
                for (int step = 0; step <= 10; step++) {
                    double ts = t - step * 0.065;
                    double ang = ts * 1.95 + phase;
                    double swirlR = rad * (0.94 + 0.14 * Math.sin(ts * 2.6 + phase * 1.3));
                    float gx = (float) (tx + Math.cos(ang) * swirlR);
                    float gz = (float) (tz + Math.sin(ang) * swirlR);
                    float gy = (float) (ty + h * (0.18 + 0.68 * (Math.sin(ts * 1.65 + phase * 1.15) * 0.5 + 0.5)));
                    float frac = 1f - step / 11f;
                    float glowS = (0.09f + 0.23f * frac * frac) * sizeMul;
                    int a = Math.round(210 * frac * frac * targetEspAlpha);
                    drawBillboard(mat, haloVc, cam, gx, gy, gz, glowS,
                            step == 0 ? 245 : r, step == 0 ? 252 : g, step == 0 ? 255 : b, a);
                }
            }

            // Pass 3: Crisp luminous star core at each comet head
            VertexConsumer headVc = consumers.getBuffer(RenderTypes.eyes(TEX_STAR));
            for (int gIdx = 0; gIdx < ghosts; gIdx++) {
                double phase = (Math.PI * 2.0 * gIdx) / ghosts;
                double ang = t * 1.95 + phase;
                double swirlR = rad * (0.94 + 0.14 * Math.sin(t * 2.6 + phase * 1.3));
                float gx = (float) (tx + Math.cos(ang) * swirlR);
                float gz = (float) (tz + Math.sin(ang) * swirlR);
                float gy = (float) (ty + h * (0.18 + 0.68 * (Math.sin(t * 1.65 + phase * 1.15) * 0.5 + 0.5)));
                drawRotatedBillboard(mat, headVc, cam, gx, gy, gz, 0.22f * sizeMul, (float) (t * 2.2 + phase), 255, 255, 255, Math.round(240 * targetEspAlpha));
            }
        }
    }

    private static void drawCamLine(Matrix4f mat, VertexConsumer vc,
                                    float bx, float by, float bz,
                                    float rx, float ry, float rz,
                                    float ux, float uy, float uz,
                                    float cos, float sin,
                                    float x1, float y1, float x2, float y2, float thickness,
                                    int r, int g, int b, int a) {
        if (a <= 2) return;
        float rx1 = x1 * cos - y1 * sin, ry1 = x1 * sin + y1 * cos;
        float rx2 = x2 * cos - y2 * sin, ry2 = x2 * sin + y2 * cos;
        float dx = rx2 - rx1, dy = ry2 - ry1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float px = (-dy / len) * thickness * 0.5f;
        float py = (dx / len) * thickness * 0.5f;

        float ax = bx + (rx1 - px) * rx + (ry1 - py) * ux;
        float ay = by + (rx1 - px) * ry + (ry1 - py) * uy;
        float az = bz + (rx1 - px) * rz + (ry1 - py) * uz;

        float bx2 = bx + (rx1 + px) * rx + (ry1 + py) * ux;
        float by2 = by + (rx1 + px) * ry + (ry1 + py) * uy;
        float bz2 = bz + (rx1 + px) * rz + (ry1 + py) * uz;

        float cx2 = bx + (rx2 + px) * rx + (ry2 + py) * ux;
        float cy2 = by + (rx2 + px) * ry + (ry2 + py) * uy;
        float cz2 = bz + (rx2 + px) * rz + (ry2 + py) * uz;

        float dx2 = bx + (rx2 - px) * rx + (ry2 - py) * ux;
        float dy2 = by + (rx2 - px) * ry + (ry2 - py) * uy;
        float dz2 = bz + (rx2 - px) * rz + (ry2 - py) * uz;

        vc.addVertex(mat, ax, ay, az).setColor(r, g, b, a);
        vc.addVertex(mat, bx2, by2, bz2).setColor(r, g, b, a);
        vc.addVertex(mat, cx2, cy2, cz2).setColor(r, g, b, a);
        vc.addVertex(mat, dx2, dy2, dz2).setColor(r, g, b, a);
    }

    private static void renderChinaHat(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.ChinaHat hat = ModuleManager.get().getModule(VisualModules.ChinaHat.class);
        if (hat == null || !hat.isEnabled() || mc.options.getCameraType().isFirstPerson()) return;

        int col = hat.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        int top = hat.topColor.getValue();
        int tr = (top >> 16) & 0xFF, tg = (top >> 8) & 0xFF, tb = top & 0xFF;
        int alpha = Math.round(hat.opacity.getValue().floatValue() * 2.25f);
        boolean wave = hat.wave.getValue();
        double timePhase = System.currentTimeMillis() * 0.0028;

        float cx = (float) mc.player.getX();
        float cy = (float) (mc.player.getY() + mc.player.getBbHeight() + 0.06);
        float cz = (float) mc.player.getZ();
        float rad = hat.radius.getValue().floatValue();
        float tipY = cy + rad * 0.52f;

        int segs = 40;
        for (int i = 0; i < segs; i++) {
            double a1 = (Math.PI * 2.0 * i) / segs;
            double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
            float x1 = cx + (float) Math.cos(a1) * rad, z1 = cz + (float) Math.sin(a1) * rad;
            float x2 = cx + (float) Math.cos(a2) * rad, z2 = cz + (float) Math.sin(a2) * rad;
            float nx = (float) Math.cos((a1 + a2) * 0.5) * 0.7f;
            float nz = (float) Math.sin((a1 + a2) * 0.5) * 0.7f;
            int sc = shadeColorPacked(r, g, b, nx, 0.7f, nz);
            int sr = (sc >> 16) & 0xFF, sg = (sc >> 8) & 0xFF, sb = sc & 0xFF;
            if (wave) {
                float w = 0.5f + 0.5f * (float) Math.sin(a1 * 2.0 + timePhase);
                sr = Math.round(sr + (tr - sr) * w * 0.42f);
                sg = Math.round(sg + (tg - sg) * w * 0.42f);
                sb = Math.round(sb + (tb - sb) * w * 0.42f);
            }

            // Outer cone
            vc.addVertex(mat, cx, tipY, cz).setColor(tr, tg, tb, alpha);
            vc.addVertex(mat, x1, cy, z1).setColor(sr, sg, sb, alpha);
            vc.addVertex(mat, x2, cy, z2).setColor(sr, sg, sb, alpha);
            vc.addVertex(mat, cx, tipY, cz).setColor(tr, tg, tb, alpha);

            // Inner underside cone
            vc.addVertex(mat, cx, tipY - 0.015f, cz).setColor(sr >> 1, sg >> 1, sb >> 1, alpha);
            vc.addVertex(mat, x2, cy, z2).setColor(sr >> 1, sg >> 1, sb >> 1, alpha);
            vc.addVertex(mat, x1, cy, z1).setColor(sr >> 1, sg >> 1, sb >> 1, alpha);
            vc.addVertex(mat, cx, tipY - 0.015f, cz).setColor(sr >> 1, sg >> 1, sb >> 1, alpha);
        }
        drawTorus3D(mat, vc, cx, cy, cz, rad, 0.020f, 40, 6, 0f, 0f, tr, tg, tb, Math.min(255, alpha + 35));
    }

    private static void renderNimb(Matrix4f mat, MultiBufferSource consumers, Camera cam, Minecraft mc) {
        VisualModules.Nimb nimb = ModuleManager.get().getModule(VisualModules.Nimb.class);
        if (nimb == null || !nimb.isEnabled() || mc.options.getCameraType().isFirstPerson()) return;

        int col = nimb.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float rad = nimb.radius.getValue().floatValue();
        double t = System.currentTimeMillis() * 0.004;
        float bob = (float) Math.sin(t) * 0.03f;

        float cx = (float) mc.player.getX();
        float cy = (float) (mc.player.getY() + mc.player.getBbHeight() + 0.26 + bob);
        float cz = (float) mc.player.getZ();

        VertexConsumer vc = consumers.getBuffer(RenderTypes.debugQuads());
        drawTorus3D(mat, vc, cx, cy, cz, rad, 0.032f, 40, 10, 0f, (float) t, r, g, b, 240);
        drawTorus3D(mat, vc, cx, cy + 0.015f, cz, rad * 0.72f, 0.018f, 32, 6, 0.14f, (float) -t * 1.3f, 235, 248, 255, 200);
        for (int i = 0; i < 4; i++) {
            double ang = t * 0.9 + i * (Math.PI * 0.5);
            float sx = cx + (float) Math.cos(ang) * (rad + 0.05f);
            float sz = cz + (float) Math.sin(ang) * (rad + 0.05f);
            drawOctahedron(mat, vc, sx, cy + 0.01f, sz, 0.032f, 0.055f, 240, 249, 255, 235);
        }

        VertexConsumer sparkVc = consumers.getBuffer(RenderTypes.eyes(TEX_SPARKLE));
        for (int i = 0; i < 4; i++) {
            double ang = t * 0.9 + i * (Math.PI * 0.5);
            float sx = cx + (float) Math.cos(ang) * (rad + 0.05f);
            float sz = cz + (float) Math.sin(ang) * (rad + 0.05f);
            drawBillboard(mat, sparkVc, cam, sx, cy + 0.01f, sz, 0.14f, 255, 255, 255, 225);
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
        double flap = Math.sin(System.currentTimeMillis() * 0.0045 * flapSpd);

        double baseX = mc.player.getX() - sinY * 0.16;
        double baseY = mc.player.getY() + mc.player.getBbHeight() * 0.70;
        double baseZ = mc.player.getZ() + cosY * 0.16;

        boolean isSpider = "Паук".equals(style);
        boolean isDragon = "Дракон".equals(style);
        int archSegs = 8;
        int feathers = isSpider ? 6 : 14;

        for (int side = -1; side <= 1; side += 2) {
            // Smooth quadratic Bezier wing arch: shoulder -> high wrist -> swept-back tip
            double p0x = side * 0.05 * sc, p0y = 0.04 * sc, p0z = 0.0;
            double p1x = side * 0.46 * sc, p1y = (0.44 + flap * 0.14) * sc, p1z = -(0.22 + Math.abs(flap) * 0.08) * sc;
            double p2x = side * 1.12 * sc, p2y = (0.56 + flap * 0.28) * sc, p2z = -(0.54 + Math.abs(flap) * 0.16) * sc;

            // Curved 3D wing bone
            double prevX = p0x, prevY = p0y, prevZ = p0z;
            for (int s = 1; s <= archSegs; s++) {
                double t = (double) s / archSegs;
                double omt = 1.0 - t;
                double ax = omt * omt * p0x + 2 * omt * t * p1x + t * t * p2x;
                double ay = omt * omt * p0y + 2 * omt * t * p1y + t * t * p2y;
                double az = omt * omt * p0z + 2 * omt * t * p1z + t * t * p2z;
                float wx1 = (float) (baseX + prevX * cosY - prevZ * sinY), wy1 = (float) (baseY + prevY), wz1 = (float) (baseZ + prevX * sinY + prevZ * cosY);
                float wx2 = (float) (baseX + ax * cosY - az * sinY), wy2 = (float) (baseY + ay), wz2 = (float) (baseZ + ax * sinY + az * cosY);
                float r1 = (float) ((0.044 - (t - 1.0 / archSegs) * 0.026) * sc);
                float r2 = (float) ((0.044 - t * 0.026) * sc);
                drawCylinderTube3D(mat, vc, wx1, wy1, wz1, wx2, wy2, wz2, r1, r2, 8, 240, 248, 255, 240, true);
                prevX = ax; prevY = ay; prevZ = az;
            }

            // Layered 3D feathers fanning outward & swept back
            for (int f = 0; f < feathers; f++) {
                double frac = (double) f / Math.max(1, feathers - 1);
                double omt = 1.0 - frac;
                double ax = omt * omt * p0x + 2 * omt * frac * p1x + frac * frac * p2x;
                double ay = omt * omt * p0y + 2 * omt * frac * p1y + frac * frac * p2y;
                double az = omt * omt * p0z + 2 * omt * frac * p1z + frac * frac * p2z;

                double fLen = (isDragon ? (0.58 + Math.sin(frac * 2.6) * 0.38)
                        : (isSpider ? (0.52 + frac * 0.35) : (0.52 + Math.sin(frac * Math.PI * 0.85) * 0.44))) * sc;
                // Fan outward & sweep backward like real avian flight feathers
                double outSpread = (0.14 + frac * 0.48) * fLen;
                double drop = (0.72 - frac * 0.24) * fLen;
                double sweepBack = (0.20 + frac * 0.26) * sc;
                double fx = ax + side * outSpread;
                double fy = ay - drop;
                double fz = az - sweepBack;
                double thick = ("Сияние".equals(style) ? 0.072 : 0.062) * (1.0 - frac * 0.28) * sc;

                int cr = Math.round(235 + (r - 235) * (float) frac);
                int cg = Math.round(245 + (g - 245) * (float) frac);
                int cb = Math.round(255 + (b - 255) * (float) frac);
                // Tier 1: Primary 3D diamond-profile flight feather
                drawTexturedFeather3D(mat, consumers.getBuffer(RenderTypes.eyes(TEX_VFX_FEATHER)), baseX, baseY, baseZ, cosY, sinY, ax, ay, az, fx, fy, fz, thick * 1.45, cr, cg, cb, Math.round(235 - (float) frac * 22));

                // Tier 2: Secondary covert feather layer for lush 3D volume
                if (!isSpider && f < feathers - 2) {
                    drawTexturedFeather3D(mat, consumers.getBuffer(RenderTypes.eyes(TEX_VFX_FEATHER)), baseX, baseY, baseZ, cosY, sinY,
                            ax, ay + 0.01 * sc, az - 0.025 * sc,
                            ax + (fx - ax) * 0.58, ay + (fy - ay) * 0.56, az + (fz - az) * 0.58 - 0.03 * sc,
                            thick * 0.92, 245, 250, 255, 238);
                }
                // Tier 3: Shoulder tertials
                if (!isSpider && f < 5) {
                    drawTexturedFeather3D(mat, consumers.getBuffer(RenderTypes.eyes(TEX_VFX_FEATHER)), baseX, baseY, baseZ, cosY, sinY,
                            ax, ay + 0.015 * sc, az - 0.045 * sc,
                            ax + (fx - ax) * 0.34, ay + (fy - ay) * 0.32, az + (fz - az) * 0.34 - 0.05 * sc,
                            thick * 0.85, r, g, b, 225);
                }
            }
        }
    }

    private static void renderCosmetics(Matrix4f mat, MultiBufferSource consumers, Camera cam, Minecraft mc) {
        if (mc.options.getCameraType().isFirstPerson()) return;
        double yawRad = Math.toRadians(-mc.player.getYRot());
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);

        // Backpacks: 3D Dual-Crystal Jet/Wing-Pack
        VisualModules.Backpacks bp = ModuleManager.get().getModule(VisualModules.Backpacks.class);
        if (bp != null && bp.isEnabled()) {
            int col = bp.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            float bx = (float) (mc.player.getX() - sinY * 0.26);
            float by = (float) (mc.player.getY() + mc.player.getBbHeight() * 0.56);
            float bz = (float) (mc.player.getZ() + cosY * 0.26);
            drawHexCrystal3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), bx, by - 0.18f, bz, 0.14f, 0.40f, 0f, 0f, 225, 242, 255, 230);
            for (int s = -1; s <= 1; s += 2) {
                float sx = bx + (float) cosY * s * 0.17f;
                float sz = bz + (float) sinY * s * 0.17f;
                drawHexCrystal3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), sx, by - 0.14f, sz, 0.09f, 0.32f, (float) -sinY * 0.25f, (float) cosY * s * 0.35f, r, g, b, 220);
            }
            drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), cam, bx, by, bz, 0.46f, r, g, b, 130);
        }

        // Pets: 3D Rotating Hexagonal Crystal + Orbital Torus
        VisualModules.Pets pets = ModuleManager.get().getModule(VisualModules.Pets.class);
        if (pets != null && pets.isEnabled()) {
            int col = pets.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            double t = System.currentTimeMillis() * 0.0022 * pets.speed.getValue();
            float px = (float) (mc.player.getX() + Math.cos(t) * 1.15);
            float py = (float) (mc.player.getY() + 1.35 + Math.sin(t * 2.0) * 0.18);
            float pz = (float) (mc.player.getZ() + Math.sin(t) * 1.15);
            drawOctahedron(mat, consumers.getBuffer(RenderTypes.debugQuads()), px, py, pz, 0.13f, 0.22f, r, g, b, 240);
            drawTorus3D(mat, consumers.getBuffer(RenderTypes.debugQuads()), px, py, pz, 0.24f, 0.022f, 24, 6, 0.55f, (float) t * 2.2f, 240, 249, 255, 210);
            drawBillboard(mat, consumers.getBuffer(RenderTypes.eyes(TEX_GLOW)), cam, px, py, pz, 0.44f, r, g, b, 155);
        }

        // Capes: 3D Double-Sided Volumetric Waving Cloth
        VisualModules.Capes capes = ModuleManager.get().getModule(VisualModules.Capes.class);
        if (capes != null && capes.isEnabled()) {
            int col = capes.color.getValue();
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
            double nowT = System.currentTimeMillis() * 0.005;
            float topY = (float) (mc.player.getY() + mc.player.getBbHeight() * 0.78);
            float botY = (float) (mc.player.getY() + 0.24);
            float hw = 0.26f;
            float thick = 0.018f;
            VertexConsumer vc = consumers.getBuffer(RenderTypes.debugQuads());
            int segs = 10;
            for (int i = 0; i < segs; i++) {
                float f1 = (float) i / segs;
                float f2 = (float) (i + 1) / segs;
                double d1 = 0.18 + f1 * 0.22 + (Math.sin(nowT - f1 * 2.8) * 0.055 + Math.cos(nowT * 1.4 - f1 * 4.0) * 0.018) * f1;
                double d2 = 0.18 + f2 * 0.22 + (Math.sin(nowT - f2 * 2.8) * 0.055 + Math.cos(nowT * 1.4 - f2 * 4.0) * 0.018) * f2;
                float hw1 = hw * (0.94f + f1 * 0.14f);
                float hw2 = hw * (0.94f + f2 * 0.14f);
                float x1 = (float) (mc.player.getX() - sinY * d1), z1 = (float) (mc.player.getZ() + cosY * d1);
                float x2 = (float) (mc.player.getX() - sinY * d2), z2 = (float) (mc.player.getZ() + cosY * d2);
                float y1 = topY + (botY - topY) * f1;
                float y2 = topY + (botY - topY) * f2;
                int a1 = Math.round(225 - f1 * 55);
                int a2 = Math.round(225 - f2 * 55);
                int cr1 = Math.round(240 + (r - 240) * f1), cg1 = Math.round(249 + (g - 249) * f1), cb1 = Math.round(255 + (b - 255) * f1);
                int cr2 = Math.round(240 + (r - 240) * f2), cg2 = Math.round(249 + (g - 249) * f2), cb2 = Math.round(255 + (b - 255) * f2);
                float nx = (float) (-sinY * thick), nz = (float) (cosY * thick);
                // Front & Back
                vc.addVertex(mat, x1 - (float) cosY * hw1, y1, z1 - (float) sinY * hw1).setColor(cr1, cg1, cb1, a1);
                vc.addVertex(mat, x1 + (float) cosY * hw1, y1, z1 + (float) sinY * hw1).setColor(cr1, cg1, cb1, a1);
                vc.addVertex(mat, x2 + (float) cosY * hw2, y2, z2 + (float) sinY * hw2).setColor(cr2, cg2, cb2, a2);
                vc.addVertex(mat, x2 - (float) cosY * hw2, y2, z2 - (float) sinY * hw2).setColor(cr2, cg2, cb2, a2);

                vc.addVertex(mat, x1 + nx + (float) cosY * hw1, y1, z1 + nz + (float) sinY * hw1).setColor(cr1 * 2 / 3, cg1 * 2 / 3, cb1 * 2 / 3, a1);
                vc.addVertex(mat, x1 + nx - (float) cosY * hw1, y1, z1 + nz - (float) sinY * hw1).setColor(cr1 * 2 / 3, cg1 * 2 / 3, cb1 * 2 / 3, a1);
                vc.addVertex(mat, x2 + nx - (float) cosY * hw2, y2, z2 + nz - (float) sinY * hw2).setColor(cr2 * 2 / 3, cg2 * 2 / 3, cb2 * 2 / 3, a2);
                vc.addVertex(mat, x2 + nx + (float) cosY * hw2, y2, z2 + nz + (float) sinY * hw2).setColor(cr2 * 2 / 3, cg2 * 2 / 3, cb2 * 2 / 3, a2);

                if (i == segs - 1) {
                    drawCylinderTube3D(mat, consumers.getBuffer(RenderTypes.debugQuads()),
                            x2 - (float) cosY * hw2, y2, z2 - (float) sinY * hw2,
                            x2 + (float) cosY * hw2, y2, z2 + (float) sinY * hw2,
                            0.012f, 0.012f, 5, 240, 249, 255, 220, true);
                }
            }
        }
    }

    private static void renderBodyGlow(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.BodyGlow bg = ModuleManager.get().getModule(VisualModules.BodyGlow.class);
        if (bg == null || !bg.isEnabled()) return;

        int col = bg.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        int alpha = Math.round(bg.intensity.getValue().floatValue() * 145f);
        double maxD = 256.0;
        double rot = System.currentTimeMillis() * 0.002;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Player p)) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            if (p.distanceToSqr(mc.player) > maxD) continue;

            float x = (float) p.getX(), y = (float) p.getY(), z = (float) p.getZ();
            float rad = p.getBbWidth() * 0.92f;
            float waistY = y + p.getBbHeight() * (0.48f + 0.14f * (float) Math.sin(rot * 1.4));
            drawTorus3D(mat, vc, x, y + 0.04f, z, rad, 0.030f, 32, 6, 0f, (float) rot, r, g, b, alpha);
            drawTorus3D(mat, vc, x, waistY, z, rad * 0.88f, 0.018f, 28, 6, 0.16f, (float) -rot * 1.5f, 235, 248, 255, Math.round(alpha * 0.75f));
            drawCylinderTube3D(mat, vc, x, y + 0.04f, z, x, y + p.getBbHeight() * 0.96f, z,
                    rad * 0.86f, rad * 0.62f, 16, r, g, b, Math.max(18, alpha / 4), false);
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
        VisualModules.SnowfallEffect sf = ModuleManager.get().getModule(VisualModules.SnowfallEffect.class);
        boolean wpOn = wp != null && wp.isEnabled();
        boolean sfOn = sf != null && sf.isEnabled();
        if ((!wpOn && !sfOn) || WORLD_PARTICLES.isEmpty()) return;

        int col = wpOn ? wp.color.getValue() : 0xFFE0F2FE;
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float sc = wpOn ? wp.size.getValue().floatValue() : 1.0f;
        String type = wpOn ? wp.type.getValue() : "Снежинки";
        long now = System.currentTimeMillis();

        boolean isComet = "Кометы".equals(type);
        boolean isSpiral = "Спирали".equals(type);
        boolean isRays = "Лучи".equals(type);
        boolean isTurb = "Турбулентность".equals(type);
        Identifier tex = ("Звёзды".equals(type) || isComet) ? TEX_STAR
                : ("Кольца".equals(type) ? TEX_RUNE
                : (("Искры".equals(type) || isTurb || isSpiral) ? TEX_SPARKLE : TEX_SNOW));

        if (isComet || isRays || isSpiral) {
            VertexConsumer tubeVc = consumers.getBuffer(RenderTypes.debugQuads());
            for (WorldParticle p : WORLD_PARTICLES) {
                float life = (now - p.spawnTime) / 7000f;
                float fade = life < 0.15f ? (life / 0.15f) : (life > 0.85f ? (1f - life) / 0.15f : 1f);
                int alpha = Math.max(10, Math.round(210 * fade));
                float px = (float) p.x, py = (float) p.y, pz = (float) p.z;
                if (isComet) {
                    drawCylinderTube3D(mat, tubeVc, px, py, pz, px - (float) p.vx * 18f, py - (float) p.vy * 18f, pz - (float) p.vz * 18f,
                            0.032f * sc, 0.004f * sc, 5, r, g, b, alpha, false);
                } else if (isRays) {
                    drawCylinderTube3D(mat, tubeVc, px, py - 0.35f * sc, pz, px, py + 0.45f * sc, pz,
                            0.022f * sc, 0.006f * sc, 5, r, g, b, alpha, false);
                } else {
                    double ang = now * 0.004 + p.phase;
                    float sx = px + (float) Math.cos(ang) * 0.18f * sc;
                    float sz = pz + (float) Math.sin(ang) * 0.18f * sc;
                    drawCylinderTube3D(mat, tubeVc, px, py, pz, sx, py + 0.12f * sc, sz, 0.018f * sc, 0.005f * sc, 5, r, g, b, alpha, false);
                }
            }
        }

        if (!isRays) {
            VertexConsumer pVc = consumers.getBuffer(RenderTypes.eyes(tex));
            for (WorldParticle p : WORLD_PARTICLES) {
                float life = (now - p.spawnTime) / 7000f;
                float fade = life < 0.15f ? (life / 0.15f) : (life > 0.85f ? (1f - life) / 0.15f : 1f);
                int alpha = Math.max(10, Math.round(210 * fade));
                float px = (float) p.x, py = (float) p.y, pz = (float) p.z;
                if (isComet) {
                    drawBillboard(mat, pVc, cam, px, py, pz, 0.18f * sc, 240, 249, 255, alpha);
                } else if (isSpiral) {
                    double ang = now * 0.004 + p.phase;
                    float sx = px + (float) Math.cos(ang) * 0.18f * sc;
                    float sz = pz + (float) Math.sin(ang) * 0.18f * sc;
                    drawBillboard(mat, pVc, cam, sx, py + 0.12f * sc, sz, 0.14f * sc, 240, 249, 255, alpha);
                } else {
                    drawBillboard(mat, pVc, cam, px, py, pz, 0.16f * sc, r, g, b, alpha);
                }
            }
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
        String type = hp.type.getValue();
        boolean isCubes = "Кубы".equals(type);
        boolean isSparks = "Искры".equals(type);
        Identifier tex = "Снежинки".equals(type) ? TEX_SNOW : (isSparks ? TEX_SPARKLE : TEX_STAR);

        if (isCubes || isSparks) {
            VertexConsumer quadVc = consumers.getBuffer(RenderTypes.debugQuads());
            for (HitParticle p : HIT_PARTICLES) {
                float age = (now - p.spawnTime) / durMs;
                int a = Math.max(0, Math.round(240 * (1f - age)));
                float s = 0.18f * sc * (1f - age * 0.4f);
                float px = (float) p.x, py = (float) p.y, pz = (float) p.z;
                if (isCubes) {
                    float cs = s * 0.45f;
                    drawCube(mat, quadVc, px - cs, py - cs, pz - cs, px + cs, py + cs, pz + cs, r, g, b, a);
                } else {
                    drawCylinderTube3D(mat, quadVc, px, py, pz, px - (float) p.vx * 2.5f, py - (float) p.vy * 2.5f, pz - (float) p.vz * 2.5f,
                            0.022f * sc, 0.005f * sc, 5, r, g, b, a, false);
                }
            }
        }

        if (!isCubes) {
            VertexConsumer pVc = consumers.getBuffer(RenderTypes.eyes(tex));
            for (HitParticle p : HIT_PARTICLES) {
                float age = (now - p.spawnTime) / durMs;
                int a = Math.max(0, Math.round(240 * (1f - age)));
                float s = 0.18f * sc * (1f - age * 0.4f);
                float px = (float) p.x, py = (float) p.y, pz = (float) p.z;
                if (isSparks) {
                    drawBillboard(mat, pVc, cam, px, py, pz, s * 0.85f, 245, 250, 255, a);
                } else {
                    drawBillboard(mat, pVc, cam, px, py, pz, s, r, g, b, a);
                }
            }
        }
    }

    private static void renderHitBubbles(Matrix4f mat, MultiBufferSource consumers, Camera cam) {
        VisualModules.HitBubbles hb = ModuleManager.get().getModule(VisualModules.HitBubbles.class);
        if (hb == null || !hb.isEnabled() || HIT_BUBBLES.isEmpty()) return;

        int col = hb.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float maxS = hb.size.getValue().floatValue();
        float durMs = hb.duration.getValue().floatValue() * 1000f;
        long now = System.currentTimeMillis();

        // Prune expired ripples first
        HIT_BUBBLES.removeIf(bItem -> (now - bItem.time) >= durMs);
        if (HIT_BUBBLES.isEmpty()) return;

        // Pass 1: Expanding translucent Pulse-style shockwave ripple ring facing camera
        VertexConsumer ringVc = consumers.getBuffer(RenderTypes.eyes(TEX_TARGET_RING));
        for (HitBubble bubble : HIT_BUBBLES) {
            float age = (now - bubble.time) / durMs;
            float ease = 1f - (1f - age) * (1f - age);
            float rad = 0.18f + ease * maxS * 1.35f;
            int aMain = Math.round(245 * (1f - age) * (1f - age * 0.35f));
            drawRotatedBillboard(mat, ringVc, cam, (float) bubble.x, (float) bubble.y, (float) bubble.z,
                    rad, age * 1.1f, 235, 248, 255, aMain);
            // Outer tinted echo ripple
            float radEcho = rad * 1.24f;
            int aEcho = Math.round(150 * (1f - age) * (1f - age));
            drawRotatedBillboard(mat, ringVc, cam, (float) bubble.x, (float) bubble.y, (float) bubble.z,
                    radEcho, -age * 0.8f, r, g, b, aEcho);
        }

        // Pass 2: Soft radial impact flash bloom
        VertexConsumer glowVc = consumers.getBuffer(RenderTypes.eyes(TEX_GLOW));
        for (HitBubble bubble : HIT_BUBBLES) {
            float age = (now - bubble.time) / durMs;
            float ease = 1f - (1f - age) * (1f - age);
            float rad = 0.22f + ease * maxS * 1.6f;
            int aGlow = Math.round(165 * (1f - age) * (1f - age));
            drawBillboard(mat, glowVc, cam, (float) bubble.x, (float) bubble.y, (float) bubble.z,
                    rad, r, g, b, aGlow);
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
        float pulse = 0.78f + 0.22f * (float) Math.sin(System.currentTimeMillis() * 0.005);
        if (bh.fill.getValue()) {
            drawCube(mat, vc, (float) box.minX, (float) box.minY, (float) box.minZ,
                    (float) box.maxX, (float) box.maxY, (float) box.maxZ, r, g, b, Math.round(48 * pulse));
        }
        if (bh.outline.getValue()) {
            drawCornerBrackets(mat, vc, box, 0.016f, 0.28f, r, g, b, Math.round(235 * pulse));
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

    public static void renderArmOutline3D(PoseStack poseStack, boolean right, int color) {
        MultiBufferSource.BufferSource bufferSource = HAND_BUFFER_SOURCE;
        VertexConsumer vc = bufferSource.getBuffer(RenderTypes.debugQuads());
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        // Tight 4x12x4 pixel arm cuboid outline in ModelPart arm space
        float minX = right ? -0.195f : -0.070f;
        float maxX = right ? 0.070f : 0.195f;
        AABB armBox = new AABB(minX, -0.135, -0.135, maxX, 0.635, 0.135);
        Matrix4f mat = poseStack.last().pose();
        drawCube(mat, vc, (float) armBox.minX, (float) armBox.minY, (float) armBox.minZ,
                (float) armBox.maxX, (float) armBox.maxY, (float) armBox.maxZ, r, g, b, 28);
        drawWireBox(mat, vc, armBox, 0.006f, r, g, b, 245);
        try {
            bufferSource.endBatch(RenderTypes.debugQuads());
        } catch (Throwable ignored) {}
    }

    public static void renderHandHighlight3D(PoseStack poseStack, boolean right, int color) {
        MultiBufferSource.BufferSource bufferSource = HAND_BUFFER_SOURCE;
        VertexConsumer vc = bufferSource.getBuffer(RenderTypes.debugQuads());
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        float minX = right ? -0.17f : -0.15f;
        float maxX = right ? 0.15f : 0.17f;
        AABB handBox = new AABB(minX, -0.17, -0.17, maxX, 0.17, 0.17);
        Matrix4f mat = poseStack.last().pose();
        drawCube(mat, vc, (float) handBox.minX, (float) handBox.minY, (float) handBox.minZ,
                (float) handBox.maxX, (float) handBox.maxY, (float) handBox.maxZ, r, g, b, 28);
        drawWireBox(mat, vc, handBox, 0.006f, r, g, b, 245);
        try {
            bufferSource.endBatch(RenderTypes.debugQuads());
        } catch (Throwable ignored) {}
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

    private static void drawOrientedBox3D(Matrix4f mat, VertexConsumer vc,
                                          float pivotX, float pivotY, float pivotZ,
                                          float yawDeg, float pitchDeg,
                                          float lx1, float ly1, float lz1,
                                          float lx2, float ly2, float lz2,
                                          int r, int g, int b, int a, float groundClipY) {
        if (a <= 4) return;
        double yaw = Math.toRadians(yawDeg);
        double cy = Math.cos(yaw), sy = Math.sin(yaw);
        double pit = Math.toRadians(pitchDeg);
        double cp = Math.cos(pit), sp = Math.sin(pit);

        // Build 8 local corners transformed by pitch (around local X) then yaw (around world Y)
        float[][] local = {
                {lx1, ly1, lz1}, {lx2, ly1, lz1}, {lx2, ly1, lz2}, {lx1, ly1, lz2},
                {lx1, ly2, lz1}, {lx2, ly2, lz1}, {lx2, ly2, lz2}, {lx1, ly2, lz2}
        };
        float[][] w = new float[8][3];
        boolean anyAbove = false;
        for (int i = 0; i < 8; i++) {
            float x = local[i][0];
            float y = local[i][1];
            float z = local[i][2];
            // Pitch around X
            float yp = (float) (y * cp - z * sp);
            float zp = (float) (y * sp + z * cp);
            // Yaw around Y
            float wx = (float) (pivotX + x * cy - zp * sy);
            float wy = pivotY + yp;
            float wz = (float) (pivotZ + x * sy + zp * cy);
            if (wy > groundClipY + 0.01f) anyAbove = true;
            if (wy < groundClipY) wy = groundClipY;
            w[i][0] = wx;
            w[i][1] = wy;
            w[i][2] = wz;
        }
        if (!anyAbove) return;

        int[][] faces = {
                {4, 5, 6, 7}, // top
                {0, 3, 2, 1}, // bottom
                {3, 2, 6, 7}, // front
                {1, 0, 4, 5}, // back
                {0, 3, 7, 4}, // left
                {2, 1, 5, 6}  // right
        };
        float[] shade = {1.12f, 0.58f, 0.96f, 0.78f, 0.86f, 0.82f};
        for (int fi = 0; fi < 6; fi++) {
            int[] f = faces[fi];
            float s = shade[fi];
            int fr = Math.min(255, Math.round(r * s));
            int fg = Math.min(255, Math.round(g * s));
            int fb = Math.min(255, Math.round(b * s));
            for (int k = 0; k < 4; k++) {
                float[] pt = w[f[k]];
                vc.addVertex(mat, pt[0], pt[1], pt[2]).setColor(fr, fg, fb, a);
            }
        }
    }

    private static void drawKneelingBody3D(Matrix4f mat, VertexConsumer vc,
                                           float tx, float groundY, float tz,
                                           float yawDeg, float bbHeight, float bbWidth,
                                           float kneelEase, float sinkOffset,
                                           int r, int g, int b, int a) {
        if (a <= 6) return;
        float hs = bbHeight / 1.8f;
        float ws = bbWidth / 0.6f;
        // Hip drops from standing (0.75m) down to kneeling (~0.36m), then sinks below groundY
        float hipY = groundY + (0.75f - kneelEase * 0.39f) * hs - sinkOffset;
        float torsoPitch = kneelEase * 24f;
        float headPitch = kneelEase * 32f;
        float armPitch = kneelEase * -22f;
        float thighPitch = kneelEase * -10f;
        float shinPitch = kneelEase * 82f;

        // Torso
        drawOrientedBox3D(mat, vc, tx, hipY, tz, yawDeg, torsoPitch,
                -0.24f * ws, 0.0f, -0.12f * ws, 0.24f * ws, 0.72f * hs, 0.12f * ws,
                r, g, b, a, groundY);
        // Head bowed forward
        double tr = Math.toRadians(torsoPitch);
        float neckOffY = (float) (0.72f * hs * Math.cos(tr));
        float neckOffZ = (float) (0.72f * hs * Math.sin(tr));
        double yr = Math.toRadians(yawDeg);
        float headX = (float) (tx - neckOffZ * Math.sin(yr));
        float headZ = (float) (tz + neckOffZ * Math.cos(yr));
        drawOrientedBox3D(mat, vc, headX, hipY + neckOffY, headZ, yawDeg, headPitch,
                -0.23f * ws, 0.0f, -0.23f * ws, 0.23f * ws, 0.45f * hs, 0.23f * ws,
                Math.min(255, r + 35), Math.min(255, g + 25), Math.min(255, b + 15), a, groundY);
        // Arms hanging downward
        float shY = hipY + (float) (0.64f * hs * Math.cos(tr));
        float shZ = (float) (0.64f * hs * Math.sin(tr));
        float shX = (float) (tx - shZ * Math.sin(yr));
        float shZw = (float) (tz + shZ * Math.cos(yr));
        drawOrientedBox3D(mat, vc, shX, shY, shZw, yawDeg, armPitch,
                -0.44f * ws, -0.66f * hs, -0.10f * ws, -0.24f * ws, 0.04f * hs, 0.10f * ws,
                r, g, b, a, groundY);
        drawOrientedBox3D(mat, vc, shX, shY, shZw, yawDeg, armPitch,
                0.24f * ws, -0.66f * hs, -0.10f * ws, 0.44f * ws, 0.04f * hs, 0.10f * ws,
                r, g, b, a, groundY);
        // Upper legs (thighs going down to knees)
        drawOrientedBox3D(mat, vc, tx, hipY, tz, yawDeg, thighPitch,
                -0.23f * ws, -0.40f * hs, -0.10f * ws, -0.02f * ws, 0.0f, 0.10f * ws,
                r, g, b, a, groundY);
        drawOrientedBox3D(mat, vc, tx, hipY, tz, yawDeg, thighPitch,
                0.02f * ws, -0.40f * hs, -0.10f * ws, 0.23f * ws, 0.0f, 0.10f * ws,
                r, g, b, a, groundY);
        // Lower legs (shins folded backward on the ground when kneeling)
        float kneeY = hipY - 0.36f * hs;
        drawOrientedBox3D(mat, vc, tx, kneeY, tz, yawDeg, shinPitch,
                -0.23f * ws, -0.38f * hs, -0.09f * ws, -0.02f * ws, 0.0f, 0.09f * ws,
                r, g, b, a, groundY);
        drawOrientedBox3D(mat, vc, tx, kneeY, tz, yawDeg, shinPitch,
                0.02f * ws, -0.38f * hs, -0.09f * ws, 0.23f * ws, 0.0f, 0.09f * ws,
                r, g, b, a, groundY);
    }

    private static void drawStandingCharredBody3D(Matrix4f mat, VertexConsumer vc,
                                                  float tx, float groundY, float tz,
                                                  float yawDeg, float bbHeight, float bbWidth,
                                                  float scaleMul, int r, int g, int b, int a) {
        if (a <= 6 || bbHeight <= 0.05f) return;
        float hs = (bbHeight / 1.8f) * scaleMul;
        float ws = (bbWidth / 0.6f) * scaleMul;
        float hipY = groundY + 0.72f * hs;
        // Legs
        drawOrientedBox3D(mat, vc, tx, groundY, tz, yawDeg, 0f,
                -0.22f * ws, 0f, -0.10f * ws, -0.02f * ws, 0.72f * hs, 0.10f * ws, r, g, b, a, groundY);
        drawOrientedBox3D(mat, vc, tx, groundY, tz, yawDeg, 0f,
                0.02f * ws, 0f, -0.10f * ws, 0.22f * ws, 0.72f * hs, 0.10f * ws, r, g, b, a, groundY);
        // Torso
        drawOrientedBox3D(mat, vc, tx, hipY, tz, yawDeg, 0f,
                -0.24f * ws, 0f, -0.12f * ws, 0.24f * ws, 0.70f * hs, 0.12f * ws, r, g, b, a, groundY);
        // Arms
        drawOrientedBox3D(mat, vc, tx, hipY, tz, yawDeg, 0f,
                -0.44f * ws, 0.04f * hs, -0.10f * ws, -0.24f * ws, 0.70f * hs, 0.10f * ws, r, g, b, a, groundY);
        drawOrientedBox3D(mat, vc, tx, hipY, tz, yawDeg, 0f,
                0.24f * ws, 0.04f * hs, -0.10f * ws, 0.44f * ws, 0.70f * hs, 0.10f * ws, r, g, b, a, groundY);
        // Head
        drawOrientedBox3D(mat, vc, tx, hipY + 0.70f * hs, tz, yawDeg, 0f,
                -0.23f * ws, 0f, -0.23f * ws, 0.23f * ws, 0.44f * hs, 0.23f * ws, r, g, b, a, groundY);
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

    private static void drawRotatedBillboard(Matrix4f mat, VertexConsumer vc, Camera cam,
                                             float cx, float cy, float cz, float size, float angleRad,
                                             int r, int g, int b, int a) {
        if (a <= 2 || size <= 0.001f) return;
        Vector3fc left = cam.leftVector();
        Vector3fc up = cam.upVector();
        float baseRx = -left.x(), baseRy = -left.y(), baseRz = -left.z();
        float baseUx = up.x(), baseUy = up.y(), baseUz = up.z();
        float cos = (float) Math.cos(angleRad);
        float sin = (float) Math.sin(angleRad);
        float rx = (baseRx * cos - baseUx * sin) * size;
        float ry = (baseRy * cos - baseUy * sin) * size;
        float rz = (baseRz * cos - baseUz * sin) * size;
        float ux = (baseRx * sin + baseUx * cos) * size;
        float uy = (baseRy * sin + baseUy * cos) * size;
        float uz = (baseRz * sin + baseUz * cos) * size;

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

    private static int shadeColorPacked(int r, int g, int b, float nx, float ny, float nz) {
        float lenSq = nx * nx + ny * ny + nz * nz;
        if (lenSq > 0.000001f) {
            float inv = 1.0f / (float) Math.sqrt(lenSq);
            nx *= inv;
            ny *= inv;
            nz *= inv;
        }
        float dot = nx * 0.42f + ny * 0.78f + nz * 0.46f;
        float light = Math.max(0.38f, Math.min(1.18f, 0.56f + dot * 0.42f + Math.max(0f, ny) * 0.16f));
        int sr = Math.min(255, Math.round(r * light));
        int sg = Math.min(255, Math.round(g * light));
        int sb = Math.min(255, Math.round(b * light));
        return (sr << 16) | (sg << 8) | sb;
    }

    private static void drawVerticalBeamRibbon(Matrix4f mat, VertexConsumer vc, Camera cam,
                                               float tx, float baseY, float tz, float height, float halfWidth,
                                               int r, int g, int b, int a) {
        if (a <= 4) return;
        Vector3fc left = cam.leftVector();
        float rx = -left.x() * halfWidth;
        float rz = -left.z() * halfWidth;
        int topA = Math.max(0, a / 6);
        // Camera-facing vertical glowing beam quad (v=0 top, v=1 bottom)
        vc.addVertex(mat, tx - rx, baseY, tz - rz).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, tx + rx, baseY, tz + rz).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, tx + rx, baseY + height, tz + rz).setColor(r, g, b, topA).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, tx - rx, baseY + height, tz - rz).setColor(r, g, b, topA).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
    }

    private static void drawTexturedFeather3D(Matrix4f mat, VertexConsumer vc,
                                              double bx, double by, double bz,
                                              double cosY, double sinY,
                                              double lx1, double ly1, double lz1,
                                              double lx2, double ly2, double lz2,
                                              double halfWidth, int r, int g, int b, int a) {
        if (a <= 4) return;
        float x1 = (float) (bx + lx1 * cosY - lz1 * sinY), y1 = (float) (by + ly1), z1 = (float) (bz + lx1 * sinY + lz1 * cosY);
        float x2 = (float) (bx + lx2 * cosY - lz2 * sinY), y2 = (float) (by + ly2), z2 = (float) (bz + lx2 * sinY + lz2 * cosY);
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = (float) Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float ux = dx / len, uy = dy / len, uz = dz / len;
        // Symmetrical width axis perpendicular to feather direction & up
        float wx = -uz, wy = 0f, wz = ux;
        float wLen = (float) Math.max(0.001, Math.sqrt(wx * wx + wz * wz));
        wx = (wx / wLen) * (float) halfWidth;
        wz = (wz / wLen) * (float) halfWidth;
        // Double-sided luminous textured feather blade (v=1 base, v=0 sharp icy tip)
        vc.addVertex(mat, x1 - wx, y1 - wy, z1 - wz).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, x1 + wx, y1 + wy, z1 + wz).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, x2 + wx, y2 + wy, z2 + wz).setColor(240, 250, 255, a).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, x2 - wx, y2 - wy, z2 - wz).setColor(240, 250, 255, a).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);

        vc.addVertex(mat, x2 - wx, y2 - wy, z2 - wz).setColor(240, 250, 255, a).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, x2 + wx, y2 + wy, z2 + wz).setColor(240, 250, 255, a).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, x1 + wx, y1 + wy, z1 + wz).setColor(r, g, b, a).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
        vc.addVertex(mat, x1 - wx, y1 - wy, z1 - wz).setColor(r, g, b, a).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
    }

    private static void drawShadedQuad(Matrix4f mat, VertexConsumer vc,
                                       float x1, float y1, float z1,
                                       float x2, float y2, float z2,
                                       float x3, float y3, float z3,
                                       float x4, float y4, float z4,
                                       int r, int g, int b, int a) {
        float ux = x2 - x1, uy = y2 - y1, uz = z2 - z1;
        float vx = x3 - x1, vy = y3 - y1, vz = z3 - z1;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        int sc = shadeColorPacked(r, g, b, nx, ny, nz); int sr = (sc >> 16) & 0xFF, sg = (sc >> 8) & 0xFF, sb = sc & 0xFF;
        vc.addVertex(mat, x1, y1, z1).setColor(sr, sg, sb, a);
        vc.addVertex(mat, x2, y2, z2).setColor(sr, sg, sb, a);
        vc.addVertex(mat, x3, y3, z3).setColor(sr, sg, sb, a);
        vc.addVertex(mat, x4, y4, z4).setColor(sr, sg, sb, a);
    }

    private static void drawShadedSphere3D(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                           float rad, int stacks, int slices, int r, int g, int b, int a) {
        for (int i = 0; i < stacks; i++) {
            double phi1 = Math.PI * i / stacks;
            double phi2 = Math.PI * (i + 1) / stacks;
            float y1 = (float) Math.cos(phi1), y2 = (float) Math.cos(phi2);
            float r1 = (float) Math.sin(phi1), r2 = (float) Math.sin(phi2);
            for (int j = 0; j < slices; j++) {
                double th1 = 2.0 * Math.PI * j / slices;
                double th2 = 2.0 * Math.PI * (j + 1) / slices;
                float c1 = (float) Math.cos(th1), s1 = (float) Math.sin(th1);
                float c2 = (float) Math.cos(th2), s2 = (float) Math.sin(th2);
                int sc = shadeColorPacked(r, g, b, (c1 + c2) * 0.5f * (r1 + r2) * 0.5f, (y1 + y2) * 0.5f, (s1 + s2) * 0.5f * (r1 + r2) * 0.5f); int sr = (sc >> 16) & 0xFF, sg = (sc >> 8) & 0xFF, sb = sc & 0xFF;
                vc.addVertex(mat, cx + c1 * r1 * rad, cy + y1 * rad, cz + s1 * r1 * rad).setColor(sr, sg, sb, a);
                vc.addVertex(mat, cx + c1 * r2 * rad, cy + y2 * rad, cz + s1 * r2 * rad).setColor(sr, sg, sb, a);
                vc.addVertex(mat, cx + c2 * r2 * rad, cy + y2 * rad, cz + s2 * r2 * rad).setColor(sr, sg, sb, a);
                vc.addVertex(mat, cx + c2 * r1 * rad, cy + y1 * rad, cz + s2 * r1 * rad).setColor(sr, sg, sb, a);
            }
        }
    }

    private static void drawCylinderTube3D(Matrix4f mat, VertexConsumer vc,
                                           float x1, float y1, float z1,
                                           float x2, float y2, float z2,
                                           float r1, float r2, int segs,
                                           int r, int g, int b, int a, boolean capEnds) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.0001f) return;
        float fx = dx / len, fy = dy / len, fz = dz / len;
        float ax = Math.abs(fy) < 0.9f ? 0f : 1f, ay = Math.abs(fy) < 0.9f ? 1f : 0f, az = 0f;
        float rx = fy * az - fz * ay, ry = fz * ax - fx * az, rz = fx * ay - fy * ax;
        float rLen = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (rLen < 0.0001f) return;
        rx /= rLen; ry /= rLen; rz /= rLen;
        float ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;

        for (int i = 0; i < segs; i++) {
            double a1 = (Math.PI * 2.0 * i) / segs;
            double a2 = (Math.PI * 2.0 * (i + 1)) / segs;
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
            float nx1 = rx * c1 + ux * s1, ny1 = ry * c1 + uy * s1, nz1 = rz * c1 + uz * s1;
            float nx2 = rx * c2 + ux * s2, ny2 = ry * c2 + uy * s2, nz2 = rz * c2 + uz * s2;
            int sc = shadeColorPacked(r, g, b, (nx1 + nx2) * 0.5f, (ny1 + ny2) * 0.5f, (nz1 + nz2) * 0.5f); int sr = (sc >> 16) & 0xFF, sg = (sc >> 8) & 0xFF, sb = sc & 0xFF;

            vc.addVertex(mat, x1 + nx1 * r1, y1 + ny1 * r1, z1 + nz1 * r1).setColor(sr, sg, sb, a);
            vc.addVertex(mat, x2 + nx1 * r2, y2 + ny1 * r2, z2 + nz1 * r2).setColor(sr, sg, sb, a);
            vc.addVertex(mat, x2 + nx2 * r2, y2 + ny2 * r2, z2 + nz2 * r2).setColor(sr, sg, sb, a);
            vc.addVertex(mat, x1 + nx2 * r1, y1 + ny2 * r1, z1 + nz2 * r1).setColor(sr, sg, sb, a);

            if (capEnds) {
                vc.addVertex(mat, x1, y1, z1).setColor(sr, sg, sb, a);
                vc.addVertex(mat, x1 + nx2 * r1, y1 + ny2 * r1, z1 + nz2 * r1).setColor(sr, sg, sb, a);
                vc.addVertex(mat, x1 + nx1 * r1, y1 + ny1 * r1, z1 + nz1 * r1).setColor(sr, sg, sb, a);
                vc.addVertex(mat, x1, y1, z1).setColor(sr, sg, sb, a);

                vc.addVertex(mat, x2, y2, z2).setColor(sr, sg, sb, a);
                vc.addVertex(mat, x2 + nx1 * r2, y2 + ny1 * r2, z2 + nz1 * r2).setColor(sr, sg, sb, a);
                vc.addVertex(mat, x2 + nx2 * r2, y2 + ny2 * r2, z2 + nz2 * r2).setColor(sr, sg, sb, a);
                vc.addVertex(mat, x2, y2, z2).setColor(sr, sg, sb, a);
            }
        }
    }

    private static void drawTorus3D(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                    float majorR, float minorR, int ringSegs, int tubeSegs,
                                    float tiltX, float rotY, int r, int g, int b, int a) {
        float cosT = (float) Math.cos(tiltX), sinT = (float) Math.sin(tiltX);
        float cosR = (float) Math.cos(rotY), sinR = (float) Math.sin(rotY);
        for (int i = 0; i < ringSegs; i++) {
            double u1 = (Math.PI * 2.0 * i) / ringSegs;
            double u2 = (Math.PI * 2.0 * (i + 1)) / ringSegs;
            float cu1 = (float) Math.cos(u1), su1 = (float) Math.sin(u1);
            float cu2 = (float) Math.cos(u2), su2 = (float) Math.sin(u2);
            for (int j = 0; j < tubeSegs; j++) {
                double v1 = (Math.PI * 2.0 * j) / tubeSegs;
                double v2 = (Math.PI * 2.0 * (j + 1)) / tubeSegs;
                float cv1 = (float) Math.cos(v1), sv1 = (float) Math.sin(v1);
                float cv2 = (float) Math.cos(v2), sv2 = (float) Math.sin(v2);

                int sc = shadeColorPacked(r, g, b, (cu1 + cu2) * 0.5f * cv1, sv1, (su1 + su2) * 0.5f * cv1);
                int sr = (sc >> 16) & 0xFF, sg = (sc >> 8) & 0xFF, sb = sc & 0xFF;

                float r11 = majorR + minorR * cv1;
                float x11 = r11 * cu1, y11 = minorR * sv1, z11 = r11 * su1;
                float ty11 = y11 * cosT - z11 * sinT, tz11 = y11 * sinT + z11 * cosT;
                vc.addVertex(mat, cx + x11 * cosR - tz11 * sinR, cy + ty11, cz + x11 * sinR + tz11 * cosR).setColor(sr, sg, sb, a);

                float r12 = majorR + minorR * cv2;
                float x12 = r12 * cu1, y12 = minorR * sv2, z12 = r12 * su1;
                float ty12 = y12 * cosT - z12 * sinT, tz12 = y12 * sinT + z12 * cosT;
                vc.addVertex(mat, cx + x12 * cosR - tz12 * sinR, cy + ty12, cz + x12 * sinR + tz12 * cosR).setColor(sr, sg, sb, a);

                float x22 = r12 * cu2, y22 = minorR * sv2, z22 = r12 * su2;
                float ty22 = y22 * cosT - z22 * sinT, tz22 = y22 * sinT + z22 * cosT;
                vc.addVertex(mat, cx + x22 * cosR - tz22 * sinR, cy + ty22, cz + x22 * sinR + tz22 * cosR).setColor(sr, sg, sb, a);

                float x21 = r11 * cu2, y21 = minorR * sv1, z21 = r11 * su2;
                float ty21 = y21 * cosT - z21 * sinT, tz21 = y21 * sinT + z21 * cosT;
                vc.addVertex(mat, cx + x21 * cosR - tz21 * sinR, cy + ty21, cz + x21 * sinR + tz21 * cosR).setColor(sr, sg, sb, a);
            }
        }
    }

    private static void drawHexCrystal3D(Matrix4f mat, VertexConsumer vc, float cx, float baseY, float cz,
                                         float rad, float height, float tiltX, float tiltZ, int r, int g, int b, int a) {
        float bodyH = height * 0.65f;
        float tx = cx + (float) Math.sin(tiltZ) * height;
        float ty = baseY + height;
        float tz = cz + (float) Math.sin(tiltX) * height;
        float mx = cx + (float) Math.sin(tiltZ) * bodyH;
        float my = baseY + bodyH;
        float mz = cz + (float) Math.sin(tiltX) * bodyH;
        for (int i = 0; i < 6; i++) {
            double a1 = (Math.PI * 2.0 * i) / 6.0;
            double a2 = (Math.PI * 2.0 * (i + 1)) / 6.0;
            float c1 = (float) Math.cos(a1) * rad, s1 = (float) Math.sin(a1) * rad;
            float c2 = (float) Math.cos(a2) * rad, s2 = (float) Math.sin(a2) * rad;
            drawShadedQuad(mat, vc, cx + c1, baseY, cz + s1, mx + c1 * 0.88f, my, mz + s1 * 0.88f,
                    mx + c2 * 0.88f, my, mz + s2 * 0.88f, cx + c2, baseY, cz + s2, r, g, b, a);
            drawShadedQuad(mat, vc, mx + c1 * 0.88f, my, mz + s1 * 0.88f, tx, ty, tz,
                    tx, ty, tz, mx + c2 * 0.88f, my, mz + s2 * 0.88f,
                    Math.min(255, r + 40), Math.min(255, g + 40), Math.min(255, b + 40), a);
        }
    }

    private static void drawOctahedron(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                       float rad, float halfH, int r, int g, int b, int a) {
        float[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int i = 0; i < 4; i++) {
            float[] d1 = dirs[i], d2 = dirs[(i + 1) % 4];
            drawShadedQuad(mat, vc, cx, cy + halfH, cz, cx + d1[0] * rad, cy, cz + d1[1] * rad,
                    cx + d2[0] * rad, cy, cz + d2[1] * rad, cx, cy + halfH, cz, 240, 249, 255, a);
            drawShadedQuad(mat, vc, cx, cy - halfH, cz, cx + d2[0] * rad, cy, cz + d2[1] * rad,
                    cx + d1[0] * rad, cy, cz + d1[1] * rad, cx, cy - halfH, cz, r, g, b, a);
        }
    }

    private static void drawShahedModel(Matrix4f mat, VertexConsumer vc, float cx, float cy, float cz,
                                        float dx, float dy, float dz, float sc, long now, int r, int g, int b) {
        double len = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
        float fx = (float) (dx / len), fy = (float) (dy / len), fz = (float) (dz / len);
        float rx = -fz, rz = fx;
        double rLen = Math.max(0.001, Math.sqrt(rx * rx + rz * rz));
        rx /= (float) rLen;
        rz /= (float) rLen;
        float ux = rz * fy, uy = -(rz * fx - rx * fz), uz = -rx * fy;

        // Multi-section 12-sided cylindrical fuselage
        float pitotTipX = cx + fx * 1.48f * sc, pitotTipY = cy + fy * 1.48f * sc, pitotTipZ = cz + fz * 1.48f * sc;
        float noseTipX = cx + fx * 1.18f * sc, noseTipY = cy + fy * 1.18f * sc, noseTipZ = cz + fz * 1.18f * sc;
        float fwdX = cx + fx * 0.55f * sc, fwdY = cy + fy * 0.55f * sc, fwdZ = cz + fz * 0.55f * sc;
        float midX = cx - fx * 0.25f * sc, midY = cy - fy * 0.25f * sc, midZ = cz - fz * 0.25f * sc;
        float engX = cx - fx * 0.78f * sc, engY = cy - fy * 0.78f * sc, engZ = cz - fz * 0.78f * sc;
        float tailX = cx - fx * 0.92f * sc, tailY = cy - fy * 0.92f * sc, tailZ = cz - fz * 0.92f * sc;

        // Pitot tube + ogive nose + fuselage + dark engine nacelle
        drawCylinderTube3D(mat, vc, noseTipX, noseTipY, noseTipZ, pitotTipX, pitotTipY, pitotTipZ, 0.016f * sc, 0.006f * sc, 6, 45, 50, 60, 255, true);
        drawCylinderTube3D(mat, vc, fwdX, fwdY, fwdZ, noseTipX, noseTipY, noseTipZ, 0.145f * sc, 0.015f * sc, 12, 228, 234, 242, 255, false);
        drawCylinderTube3D(mat, vc, midX, midY, midZ, fwdX, fwdY, fwdZ, 0.155f * sc, 0.145f * sc, 12, 215, 222, 232, 255, false);
        drawCylinderTube3D(mat, vc, engX, engY, engZ, midX, midY, midZ, 0.125f * sc, 0.155f * sc, 12, 195, 202, 214, 255, false);
        drawCylinderTube3D(mat, vc, tailX, tailY, tailZ, engX, engY, engZ, 0.085f * sc, 0.125f * sc, 12, 72, 78, 92, 255, true);

        // Dorsal intake bumps on top of fuselage
        drawCylinderTube3D(mat, vc, cx + ux * 0.14f * sc, cy + uy * 0.14f * sc, cz + uz * 0.14f * sc,
                cx + fx * 0.14f * sc + ux * 0.18f * sc, cy + fy * 0.14f * sc + uy * 0.18f * sc, cz + fz * 0.14f * sc + uz * 0.18f * sc,
                0.032f * sc, 0.018f * sc, 6, 160, 168, 182, 255, true);

        // Thick 3D airfoil delta wings + vertical 3D wingtip winglets
        float wRootFrontX = cx + fx * 0.42f * sc, wRootFrontY = cy + fy * 0.42f * sc, wRootFrontZ = cz + fz * 0.42f * sc;
        float wRootBackX = cx - fx * 0.72f * sc, wRootBackY = cy - fy * 0.72f * sc, wRootBackZ = cz - fz * 0.72f * sc;
        float span = 1.12f * sc;
        float wThick = 0.032f * sc;
        for (int side = -1; side <= 1; side += 2) {
            float tipLeadX = tailX + rx * side * span + fx * 0.25f * sc, tipLeadY = tailY + fy * 0.25f * sc, tipLeadZ = tailZ + rz * side * span + fz * 0.25f * sc;
            float tipTrailX = tailX + rx * side * span - fx * 0.14f * sc, tipTrailY = tailY - fy * 0.14f * sc, tipTrailZ = tailZ + rz * side * span - fz * 0.14f * sc;
            // Top & Bottom airfoil surfaces + Leading Edge face
            drawShadedQuad(mat, vc,
                    wRootFrontX + ux * wThick, wRootFrontY + uy * wThick, wRootFrontZ + uz * wThick,
                    tipLeadX + ux * wThick * 0.4f, tipLeadY + uy * wThick * 0.4f, tipLeadZ + uz * wThick * 0.4f,
                    tipTrailX, tipTrailY, tipTrailZ,
                    wRootBackX + ux * wThick * 0.3f, wRootBackY + uy * wThick * 0.3f, wRootBackZ + uz * wThick * 0.3f,
                    205, 214, 226, 255);
            drawShadedQuad(mat, vc,
                    wRootFrontX - ux * wThick, wRootFrontY - uy * wThick, wRootFrontZ - uz * wThick,
                    wRootBackX - ux * wThick * 0.3f, wRootBackY - uy * wThick * 0.3f, wRootBackZ - uz * wThick * 0.3f,
                    tipTrailX, tipTrailY, tipTrailZ,
                    tipLeadX - ux * wThick * 0.4f, tipLeadY - uy * wThick * 0.4f, tipLeadZ - uz * wThick * 0.4f,
                    125, 134, 150, 255);
            drawShadedQuad(mat, vc,
                    wRootFrontX + ux * wThick, wRootFrontY + uy * wThick, wRootFrontZ + uz * wThick,
                    wRootFrontX - ux * wThick, wRootFrontY - uy * wThick, wRootFrontZ - uz * wThick,
                    tipLeadX - ux * wThick * 0.4f, tipLeadY - uy * wThick * 0.4f, tipLeadZ - uz * wThick * 0.4f,
                    tipLeadX + ux * wThick * 0.4f, tipLeadY + uy * wThick * 0.4f, tipLeadZ + uz * wThick * 0.4f,
                    185, 195, 210, 255);

            // Thick 3D wingtip winglets (outer + inner faces)
            float wlUp = 0.30f * sc, wlDown = -0.15f * sc;
            float wlT = side * 0.018f * sc;
            for (int fSide = 0; fSide <= 1; fSide++) {
                float ox = rx * wlT * fSide, oz = rz * wlT * fSide;
                drawShadedQuad(mat, vc,
                        tipLeadX + ux * wlUp + ox, tipLeadY + uy * wlUp, tipLeadZ + uz * wlUp + oz,
                        tipTrailX + ux * wlUp * 0.85f + ox, tipTrailY + uy * wlUp * 0.85f, tipTrailZ + uz * wlUp * 0.85f + oz,
                        tipTrailX + ux * wlDown + ox, tipTrailY + uy * wlDown, tipTrailZ + uz * wlDown + oz,
                        tipLeadX + ux * wlDown * 0.65f + ox, tipLeadY + uy * wlDown * 0.65f, tipLeadZ + uz * wlDown * 0.65f + oz,
                        r, g, b, 255);
            }
        }

        // Spinning 3D 2-blade propeller
        double propAng = now * 0.055;
        float px = (float) Math.cos(propAng) * 0.36f * sc;
        float py = (float) Math.sin(propAng) * 0.36f * sc;
        float propX = tailX - fx * 0.08f * sc, propY = tailY - fy * 0.08f * sc, propZ = tailZ - fz * 0.08f * sc;
        drawCylinderTube3D(mat, vc,
                propX - rx * px - ux * py, propY - uy * py, propZ - rz * px - uz * py,
                propX + rx * px + ux * py, propY + uy * py, propZ + rz * px + uz * py,
                0.022f * sc, 0.022f * sc, 6, 35, 40, 50, 245, true);
    }

    private static void drawFeather3D(Matrix4f mat, VertexConsumer vc, double bx, double by, double bz,
                                      double cosY, double sinY,
                                      double lx1, double ly1, double lz1,
                                      double lx2, double ly2, double lz2,
                                      double halfThick, int r, int g, int b, int a) {
        float x1 = (float) (bx + lx1 * cosY - lz1 * sinY), y1 = (float) (by + ly1), z1 = (float) (bz + lx1 * sinY + lz1 * cosY);
        float x2 = (float) (bx + lx2 * cosY - lz2 * sinY), y2 = (float) (by + ly2), z2 = (float) (bz + lx2 * sinY + lz2 * cosY);
        // Use true feather-direction perpendicular basis so left & right wings are 100% symmetrical!
        float fdx = x2 - x1, fdy = y2 - y1, fdz = z2 - z1;
        float flen = (float) Math.max(0.001, Math.sqrt(fdx * fdx + fdy * fdy + fdz * fdz));
        float ux = fdx / flen, uy = fdy / flen, uz = fdz / flen;
        // Side vector = cross(dir, up(0,1,0)) = (-uz, 0, ux)
        float sxRaw = -uz, szRaw = ux;
        float sLen = (float) Math.max(0.001, Math.sqrt(sxRaw * sxRaw + szRaw * szRaw));
        sxRaw /= sLen; szRaw /= sLen;
        // Front/normal vector = cross(side, dir)
        float nx = -uy * szRaw, ny = uz * sxRaw - ux * szRaw, nz = uy * sxRaw;
        float t = (float) halfThick;
        float tTip = t * 0.38f;
        float sx = sxRaw * t, sz = szRaw * t;
        float stx = sxRaw * tTip, stz = szRaw * tTip;
        float fx = nx * t * 0.65f, fz = nz * t * 0.65f;
        float ftx = nx * tTip * 0.65f, ftz = nz * tTip * 0.65f;

        // Double-sided 4-face diamond-profile 3D crystalline feather blade (prevents one wing from backface culling!)
        drawShadedQuad(mat, vc, x1 + fx, y1, z1 + fz, x2 + ftx, y2, z2 + ftz, x2 + stx, y2 - tTip, z2 + stz, x1 + sx, y1 - t, z1 + sz, r, g, b, a);
        drawShadedQuad(mat, vc, x1 + sx, y1 - t, z1 + sz, x2 + stx, y2 - tTip, z2 + stz, x2 + ftx, y2, z2 + ftz, x1 + fx, y1, z1 + fz, r, g, b, a);

        drawShadedQuad(mat, vc, x1 + fx, y1, z1 + fz, x1 - sx, y1 + t, z1 - sz, x2 - stx, y2 + tTip, z2 - stz, x2 + ftx, y2, z2 + ftz, 240, 249, 255, a);
        drawShadedQuad(mat, vc, x2 + ftx, y2, z2 + ftz, x2 - stx, y2 + tTip, z2 - stz, x1 - sx, y1 + t, z1 - sz, x1 + fx, y1, z1 + fz, 240, 249, 255, a);

        drawShadedQuad(mat, vc, x1 - fx, y1, z1 - fz, x2 - ftx, y2, z2 - ftz, x2 - stx, y2 + tTip, z2 - stz, x1 - sx, y1 + t, z1 - sz, r, g, b, a);
        drawShadedQuad(mat, vc, x1 - sx, y1 + t, z1 - sz, x2 - stx, y2 + tTip, z2 - stz, x2 - ftx, y2, z2 - ftz, x1 - fx, y1, z1 - fz, r, g, b, a);

        drawShadedQuad(mat, vc, x1 - fx, y1, z1 - fz, x1 + sx, y1 - t, z1 + sz, x2 + stx, y2 - tTip, z2 + stz, x2 - ftx, y2, z2 - ftz, r / 2, g / 2, b / 2, a);
        drawShadedQuad(mat, vc, x2 - ftx, y2, z2 - ftz, x2 + stx, y2 - tTip, z2 + stz, x1 + sx, y1 - t, z1 + sz, x1 - fx, y1, z1 - fz, r / 2, g / 2, b / 2, a);
    }

    private static void drawChevronMarker3D(Matrix4f mat, VertexConsumer vc, Camera cam,
                                            float cx, float cy, float cz, float rad, int r, int g, int b, int a) {
        Vector3fc left = cam.leftVector();
        Vector3fc up = cam.upVector();
        float rx = -left.x(), ry = -left.y(), rz = -left.z();
        float ux = up.x(), uy = up.y(), uz = up.z();
        float arm = rad * 0.44f;
        float tubeR = rad * 0.075f;
        float[][] dirs = {{0, 1}, {0, -1}, {-1, 0}, {1, 0}};
        for (float[] d : dirs) {
            float dx = d[0], dy = d[1];
            float px = -dy, py = dx;
            float tipX = cx + (rx * dx + ux * dy) * (rad + arm * 0.45f);
            float tipY = cy + (ry * dx + uy * dy) * (rad + arm * 0.45f);
            float tipZ = cz + (rz * dx + uz * dy) * (rad + arm * 0.45f);
            for (int side = -1; side <= 1; side += 2) {
                float ex = cx + (rx * (dx * rad * 0.65f + px * side * arm) + ux * (dy * rad * 0.65f + py * side * arm));
                float ey = cy + (ry * (dx * rad * 0.65f + px * side * arm) + uy * (dy * rad * 0.65f + py * side * arm));
                float ez = cz + (rz * (dx * rad * 0.65f + px * side * arm) + uz * (dy * rad * 0.65f + py * side * arm));
                drawCylinderTube3D(mat, vc, tipX, tipY, tipZ, ex, ey, ez, tubeR, tubeR * 0.85f, 6, r, g, b, a, true);
            }
        }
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
            drawCylinderTube3D(mat, vc, px, py, pz, nx, ny, nz, 0.05f * sc, 0.045f * sc, 6, 255, 255, 255, a, true);
            drawCylinderTube3D(mat, vc, px, py, pz, nx, ny, nz, 0.11f * sc, 0.10f * sc, 6, r, g, b, a / 2, false);
            if (i % 3 == 0 && i < segs) {
                float bx = nx + (float) Math.cos(i * 2.1) * 1.4f * sc;
                float by = ny - 1.5f * sc;
                float bz = nz + (float) Math.sin(i * 2.1) * 1.4f * sc;
                drawCylinderTube3D(mat, vc, nx, ny, nz, bx, by, bz, 0.04f * sc, 0.012f * sc, 5, r, g, b, a, true);
            }
            px = nx;
            py = ny;
            pz = nz;
        }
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
                             List<KillShard> shards, float bodyYaw, float bbHeight, float bbWidth) {
    }

    private static void renderItemEsp(Matrix4f mat, VertexConsumer vc, MultiBufferSource consumers, Camera cam, Minecraft mc) {
        VisualModules.ItemEsp esp = ModuleManager.get().getModule(VisualModules.ItemEsp.class);
        if (esp == null || !esp.isEnabled() || mc.level == null || mc.player == null) return;
        double maxDist = esp.range.getValue();
        double maxDistSq = maxDist * maxDist;
        int col = esp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float lenFrac = "Рамка".equals(esp.style.getValue()) ? 0.5f : 0.28f;
        VertexConsumer glowVc = consumers.getBuffer(RenderTypes.eyes(TEX_GLOW));
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof ItemEntity item)) continue;
            if (item.distanceToSqr(mc.player) > maxDistSq) continue;
            if (!mc.player.hasLineOfSight(item)) continue;
            AABB box = item.getBoundingBox().inflate(0.06);
            drawCornerBrackets(mat, vc, box, 0.015f, lenFrac, r, g, b, 220);
            drawBillboard(mat, glowVc, cam, (float) item.getX(), (float) (item.getY() + 0.22), (float) item.getZ(), 0.36f, r, g, b, 90);
        }
    }

    private static void renderPlayerEsp(Matrix4f mat, VertexConsumer vc, Minecraft mc) {
        VisualModules.PlayerEsp esp = ModuleManager.get().getModule(VisualModules.PlayerEsp.class);
        if (esp == null || !esp.isEnabled() || mc.level == null || mc.player == null) return;
        double maxDist = esp.range.getValue();
        double maxDistSq = maxDist * maxDist;
        int col = esp.color.getValue();
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
        float lenFrac = "Рамка".equals(esp.style.getValue()) ? 0.5f : 0.26f;
        for (Player p : mc.level.players()) {
            if (p == mc.player || !p.isAlive()) continue;
            if (p.distanceToSqr(mc.player) > maxDistSq) continue;
            if (!mc.player.hasLineOfSight(p)) continue;
            AABB box = p.getBoundingBox().inflate(0.08);
            drawCornerBrackets(mat, vc, box, 0.020f, lenFrac, r, g, b, 225);
        }
    }

    private static void renderCustomWeather(Matrix4f mat, MultiBufferSource consumers, Camera cam, Minecraft mc) {
        VisualModules.CustomWeather cw = ModuleManager.get().getModule(VisualModules.CustomWeather.class);
        if (cw == null || !cw.isEnabled() || mc.player == null) return;
        String mode = cw.mode.getValue();
        if ("Ясно".equals(mode)) return;
        boolean blizzard = "Метель".equals(mode);
        int count = Math.round((cw.intensity.getValue().floatValue() / 100f) * (blizzard ? 55f : 32f));
        double t = System.currentTimeMillis() * 0.001;
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        VertexConsumer snowVc = consumers.getBuffer(RenderTypes.eyes(TEX_SNOW));
        for (int i = 0; i < count; i++) {
            double seed = i * 17.31;
            double speed = blizzard ? 3.2 : 1.5;
            double fall = ((t * speed + seed) % 12.0);
            double x = px + Math.sin(seed * 2.1) * 9.0 + (blizzard ? (t * 2.4 + i) % 8.0 - 4.0 : Math.sin(t + seed) * 0.7);
            double y = py + 8.0 - fall;
            double z = pz + Math.cos(seed * 3.7) * 9.0;
            float sz = blizzard ? 0.14f : 0.11f;
            drawBillboard(mat, snowVc, cam, (float) x, (float) y, (float) z, sz, 225, 245, 255, blizzard ? 200 : 165);
        }
    }

}
