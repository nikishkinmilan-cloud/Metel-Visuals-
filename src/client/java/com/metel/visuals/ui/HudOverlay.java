package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public final class HudOverlay {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<DamagePopup> DAMAGE_POPUPS = new ArrayList<>();
    private static final List<Long> LEFT_CLICKS = new ArrayList<>();
    private static final Item[] TRACKED_COOLDOWN_ITEMS = {
            Items.ENDER_PEARL,
            Items.CHORUS_FRUIT,
            Items.SHIELD,
            Items.WIND_CHARGE,
            Items.ENCHANTED_GOLDEN_APPLE,
            Items.GOLDEN_APPLE,
            Items.ENDER_EYE,
            Items.SUGAR,
            Items.SNOWBALL
    };
    private static float animatedHp = 20f;
    private static int hitStreak = 0;
    private static long lastHitStreakTime = 0L;
    private static int prevTotemCount = -1;
    private static int totemsUsed = 0;
    private static float prevYaw = 0f;
    private static float prevPitch = 0f;
    private static float motionBlurAlpha = 0f;
    private static float hotbarSlotAnim = 0f;

    private HudOverlay() {
    }

    public static void addDamagePopup(float amount, boolean crit) {
        VisualModules.DamageNumbers dn = ModuleManager.get().getModule(VisualModules.DamageNumbers.class);
        if (dn != null && dn.isEnabled()) {
            float ox = (float) ((Math.random() - 0.5) * 28.0);
            DAMAGE_POPUPS.add(new DamagePopup(String.format(Locale.ROOT, "-%.1f", amount), ox, 0f, crit, System.currentTimeMillis()));
        }
    }

    public static void recordHit(LivingEntity target) {
        VisualModules.HitCounter hc = ModuleManager.get().getModule(VisualModules.HitCounter.class);
        if (hc == null || !hc.isEnabled()) return;
        if (hc.playersOnly.getValue() && !(target instanceof Player)) return;
        hitStreak++;
        lastHitStreakTime = System.currentTimeMillis();
    }

    public static void recordClick() {
        LEFT_CLICKS.add(System.currentTimeMillis());
    }

    private static int getCps() {
        long now = System.currentTimeMillis();
        LEFT_CLICKS.removeIf(t -> now - t > 1000L);
        return LEFT_CLICKS.size();
    }

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        if (!MetelSecurity.isVerified()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        MetelFontRenderer font = MetelFontRenderer.get();
        ModuleManager mm = ModuleManager.get();

        VisualModules.GuiThemeSettings theme = mm.getModule(VisualModules.GuiThemeSettings.class);
        int accent = theme != null ? theme.accentColor.getValue() : 0xFF8B5CF6;
        VisualModules.StreamerMode streamer = mm.getModule(VisualModules.StreamerMode.class);
        boolean streamerOn = streamer != null && streamer.isEnabled();
        boolean editingHud = mc.screen instanceof ClickGuiScreen;

        // Winter / Atmosphere Tint
        VisualModules.WinterTint tint = mm.getModule(VisualModules.WinterTint.class);
        if (tint != null && tint.isEnabled()) {
            int alpha = (int) (tint.coldness.getValue() * 0.85);
            g.fill(0, 0, sw, sh, Render2D.withAlpha(accent, alpha));
        }

        // Frost Vignette
        VisualModules.FrostVignette frost = mm.getModule(VisualModules.FrostVignette.class);
        if (frost != null && frost.isEnabled()) {
            int maxA = (int) (frost.strength.getValue() * 1.3);
            int edge = 24;
            for (int i = 0; i < edge; i++) {
                float t = 1f - (float) i / edge;
                int c = Render2D.withAlpha(accent, Math.round(maxA * t * t));
                g.fill(0, i, sw, i + 1, c);
                g.fill(0, sh - i - 1, sw, sh - i, c);
            }
        }

        // Low HP Effect
        VisualModules.LowHpEffect lowHp = mm.getModule(VisualModules.LowHpEffect.class);
        if (lowHp != null && lowHp.isEnabled()) {
            float hp = mc.player.getHealth();
            if (hp <= lowHp.threshold.getValue().floatValue()) {
                float pulse = (float) (Math.sin(System.currentTimeMillis() * 0.009) * 0.5 + 0.5);
                if (lowHp.redEdges.getValue()) {
                    int maxA = Math.round(55 + pulse * 65);
                    for (int i = 0; i < 22; i++) {
                        float t = 1f - (float) i / 22f;
                        int c = Render2D.withAlpha(0xEF4444, Math.round(maxA * t * t));
                        g.fill(0, i, sw, i + 1, c);
                        g.fill(0, sh - i - 1, sw, sh - i, c);
                    }
                }
                if (lowHp.pulseHeart.getValue()) {
                    String warn = String.format(Locale.ROOT, "⚡ LOW HP: %.1f", hp);
                    font.drawCenteredString(g, warn, sw * 0.5f, sh * 0.5f - 36f, 10f,
                            Render2D.withAlpha(0xEF4444, Math.round(170 + pulse * 85)));
                }
            }
        }

        // Scope Overlay
        VisualModules.ScopeOverlay scope = mm.getModule(VisualModules.ScopeOverlay.class);
        if (scope != null && scope.isEnabled() && mc.player.isUsingItem() && mc.player.getUseItem().is(Items.BOW)) {
            int scCol = scope.color.getValue();
            int a = Math.round(scope.opacity.getValue().floatValue() * 0.9f);
            Render2D.drawRoundedOutline(g, 4f, 4f, sw - 8f, sh - 8f, 12f, 2f, Render2D.withAlpha(scCol, a));
        }

        // In-game Snowfall
        VisualModules.SnowfallEffect snow = mm.getModule(VisualModules.SnowfallEffect.class);
        if (snow != null && snow.isEnabled() && snow.inGameHud.getValue() && mc.screen == null) {
            Render2D.renderSnowfall(g, sw, sh, snow.density.getValue().intValue(), 0.65f);
        }

        // Watermark HUD (Sleek pill with glowing METEL badge)
        VisualModules.WatermarkHud wm = mm.getModule(VisualModules.WatermarkHud.class);
        if (wm != null && wm.isEnabled()) {
            String brand = "METEL";
            StringBuilder stats = new StringBuilder();
            if (wm.showFps.getValue()) stats.append(mc.getFps()).append(" FPS");
            if (wm.showPing.getValue() && mc.getConnection() != null && mc.player != null) {
                var playerInfo = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (playerInfo != null) {
                    if (!stats.isEmpty()) stats.append("  •  ");
                    stats.append(playerInfo.getLatency()).append(" ms");
                }
            }
            if (wm.showTime.getValue()) {
                if (!stats.isEmpty()) stats.append("  •  ");
                stats.append(LocalTime.now().format(TIME_FMT));
            }
            if (wm.showServer.getValue() && !streamerOn && mc.getCurrentServer() != null) {
                if (!stats.isEmpty()) stats.append("  •  ");
                stats.append(mc.getCurrentServer().ip);
            }
            String statStr = stats.toString();
            float brandW = font.getWidth(brand, 9.5f) + 14f;
            float statW = statStr.isEmpty() ? 0f : (font.getWidth(statStr, 9f) + 14f);
            float boxW = brandW + statW + 6f;
            float boxH = 20f;
            HudLayout.WidgetPos wp = HudLayout.get("watermark");
            float x = wp.nx * sw;
            float y = wp.ny * sh;
            HudLayout.updateBounds("watermark", x, y, boxW, boxH);
            if (wm.showBg.getValue()) {
                Render2D.fillRoundedRect(g, x, y, boxW, boxH, 10f, 0xDC0A0B12);
                Render2D.drawRoundedOutline(g, x, y, boxW, boxH, 10f, 1f, 0x1EFFFFFF);
                Render2D.fillRoundedRect(g, x + 2f, y + 2f, brandW, boxH - 4f, 8f, Render2D.withAlpha(accent, 215));
            }
            font.drawCenteredString(g, brand, x + 2f + brandW * 0.5f, y + 5.5f, 9.5f, 0xFFFFFFFF);
            if (!statStr.isEmpty()) {
                font.drawStringWithShadow(g, statStr, x + brandW + 9f, y + 5.5f, 9f, 0xFFE2E8F0);
            }
        }

        // Motion Blur (camera angular velocity edge streaks)
        VisualModules.MotionBlur mb = mm.getModule(VisualModules.MotionBlur.class);
        if (mb != null && mb.isEnabled() && mc.screen == null) {
            float yaw = mc.player.getYRot();
            float pitch = mc.player.getXRot();
            float dy = Math.abs(yaw - prevYaw);
            if (dy > 180f) dy = 360f - dy;
            float dp = Math.abs(pitch - prevPitch);
            prevYaw = yaw;
            prevPitch = pitch;
            float targetBlur = Math.min(1f, (dy + dp) * 0.042f) * (mb.strength.getValue().floatValue() / 100f);
            motionBlurAlpha = Render2D.lerp(motionBlurAlpha, targetBlur, 0.25f);
            if (motionBlurAlpha > 0.03f) {
                int aSide = Math.round(motionBlurAlpha * 72f);
                int edgeW = Math.round(sw * 0.14f);
                g.fillGradient(0, 0, edgeW, Math.round(sh), Render2D.withAlpha(0x091428, aSide), 0x00091428);
                g.fillGradient(Math.round(sw) - edgeW, 0, Math.round(sw), Math.round(sh), 0x00091428, Render2D.withAlpha(0x091428, aSide));
            }
        } else {
            prevYaw = mc.player.getYRot();
            prevPitch = mc.player.getXRot();
            motionBlurAlpha = 0f;
        }

        // Bloom (soft atmospheric screen glow)
        VisualModules.Bloom bloom = mm.getModule(VisualModules.Bloom.class);
        if (bloom != null && bloom.isEnabled()) {
            int bCol = bloom.color.getValue();
            int bA = Math.round((bloom.intensity.getValue().floatValue() / 100f) * 34f);
            int topH = Math.round(sh * 0.16f);
            g.fillGradient(0, 0, Math.round(sw), topH, Render2D.withAlpha(bCol, bA), 0x00000000);
            g.fillGradient(0, Math.round(sh) - topH, Math.round(sw), Math.round(sh), 0x00000000, Render2D.withAlpha(bCol, bA));
        }

        // Custom Crosshair
        VisualModules.RingCrosshair rc = mm.getModule(VisualModules.RingCrosshair.class);
        if (rc != null && rc.isEnabled() && mc.screen == null) {
            float cx = sw * 0.5f;
            float cy = sh * 0.5f;
            float r = rc.radius.getValue().floatValue();
            float thick = rc.thickness.getValue().floatValue();
            float gap = rc.gap.getValue().floatValue();
            boolean showCd = rc.cooldown.getValue();
            float cd = mc.player.getAttackStrengthScale(0f);
            int cCol = rc.color.getValue();
            boolean onTarget = mc.crosshairPickEntity != null;
            int activeCol = onTarget ? 0xFFF8FAFC : cCol;
            String style = rc.style.getValue();

            if ("Крестик".equals(style) || "Динамический".equals(style)) {
                float dynGap = "Динамический".equals(style) ? gap + (1f - cd) * 4.5f : gap;
                float len = Math.max(2f, r * 0.72f);
                Render2D.fillRoundedRect(g, cx - dynGap - len, cy - thick * 0.5f, len, thick, 0.5f, activeCol);
                Render2D.fillRoundedRect(g, cx + dynGap, cy - thick * 0.5f, len, thick, 0.5f, activeCol);
                Render2D.fillRoundedRect(g, cx - thick * 0.5f, cy - dynGap - len, thick, len, 0.5f, activeCol);
                Render2D.fillRoundedRect(g, cx - thick * 0.5f, cy + dynGap, thick, len, 0.5f, activeCol);
                Render2D.drawCircle(g, cx, cy, Math.max(0.9f, thick * 0.75f), 0xFFF8FAFC);
                if (showCd && cd < 0.99f) {
                    float barW = (dynGap + len) * 1.4f;
                    Render2D.fillRoundedRect(g, cx - barW * 0.5f, cy + dynGap + len + 4f, barW, 2f, 1f, 0x551E293B);
                    Render2D.fillRoundedRect(g, cx - barW * 0.5f, cy + dynGap + len + 4f, barW * cd, 2f, 1f, cCol);
                }
            } else if ("Точка".equals(style)) {
                Render2D.drawCircle(g, cx, cy, Math.max(1.5f, thick * 1.15f), activeCol);
                if (showCd && cd < 0.99f) {
                    int segs = 20;
                    int activeSegs = Math.round(segs * cd);
                    for (int i = 0; i < segs; i++) {
                        double ang = (Math.PI * 2.0 * i) / segs - Math.PI * 0.5;
                        float px = cx + (float) Math.cos(ang) * (r * 0.85f);
                        float py = cy + (float) Math.sin(ang) * (r * 0.85f);
                        Render2D.drawCircle(g, px, py, 0.9f, i < activeSegs ? cCol : 0x501E293B);
                    }
                }
            } else {
                int segs = 28;
                int activeSegs = showCd ? Math.round(segs * cd) : segs;
                float dotR = Math.max(0.85f, thick * 0.72f);
                for (int i = 0; i < segs; i++) {
                    double ang = (Math.PI * 2.0 * i) / segs - Math.PI * 0.5;
                    float px = cx + (float) Math.cos(ang) * r;
                    float py = cy + (float) Math.sin(ang) * r;
                    int dotCol = i < activeSegs ? activeCol : 0x601E293B;
                    Render2D.drawCircle(g, px, py, dotR, dotCol);
                }
                Render2D.drawCircle(g, cx, cy, Math.max(1.1f, thick * 0.9f), 0xFFF8FAFC);
            }
        }

        // Target HUD (Obsidian / Compact / Pulse)
        VisualModules.TargetHud th = mm.getModule(VisualModules.TargetHud.class);
        LivingEntity target = WorldVisualsRenderer.getActiveTarget();
        if (th != null && th.isEnabled() && (target != null || editingHud)) {
            String thStyle = th.style.getValue();
            boolean isCompact = "Compact".equals(thStyle);
            boolean isPulse = "Pulse".equals(thStyle);
            float tw = isCompact ? 148f : (isPulse ? 182f : 176f);
            float thH = isCompact ? 34f : 50f;
            HudLayout.WidgetPos wp = HudLayout.get("target_hud");
            float tx = wp.nx * sw;
            float ty = wp.ny * sh;
            HudLayout.updateBounds("target_hud", tx, ty, tw, thH);

            float hp = target != null ? (target.getHealth() + target.getAbsorptionAmount()) : 16.5f;
            float maxHp = target != null ? Math.max(1f, target.getMaxHealth()) : 20f;
            animatedHp = Render2D.lerp(animatedHp, hp, 0.22f);
            float ratio = Math.max(0f, Math.min(1f, animatedHp / maxHp));
            boolean hurt = target != null && target.hurtTime > 0;

            Render2D.fillRoundedGradientVertical(g, tx, ty, tw, thH, 10f,
                    hurt ? 0xE02A0E18 : 0xE00A0B12, hurt ? 0xE01B0A12 : 0xE011121D);
            Render2D.fillRoundedRect(g, tx + tw * 0.25f, ty, tw * 0.5f, 1.5f, 1f,
                    hurt ? 0xFFEF4444 : Render2D.withAlpha(accent, 180));
            Render2D.drawRoundedOutline(g, tx, ty, tw, thH, 10f, 1f,
                    hurt ? 0x90EF4444 : Render2D.withAlpha(accent, editingHud ? 155 : 75));

            if (isPulse) {
                Render2D.drawSoftShadow(g, tx, ty, tw, thH, 10f, 3, 45);
            }
            // Circular Avatar Badge (no squares)
            float avR = isCompact ? 11f : 16f;
            float avCX = tx + (isCompact ? 16f : 22f);
            float avCY = ty + thH * 0.5f;
            Render2D.drawCircle(g, avCX, avCY, avR, Render2D.withAlpha(hurt ? 0xEF4444 : accent, 45));
            Render2D.drawCircle(g, avCX, avCY, avR - 2.2f, Render2D.withAlpha(hurt ? 0xEF4444 : accent, 185));
            String rawName = target == null ? "Target Preview"
                    : ((streamerOn && target instanceof Player) ? "Игрок" : target.getName().getString());
            String initial = rawName.isEmpty() ? "?" : rawName.substring(0, 1).toUpperCase(Locale.ROOT);
            font.drawCenteredString(g, initial, avCX, avCY - (isCompact ? 4f : 5f), isCompact ? 9.5f : 12f, 0xFFFFFFFF);

            float textX = tx + (isCompact ? 33f : 45f);
            font.drawStringWithShadow(g, font.trimToWidth(rawName, tw - (isCompact ? 70f : 88f), isCompact ? 8.8f : 9.5f), textX, ty + (isCompact ? 5.5f : 7f), isCompact ? 8.8f : 9.5f, 0xFFF8FAFC);

            String distStr = target != null ? String.format(Locale.ROOT, "%.1fm", mc.player.distanceTo(target)) : "3.2m";
            float distW = font.getWidth(distStr, 8.0f);
            font.drawString(g, distStr, tx + tw - 8f - distW, ty + (isCompact ? 6f : 8f), 8.0f, 0xFF94A3B8);

            // Smooth HP Bar (color shifts by health ratio)
            float barX = textX;
            float barY = ty + (isCompact ? 20f : 23f);
            float barW = tw - (isCompact ? 42f : 54f);
            int barCol = ratio > 0.55f ? accent : (ratio > 0.28f ? 0xFFF59E0B : 0xFFEF4444);
            Render2D.fillRoundedRect(g, barX, barY, barW, isCompact ? 4.5f : 6f, 2.5f, 0xFF1A1B2A);
            Render2D.fillRoundedRect(g, barX, barY, Math.max(5f, barW * ratio), isCompact ? 4.5f : 6f, 2.5f, barCol);

            if (!isCompact) {
                String hpStr = String.format(Locale.ROOT, "%.1f HP", hp);
                font.drawString(g, hpStr, textX, ty + 33.5f, 8.2f, 0xFFE2E8F0);
            }

            if (target != null) {
                float ax = tx + tw - 18f;
                EquipmentSlot[] aSlots = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
                for (EquipmentSlot slot : aSlots) {
                    ItemStack st = target.getItemBySlot(slot);
                    if (!st.isEmpty()) {
                        g.pose().pushMatrix();
                        g.pose().translate(ax, ty + 31f);
                        g.pose().scale(0.65f, 0.65f);
                        g.renderItem(st, 0, 0);
                        g.pose().popMatrix();
                        ax -= 11f;
                    }
                }
            }
        }

        // Hit Counter HUD
        VisualModules.HitCounter hc = mm.getModule(VisualModules.HitCounter.class);
        if (hc != null && hc.isEnabled()) {
            if (System.currentTimeMillis() - lastHitStreakTime > 6000L && !editingHud) {
                hitStreak = 0;
            }
            if (hitStreak > 0 || editingHud) {
                int col = hc.color.getValue();
                String label = "⚡ Combo: " + (editingHud && hitStreak == 0 ? 5 : hitStreak);
                float w = font.getWidth(label, 9f) + 16f;
                HudLayout.WidgetPos wp = HudLayout.get("hit_counter");
                float x = wp.nx * sw;
                float y = wp.ny * sh;
                HudLayout.updateBounds("hit_counter", x, y, w, 18f);
                Render2D.fillRoundedRect(g, x, y, w, 18f, 5f, 0xCC0D0D14);
                Render2D.drawRoundedOutline(g, x, y, w, 18f, 5f, 1f, Render2D.withAlpha(col, 110));
                font.drawStringWithShadow(g, label, x + 8f, y + 4.5f, 9f, 0xFFF8FAFC);
            }
        }

        // Cooldowns HUD
        VisualModules.CooldownsHud cdHud = mm.getModule(VisualModules.CooldownsHud.class);
        if (cdHud != null && cdHud.isEnabled()) {
            ItemCooldowns cooldowns = mc.player.getCooldowns();
            HudLayout.WidgetPos wp = HudLayout.get("cooldowns");
            float x = wp.nx * sw;
            float cy = wp.ny * sh;
            float startY = cy;
            float w = 108f;
            int shown = 0;
            for (Item item : TRACKED_COOLDOWN_ITEMS) {
                ItemStack stack = new ItemStack(item);
                float pct = cooldowns.getCooldownPercent(stack, 0f);
                if (pct > 0.01f) {
                    String label = stack.getHoverName().getString();
                    String pctStr = Math.round(pct * 100f) + "%";
                    Render2D.fillRoundedRect(g, x, cy, w, 18f, 5f, 0xCC0D0D14);
                    Render2D.fillRoundedRect(g, x, cy + 15f, w * pct, 3f, 1.5f, accent);
                    font.drawString(g, font.trimToWidth(label, 68f, 8f), x + 6f, cy + 4f, 8f, 0xFFE2E8F0);
                    font.drawString(g, pctStr, x + w - font.getWidth(pctStr, 8f) - 5f, cy + 4f, 8f, accent);
                    cy += 21f;
                    shown++;
                }
            }
            if (shown == 0 && editingHud) {
                Render2D.fillRoundedRect(g, x, cy, w, 18f, 5f, 0xCC0D0D14);
                Render2D.drawRoundedOutline(g, x, cy, w, 18f, 5f, 1f, Render2D.withAlpha(accent, 90));
                font.drawString(g, "Cooldowns", x + 6f, cy + 4.5f, 8f, 0xFF94A3B8);
                shown = 1;
            }
            if (shown > 0) {
                HudLayout.updateBounds("cooldowns", x, startY, w, shown * 20f);
            }
        }

        // Coords HUD
        VisualModules.CoordsHud coords = mm.getModule(VisualModules.CoordsHud.class);
        if (coords != null && coords.isEnabled()) {
            String line = streamerOn
                    ? "XYZ: Скрыто (Streamer)"
                    : String.format("XYZ: %d, %d, %d",
                    (int) Math.floor(mc.player.getX()),
                    (int) Math.floor(mc.player.getY()),
                    (int) Math.floor(mc.player.getZ()))
                    + (coords.showDirection.getValue() ? " • " + mc.player.getDirection().name() : "");
            float w = font.getWidth(line, 8.8f) + 14f;
            HudLayout.WidgetPos wp = HudLayout.get("coords");
            float x = wp.nx * sw;
            float y = wp.ny * sh;
            HudLayout.updateBounds("coords", x, y, w, 17f);
            Render2D.fillRoundedRect(g, x, y, w, 17f, 5f, 0xCC0D0D14);
            Render2D.drawRoundedOutline(g, x, y, w, 17f, 5f, 1f, Render2D.withAlpha(accent, 90));
            font.drawStringWithShadow(g, line, x + 7f, y + 4f, 8.8f, 0xFFE2E8F0);
        }

        // Saturation HUD
        VisualModules.SaturationHud satHud = mm.getModule(VisualModules.SaturationHud.class);
        if (satHud != null && satHud.isEnabled()) {
            float sat = mc.player.getFoodData().getSaturationLevel();
            float ratio = Math.max(0f, Math.min(1f, sat / 20f));
            String label = String.format(Locale.ROOT, "Насыщ: %.1f", sat);
            float w = 88f;
            HudLayout.WidgetPos wp = HudLayout.get("saturation");
            float x = wp.nx * sw;
            float y = wp.ny * sh;
            HudLayout.updateBounds("saturation", x, y, w, 18f);
            Render2D.fillRoundedRect(g, x, y, w, 18f, 5f, 0xCC0D0D14);
            Render2D.drawRoundedOutline(g, x, y, w, 18f, 5f, 1f, Render2D.withAlpha(accent, 80));
            Render2D.fillRoundedRect(g, x + 5f, y + 13f, (w - 10f) * ratio, 2.5f, 1f, 0xFFFBBF24);
            font.drawString(g, label, x + 6f, y + 3f, 8f, 0xFFE2E8F0);
        }

        // Totem Bar HUD
        VisualModules.TotemBarHud totemHud = mm.getModule(VisualModules.TotemBarHud.class);
        if (totemHud != null && totemHud.isEnabled()) {
            int totems = 0;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                ItemStack st = mc.player.getInventory().getItem(i);
                if (st.is(Items.TOTEM_OF_UNDYING)) totems += st.getCount();
            }
            if (totems > 0 || editingHud) {
                HudLayout.WidgetPos wp = HudLayout.get("totem_bar");
                float tx = wp.nx * sw;
                float ty = wp.ny * sh;
                HudLayout.updateBounds("totem_bar", tx, ty, 36f, 19f);
                Render2D.fillRoundedRect(g, tx, ty, 36f, 19f, 5f, 0xCC0D0D14);
                Render2D.drawRoundedOutline(g, tx, ty, 36f, 19f, 5f, 1f, Render2D.withAlpha(accent, 95));
                g.renderItem(new ItemStack(Items.TOTEM_OF_UNDYING), Math.round(tx + 2f), Math.round(ty + 1f));
                font.drawStringWithShadow(g, String.valueOf(totems), tx + 20f, ty + 5.5f, 8.5f, 0xFFFDE047);
            }
        }

        // Inventory HUD
        VisualModules.InventoryHud invHud = mm.getModule(VisualModules.InventoryHud.class);
        if (invHud != null && invHud.isEnabled()) {
            float iw = 9 * 17f + 8f;
            float ih = 3 * 17f + 8f;
            HudLayout.WidgetPos wp = HudLayout.get("inventory");
            float ix = wp.nx * sw;
            float iy = wp.ny * sh;
            HudLayout.updateBounds("inventory", ix, iy, iw, ih);
            int bgA = Math.round(invHud.opacity.getValue().floatValue() * 2.2f);
            Render2D.fillRoundedRect(g, ix, iy, iw, ih, 7f, Render2D.withAlpha(0x0D0D14, bgA));
            Render2D.drawRoundedOutline(g, ix, iy, iw, ih, 7f, 1f, Render2D.withAlpha(accent, 95));
            for (int slot = 9; slot < 36; slot++) {
                int col = (slot - 9) % 9;
                int row = (slot - 9) / 9;
                int sx = Math.round(ix + 4f + col * 17f);
                int sy = Math.round(iy + 4f + row * 17f);
                g.fill(sx, sy, sx + 15, sy + 15, 0x351E293B);
                ItemStack st = mc.player.getInventory().getItem(slot);
                if (!st.isEmpty()) {
                    g.renderItem(st, sx, sy);
                }
            }
        }

        // ArrayList / HotKeys HUD
        VisualModules.ArrayListHud arr = mm.getModule(VisualModules.ArrayListHud.class);
        if (arr != null && arr.isEnabled()) {
            float px = 8.8f;
            List<Module> active = mm.getModules().stream()
                    .filter(Module::isEnabled)
                    .sorted(Comparator.comparingDouble((Module m) -> -font.getWidth(m.getName(), px)))
                    .limit(12)
                    .toList();

            HudLayout.WidgetPos wp = HudLayout.get("arraylist");
            float baseX = wp.nx * sw;
            float curY = wp.ny * sh;
            float maxW = 85f;
            for (int idx = 0; idx < active.size(); idx++) {
                Module m = active.get(idx);
                String name = m.getName();
                float w = font.getWidth(name, px) + 12f;
                maxW = Math.max(maxW, w);
                float h = 14f;
                float x = Math.min(sw - w - 6f, baseX);
                int rowAccent = Render2D.lerpColor(accent, 0xFFE2E8F0, (idx % 6) / 6f);
                if (arr.showBg.getValue()) {
                    Render2D.fillRoundedRect(g, x, curY, w, h, 4f, 0xB80D0D14);
                }
                Render2D.fillRoundedRect(g, x + w - 2f, curY + 2f, 2f, h - 4f, 1f, rowAccent);
                font.drawStringWithShadow(g, name, x + 5f, curY + 2.5f, px, 0xFFE2E8F0);
                curY += h + 2f;
            }
            HudLayout.updateBounds("arraylist", Math.min(sw - maxW - 6f, baseX), wp.ny * sh, maxW, Math.max(18f, active.size() * 16f));
        }

        // Keystrokes HUD
        VisualModules.KeystrokesHud ks = mm.getModule(VisualModules.KeystrokesHud.class);
        if (ks != null && ks.isEnabled()) {
            HudLayout.WidgetPos wp = HudLayout.get("keystrokes");
            float baseX = wp.nx * sw;
            float baseY = wp.ny * sh;
            float keySize = 18f;
            float gap = 2.5f;
            float fullW = keySize * 3f + gap * 2f;
            float totalH = ks.showMouse.getValue() ? (keySize * 2f + gap * 2f + 15f) : (keySize * 2f + gap);
            HudLayout.updateBounds("keystrokes", baseX, baseY, fullW, totalH);

            drawKey(g, font, "W", baseX + keySize + gap, baseY, keySize, keySize, mc.options.keyUp.isDown(), accent);
            drawKey(g, font, "A", baseX, baseY + keySize + gap, keySize, keySize, mc.options.keyLeft.isDown(), accent);
            drawKey(g, font, "S", baseX + keySize + gap, baseY + keySize + gap, keySize, keySize, mc.options.keyDown.isDown(), accent);
            drawKey(g, font, "D", baseX + (keySize + gap) * 2f, baseY + keySize + gap, keySize, keySize, mc.options.keyRight.isDown(), accent);

            if (ks.showMouse.getValue()) {
                float mouseW = (fullW - gap) * 0.5f;
                float mouseY = baseY + (keySize + gap) * 2f;
                String lmbLabel = ks.showCps.getValue() ? (getCps() + " CPS") : "LMB";
                drawKey(g, font, lmbLabel, baseX, mouseY, mouseW, 15f, mc.options.keyAttack.isDown(), accent);
                drawKey(g, font, "RMB", baseX + mouseW + gap, mouseY, mouseW, 15f, mc.options.keyUse.isDown(), accent);
            }
        }

        // Armor & Potions HUD
        VisualModules.ArmorPotionsHud ap = mm.getModule(VisualModules.ArmorPotionsHud.class);
        if (ap != null && ap.isEnabled()) {
            float ax = sw * 0.5f + 98f;
            float ay = sh - 22f;
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (EquipmentSlot slot : slots) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    g.renderItem(stack, Math.round(ax), Math.round(ay));
                    ax += 17f;
                }
            }

            float py = sh - 68f;
            for (MobEffectInstance eff : mc.player.getActiveEffects()) {
                String label = eff.getEffect().value().getDisplayName().getString() + " " + (eff.getDuration() / 20) + "s";
                float lw = font.getWidth(label, 8.5f) + 10f;
                Render2D.fillRoundedRect(g, 8f, py, lw, 15f, 4f, 0xB80D0D14);
                font.drawString(g, label, 13f, py + 3.5f, 8.5f, 0xFFE2E8F0);
                py -= 18f;
            }
        }

        // Armor Notifier
        VisualModules.ArmorNotifier armorNotif = mm.getModule(VisualModules.ArmorNotifier.class);
        if (armorNotif != null && armorNotif.isEnabled()) {
            int minPct = 101;
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (EquipmentSlot slot : slots) {
                ItemStack st = mc.player.getItemBySlot(slot);
                if (!st.isEmpty() && st.isDamageableItem() && st.getMaxDamage() > 0) {
                    int pct = Math.round(100f * (st.getMaxDamage() - st.getDamageValue()) / st.getMaxDamage());
                    if (pct < minPct) minPct = pct;
                }
            }
            if (minPct <= armorNotif.durabilityPct.getValue().intValue()) {
                String warn = "⚠ Броня: " + minPct + "%";
                float ww = font.getWidth(warn, 9f) + 14f;
                Render2D.fillRoundedRect(g, sw * 0.5f - ww * 0.5f, sh - 66f, ww, 16f, 8f, 0xD0280B12);
                Render2D.drawRoundedOutline(g, sw * 0.5f - ww * 0.5f, sh - 66f, ww, 16f, 8f, 1f, 0xFFEF4444);
                font.drawCenteredString(g, warn, sw * 0.5f, sh - 62f, 9f, 0xFFFCA5A5);
            }
        }

        // Healing Helper
        VisualModules.HealingHelper heal = mm.getModule(VisualModules.HealingHelper.class);
        if (heal != null && heal.isEnabled() && mc.player.getHealth() <= heal.hpThreshold.getValue().floatValue()) {
            String hMsg = "+ Мало HP (" + String.format(Locale.ROOT, "%.1f", mc.player.getHealth()) + ") — хилься!";
            float hw = font.getWidth(hMsg, 9f) + 14f;
            Render2D.fillRoundedRect(g, sw * 0.5f - hw * 0.5f, sh - 85f, hw, 16f, 8f, 0xD00D1B18);
            Render2D.drawRoundedOutline(g, sw * 0.5f - hw * 0.5f, sh - 85f, hw, 16f, 8f, 1f, 0xFF22C55E);
            font.drawCenteredString(g, hMsg, sw * 0.5f, sh - 81f, 9f, 0xFF86EFAC);
        }

        // Totem Tracker
        VisualModules.TotemTracker totTrack = mm.getModule(VisualModules.TotemTracker.class);
        if (totTrack != null && totTrack.isEnabled()) {
            int curTotems = 0;
            if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) curTotems++;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                if (mc.player.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) {
                    curTotems += mc.player.getInventory().getItem(i).getCount();
                }
            }
            if (prevTotemCount >= 0 && curTotems < prevTotemCount) {
                totemsUsed += (prevTotemCount - curTotems);
            }
            prevTotemCount = curTotems;
            if (totemsUsed > 0 || curTotems > 0) {
                String tMsg = "❄ Тотемы: " + curTotems + (totemsUsed > 0 ? (" • Потрачено: " + totemsUsed) : "");
                float tw = font.getWidth(tMsg, 8.5f) + 12f;
                Render2D.fillRoundedRect(g, 8f, sh - 22f, tw, 15f, 7.5f, 0xCC0D0D14);
                font.drawString(g, tMsg, 14f, sh - 18.5f, 8.5f, 0xFFE2E8F0);
            }
        }

        // ShiftTab Ping & FPS Pill when Tab is held
        VisualModules.ShiftTab shiftTab = mm.getModule(VisualModules.ShiftTab.class);
        if (shiftTab != null && shiftTab.isEnabled() && mc.options.keyPlayerList.isDown() && shiftTab.numericPing.getValue()) {
            int ping = 0;
            if (mc.getConnection() != null && mc.player != null) {
                var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (info != null) ping = info.getLatency();
            }
            String tabStr = "METEL  •  " + mc.getFps() + " FPS  •  " + ping + " ms";
            float tw = font.getWidth(tabStr, 9f) + 16f;
            Render2D.fillRoundedRect(g, sw * 0.5f - tw * 0.5f, 6f, tw, 16f, 8f, 0xDD0B0B12);
            Render2D.drawRoundedOutline(g, sw * 0.5f - tw * 0.5f, 6f, tw, 16f, 8f, 1f, Render2D.withAlpha(accent, 140));
            font.drawCenteredString(g, tabStr, sw * 0.5f, 10f, 9f, 0xFFF8FAFC);
        }

        // Shulker Preview (when holding a shulker box)
        VisualModules.ShulkerPreview shulk = mm.getModule(VisualModules.ShulkerPreview.class);
        if (shulk != null && shulk.isEnabled()) {
            ItemStack main = mc.player.getMainHandItem();
            if (main.getItem().toString().contains("shulker_box")) {
                var container = main.get(net.minecraft.core.component.DataComponents.CONTAINER);
                if (container != null) {
                    int nonEmpty = 0;
                    for (ItemStack s : container.nonEmptyItems()) nonEmpty++;
                    String sMsg = "◈ Шалкер: " + nonEmpty + " предмет(ов)";
                    float swBox = font.getWidth(sMsg, 8.5f) + 14f;
                    Render2D.fillRoundedRect(g, sw * 0.5f - swBox * 0.5f, sh * 0.5f + 34f, swBox, 16f, 8f, 0xCC0D0D14);
                    font.drawCenteredString(g, sMsg, sw * 0.5f, sh * 0.5f + 38f, 8.5f, accent);
                }
            }
        }

        // Mace Helper
        VisualModules.MaceHelper mace = mm.getModule(VisualModules.MaceHelper.class);
        if (mace != null && mace.isEnabled() && mc.player.getMainHandItem().is(Items.MACE)) {
            double fall = mc.player.fallDistance;
            boolean ready = fall >= mace.minHeight.getValue();
            String msg = String.format(Locale.ROOT, "★ Булава: %.1fm", fall);
            float w = font.getWidth(msg, 8.5f) + 12f;
            Render2D.fillRoundedRect(g, sw * 0.5f - w * 0.5f, sh * 0.5f + 16f, w, 15f, 4f, 0xCC0D0D14);
            font.drawCenteredString(g, msg, sw * 0.5f, sh * 0.5f + 19.5f, 8.5f, ready ? 0xFF22C55E : 0xFF94A3B8);
        }

        // Damage Popups
        if (!DAMAGE_POPUPS.isEmpty()) {
            long now = System.currentTimeMillis();
            Iterator<DamagePopup> it = DAMAGE_POPUPS.iterator();
            while (it.hasNext()) {
                DamagePopup p = it.next();
                float age = (now - p.time) / 850f;
                if (age >= 1f) {
                    it.remove();
                    continue;
                }
                int alpha = Math.round(255 * (1f - age));
                int col = Render2D.withAlpha(p.crit ? accent : 0xF8FAFC, alpha);
                font.drawCenteredString(g, p.text, sw * 0.5f + p.ox, sh * 0.5f - 18f - age * 26f, p.crit ? 11f : 9.5f, col);
            }
        }

        // Custom Hotbar (smooth winter accent indicator along the hotbar)
        VisualModules.CustomHotbarHud chb = mm.getModule(VisualModules.CustomHotbarHud.class);
        if (chb != null && chb.isEnabled() && mc.screen == null) {
            int sel = mc.player.getInventory().getSelectedSlot();
            hotbarSlotAnim = chb.smoothSelector.getValue() ? Render2D.lerp(hotbarSlotAnim, sel, 0.28f) : sel;
            float hbW = 182f;
            float hbX = sw * 0.5f - hbW * 0.5f;
            float hbY = sh - 22f;
            Render2D.drawRoundedOutline(g, hbX - 1f, hbY - 1f, hbW + 2f, 23f, 5f, 1f, Render2D.withAlpha(accent, 95));
            float selX = hbX + hotbarSlotAnim * 20f;
            Render2D.fillRoundedRect(g, selX + 2f, hbY + 19.5f, 18f, 2f, 1f, accent);
        }

        // Notifications (slide-in bottom-right toasts)
        VisualModules.NotificationsHud nh = mm.getModule(VisualModules.NotificationsHud.class);
        if (nh != null && nh.isEnabled()) {
            List<NotificationManager.Entry> notifs = NotificationManager.snapshot();
            long now = System.currentTimeMillis();
            float ny = sh - 34f;
            for (int i = notifs.size() - 1; i >= 0; i--) {
                NotificationManager.Entry e = notifs.get(i);
                long age = now - e.createdAt;
                boolean out = age > e.durationMs;
                e.anim = Render2D.lerp(e.anim, out ? 0f : 1f, 0.24f);
                if (e.anim < 0.03f && out) continue;

                String state = e.enabled ? "Включено" : "Выключено";
                String txt = e.title + " • " + state;
                float nw = Math.max(124f, font.getWidth(txt, 8.8f) + 26f);
                float nhH = 22f;
                float nx = sw - 12f - nw * e.anim;
                int a = Math.round(225 * e.anim);
                Render2D.fillRoundedRect(g, nx, ny, nw, nhH, 6f, Render2D.withAlpha(0x0B101B, a));
                Render2D.drawRoundedOutline(g, nx, ny, nw, nhH, 6f, 1f, Render2D.withAlpha(e.enabled ? accent : 0xEF4444, Math.round(135 * e.anim)));
                Render2D.fillRoundedRect(g, nx + 5f, ny + 5f, 2.5f, nhH - 10f, 1.2f, Render2D.withAlpha(e.enabled ? accent : 0xEF4444, Math.round(255 * e.anim)));
                font.drawString(g, txt, nx + 12f, ny + 6.5f, 8.8f, Render2D.withAlpha(0xF8FAFC, Math.round(255 * e.anim)));
                ny -= (nhH + 5f) * e.anim;
            }
        }

        // Arrows HUD (indicators around crosshair pointing to nearby players/mobs)
        VisualModules.ArrowsHud arrows = mm.getModule(VisualModules.ArrowsHud.class);
        if (arrows != null && arrows.isEnabled() && mc.level != null) {
            float rad = arrows.radius.getValue().floatValue();
            int aCol = arrows.color.getValue();
            boolean onlyPlayers = arrows.playersOnly.getValue();
            float cx = sw * 0.5f;
            float cy = sh * 0.5f;
            float pYaw = mc.player.getYRot();
            for (var ent : mc.level.entitiesForRendering()) {
                if (ent == mc.player || !(ent instanceof LivingEntity living) || !living.isAlive()) continue;
                if (onlyPlayers && !(ent instanceof Player)) continue;
                double dx = ent.getX() - mc.player.getX();
                double dz = ent.getZ() - mc.player.getZ();
                double distSq = dx * dx + dz * dz;
                if (distSq < 1.0 || distSq > 64.0 * 64.0) continue;
                double angleTo = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
                double rel = Math.toRadians(angleTo - pYaw);
                float ax = cx + (float) Math.sin(rel) * rad;
                float ay = cy - (float) Math.cos(rel) * rad;
                Render2D.fillRoundedRect(g, ax - 3f, ay - 3f, 6f, 6f, 3f, Render2D.withAlpha(aCol, 230));
                Render2D.fillRoundedRect(g, ax - 1.5f, ay - 1.5f, 3f, 3f, 1.5f, 0xFFFFFFFF);
            }
        }

        // Armor HUD (with durability %)
        VisualModules.ArmorHud armorHud = mm.getModule(VisualModules.ArmorHud.class);
        if (armorHud != null && armorHud.isEnabled()) {
            EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
            String[] names = { "Шлем", "Нагр.", "Понож.", "Ботин." };
            float ax = 12f;
            float ay = sh - 92f;
            for (int i = 0; i < slots.length; i++) {
                ItemStack st = mc.player.getItemBySlot(slots[i]);
                if (st.isEmpty()) continue;
                int max = st.getMaxDamage();
                int pct = max > 0 ? Math.max(0, Math.round((1f - (float) st.getDamageValue() / max) * 100f)) : 100;
                String line = armorHud.showPercent.getValue() ? names[i] + " " + pct + "%" : names[i];
                float lw = Math.max(58f, font.getWidth(line, 8.5f) + 12f);
                Render2D.fillRoundedRect(g, ax, ay, lw, 16f, 5f, 0xC40B1525);
                Render2D.drawRoundedOutline(g, ax, ay, lw, 16f, 5f, 1f, Render2D.withAlpha(accent, 95));
                int pCol = pct > 50 ? 0xFF7DD3FC : (pct > 25 ? 0xFFFBBF24 : 0xFFF87171);
                font.drawString(g, line, ax + 6f, ay + 4f, 8.5f, pCol);
                ay += 19f;
            }
        }

        // Potion Effects HUD
        VisualModules.PotionEffectsHud potHud = mm.getModule(VisualModules.PotionEffectsHud.class);
        if (potHud != null && potHud.isEnabled() && !mc.player.getActiveEffects().isEmpty()) {
            float px = sw - 132f;
            float py = 12f;
            for (MobEffectInstance eff : mc.player.getActiveEffects()) {
                int sec = Math.max(0, eff.getDuration() / 20);
                String tStr = String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60);
                String name = eff.getEffect().value().getDisplayName().getString() + " " + tStr;
                float lw = Math.max(118f, font.getWidth(name, 8.5f) + 14f);
                Render2D.fillRoundedRect(g, sw - 12f - lw, py, lw, 17f, 5f, 0xC80B1525);
                Render2D.drawRoundedOutline(g, sw - 12f - lw, py, lw, 17f, 5f, 1f, Render2D.withAlpha(accent, 95));
                font.drawString(g, name, sw - 12f - lw + 7f, py + 4.5f, 8.5f, 0xFFE0F2FE);
                py += 20f;
            }
        }

        // Hand edit status pill (actual 3D highlight is rendered directly on the 3D hand in ItemInHandRendererMixin)
        int handEdit = HudLayout.getActiveHandEdit();
        if (handEdit != 0 && (mc.screen instanceof ChatScreen || editingHud)) {
            VisualModules.CustomHand ch = mm.getModule(VisualModules.CustomHand.class);
            boolean isRight = handEdit == 1;
            double sc = ch != null ? (isRight ? ch.rightScale.getValue() : ch.leftScale.getValue()) : 1.0;
            String lbl = (isRight ? "Правая рука" : "Левая рука") + String.format(Locale.ROOT, " • %.2fx • ЛКМ: двигать • ПКМ: вращать • Колесо: размер • R: сброс", sc);
            float lw = font.getWidth(lbl, 8.5f) + 16f;
            float px = sw * 0.5f - lw * 0.5f;
            float py = sh - 52f;
            Render2D.fillRoundedRect(g, px, py, lw, 15f, 7.5f, 0xD80A0B12);
            Render2D.drawRoundedOutline(g, px, py, lw, 15f, 7.5f, 1f, Render2D.withAlpha(accent, 145));
            font.drawCenteredString(g, lbl, sw * 0.5f, py + 4f, 8.5f, 0xFFF8FAFC);
        }
    }

    private static void drawKey(GuiGraphics g, MetelFontRenderer font, String label, float x, float y, float w, float h, boolean down, int accent) {
        int bg = down ? Render2D.withAlpha(accent, 195) : 0xCC0D0D14;
        int border = down ? 0xFFF8FAFC : Render2D.withAlpha(accent, 85);
        int textCol = down ? 0xFF071120 : 0xFFE2E8F0;

        Render2D.fillRoundedRect(g, x, y, w, h, 4f, bg);
        Render2D.drawRoundedOutline(g, x, y, w, h, 4f, 1f, border);
        font.drawCenteredString(g, label, x + w * 0.5f, y + (h - 8f) * 0.5f, 8f, textCol);
    }

    private record DamagePopup(String text, float ox, float oy, boolean crit, long time) {
    }
}
