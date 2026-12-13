package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.impl.VisualModules;
import com.metel.visuals.security.MetelSecurity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
    private static final Item[] TRACKED_COOLDOWN_ITEMS = {
            Items.ENDER_PEARL,
            Items.CHORUS_FRUIT,
            Items.SHIELD,
            Items.WIND_CHARGE,
            Items.ENCHANTED_GOLDEN_APPLE,
            Items.GOLDEN_APPLE
    };
    private static float animatedHp = 20f;

    private HudOverlay() {
    }

    public static void addDamagePopup(float amount, boolean crit) {
        VisualModules.DamageNumbers dn = ModuleManager.get().getModule(VisualModules.DamageNumbers.class);
        if (dn == null || !dn.isEnabled()) return;
        float ox = (float) ((Math.random() - 0.5) * 28.0);
        DAMAGE_POPUPS.add(new DamagePopup(String.format(Locale.ROOT, "-%.1f", amount), ox, 0f, crit, System.currentTimeMillis()));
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
        int accent = theme != null ? theme.accentColor.getValue() : 0xFF38BDF8;
        VisualModules.StreamerMode streamer = mm.getModule(VisualModules.StreamerMode.class);
        boolean streamerOn = streamer != null && streamer.isEnabled();

        // Winter Tint
        VisualModules.WinterTint tint = mm.getModule(VisualModules.WinterTint.class);
        if (tint != null && tint.isEnabled()) {
            int alpha = (int) (tint.coldness.getValue() * 0.85);
            g.fill(0, 0, sw, sh, Render2D.withAlpha(0x38BDF8, alpha));
        }

        // Frost Vignette
        VisualModules.FrostVignette frost = mm.getModule(VisualModules.FrostVignette.class);
        if (frost != null && frost.isEnabled()) {
            int maxA = (int) (frost.strength.getValue() * 1.3);
            int edge = 24;
            for (int i = 0; i < edge; i++) {
                float t = 1f - (float) i / edge;
                int c = Render2D.withAlpha(0xBAE6FD, Math.round(maxA * t * t));
                g.fill(0, i, sw, i + 1, c);
                g.fill(0, sh - i - 1, sw, sh - i, c);
            }
        }

        // In-game Snowfall
        VisualModules.SnowfallEffect snow = mm.getModule(VisualModules.SnowfallEffect.class);
        if (snow != null && snow.isEnabled() && snow.inGameHud.getValue() && mc.screen == null) {
            Render2D.renderSnowfall(g, sw, sh, snow.density.getValue().intValue(), 0.65f);
        }

        // Watermark HUD
        VisualModules.WatermarkHud wm = mm.getModule(VisualModules.WatermarkHud.class);
        if (wm != null && wm.isEnabled()) {
            StringBuilder info = new StringBuilder("❄ METEL");
            if (wm.showFps.getValue()) {
                info.append("  •  ").append(mc.getFps()).append(" FPS");
            }
            if (wm.showTime.getValue()) {
                info.append("  •  ").append(LocalTime.now().format(TIME_FMT));
            }
            String text = info.toString();
            float textW = font.getWidth(text, 9.5f);
            float boxW = textW + 16f;
            float boxH = 18f;
            Render2D.fillRoundedGradientVertical(g, 8f, 8f, boxW, boxH, 6f, 0xD80B1324, 0xD8111E36);
            Render2D.drawRoundedOutline(g, 8f, 8f, boxW, boxH, 6f, 1f, Render2D.withAlpha(accent, 140));
            font.drawStringWithShadow(g, text, 16f, 12.5f, 9.5f, 0xFFF0F9FF);
        }

        // Ring Crosshair
        VisualModules.RingCrosshair rc = mm.getModule(VisualModules.RingCrosshair.class);
        if (rc != null && rc.isEnabled() && mc.screen == null) {
            float cx = sw * 0.5f;
            float cy = sh * 0.5f;
            float r = rc.radius.getValue().floatValue();
            float cd = mc.player.getAttackStrengthScale(0f);
            int segs = 24;
            int activeSegs = Math.round(segs * cd);
            for (int i = 0; i < segs; i++) {
                double ang = (Math.PI * 2.0 * i) / segs - Math.PI * 0.5;
                float px = cx + (float) Math.cos(ang) * r;
                float py = cy + (float) Math.sin(ang) * r;
                int dotCol = i < activeSegs ? accent : 0x601E293B;
                Render2D.drawCircle(g, px, py, 1.1f, dotCol);
            }
            Render2D.drawCircle(g, cx, cy, 1.3f, 0xFFF0F9FF);
        }

        // Target HUD
        VisualModules.TargetHud th = mm.getModule(VisualModules.TargetHud.class);
        LivingEntity target = WorldVisualsRenderer.getActiveTarget();
        if (th != null && th.isEnabled() && target != null) {
            float tw = 148f;
            float thH = 42f;
            float tx = sw * 0.5f + 22f;
            float ty = sh * 0.5f + 16f;

            float hp = target.getHealth() + target.getAbsorptionAmount();
            float maxHp = Math.max(1f, target.getMaxHealth());
            animatedHp = Render2D.lerp(animatedHp, hp, 0.2f);
            float ratio = Math.max(0f, Math.min(1f, animatedHp / maxHp));

            Render2D.fillRoundedGradientVertical(g, tx, ty, tw, thH, 8f, 0xDC0A1324, 0xDC101D34);
            Render2D.drawRoundedOutline(g, tx, ty, tw, thH, 8f, 1f, Render2D.withAlpha(accent, 155));

            String rawName = (streamerOn && target instanceof Player) ? "Игрок" : target.getName().getString();
            String tName = font.trimToWidth(rawName, tw - 48f, 9.5f);
            font.drawStringWithShadow(g, tName, tx + 9f, ty + 7f, 9.5f, 0xFFF0F9FF);

            String distStr = String.format(Locale.ROOT, "%.1fm", mc.player.distanceTo(target));
            float distW = font.getWidth(distStr, 8.5f);
            font.drawString(g, distStr, tx + tw - 9f - distW, ty + 8f, 8.5f, 0xFF94A3B8);

            float barX = tx + 9f;
            float barY = ty + 23f;
            float barW = tw - 18f;
            Render2D.fillRoundedRect(g, barX, barY, barW, 6f, 3f, 0xFF1E293B);
            Render2D.fillRoundedRect(g, barX, barY, Math.max(6f, barW * ratio), 6f, 3f, accent);

            String hpStr = String.format(Locale.ROOT, "%.1f HP", hp);
            font.drawString(g, hpStr, tx + 9f, ty + 31.5f, 8f, 0xFFBAE6FD);
        }

        // Cooldowns HUD
        VisualModules.CooldownsHud cdHud = mm.getModule(VisualModules.CooldownsHud.class);
        if (cdHud != null && cdHud.isEnabled()) {
            ItemCooldowns cooldowns = mc.player.getCooldowns();
            float cy = sh * 0.5f - 28f;
            for (Item item : TRACKED_COOLDOWN_ITEMS) {
                ItemStack stack = new ItemStack(item);
                float pct = cooldowns.getCooldownPercent(stack, 0f);
                if (pct > 0.01f) {
                    String label = stack.getHoverName().getString();
                    String pctStr = Math.round(pct * 100f) + "%";
                    float w = 104f;
                    Render2D.fillRoundedRect(g, 8f, cy, w, 18f, 5f, 0xC00B1324);
                    Render2D.fillRoundedRect(g, 8f, cy + 15f, w * pct, 3f, 1.5f, accent);
                    font.drawString(g, font.trimToWidth(label, 68f, 8f), 13f, cy + 4f, 8f, 0xFFE0F2FE);
                    font.drawString(g, pctStr, 8f + w - font.getWidth(pctStr, 8f) - 5f, cy + 4f, 8f, accent);
                    cy += 22f;
                }
            }
        }

        // Coords HUD
        VisualModules.CoordsHud coords = mm.getModule(VisualModules.CoordsHud.class);
        boolean coordsShown = coords != null && coords.isEnabled();
        if (coordsShown) {
            String line;
            if (streamerOn) {
                line = "XYZ: Скрыто (Streamer)";
            } else {
                line = String.format("XYZ: %d, %d, %d",
                        (int) Math.floor(mc.player.getX()),
                        (int) Math.floor(mc.player.getY()),
                        (int) Math.floor(mc.player.getZ()));
                if (coords.showDirection.getValue()) {
                    line += " • " + mc.player.getDirection().name();
                }
            }
            float w = font.getWidth(line, 8.8f) + 14f;
            float y = sh - 24f;
            Render2D.fillRoundedRect(g, 8f, y, w, 17f, 5f, 0xB80B1324);
            Render2D.drawRoundedOutline(g, 8f, y, w, 17f, 5f, 1f, Render2D.withAlpha(accent, 100));
            font.drawStringWithShadow(g, line, 15f, y + 4f, 8.8f, 0xFFE0F2FE);
        }

        // Saturation HUD
        VisualModules.SaturationHud satHud = mm.getModule(VisualModules.SaturationHud.class);
        if (satHud != null && satHud.isEnabled()) {
            float sat = mc.player.getFoodData().getSaturationLevel();
            float ratio = Math.max(0f, Math.min(1f, sat / 20f));
            String label = String.format(Locale.ROOT, "Насыщ: %.1f", sat);
            float w = 86f;
            float sy = coordsShown ? (sh - 46f) : (sh - 24f);
            Render2D.fillRoundedRect(g, 8f, sy, w, 18f, 5f, 0xB80B1324);
            Render2D.drawRoundedOutline(g, 8f, sy, w, 18f, 5f, 1f, Render2D.withAlpha(accent, 90));
            Render2D.fillRoundedRect(g, 12f, sy + 13f, (w - 8f) * ratio, 2.5f, 1f, 0xFFFBBF24);
            font.drawString(g, label, 13f, sy + 3f, 8f, 0xFFE0F2FE);
        }

        // Totem Bar HUD
        VisualModules.TotemBarHud totemHud = mm.getModule(VisualModules.TotemBarHud.class);
        if (totemHud != null && totemHud.isEnabled()) {
            int totems = 0;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                ItemStack st = mc.player.getInventory().getItem(i);
                if (st.is(Items.TOTEM_OF_UNDYING)) {
                    totems += st.getCount();
                }
            }
            if (totems > 0) {
                float tx = sw * 0.5f - 128f;
                float ty = sh - 22f;
                Render2D.fillRoundedRect(g, tx, ty, 32f, 18f, 5f, 0xC00B1324);
                Render2D.drawRoundedOutline(g, tx, ty, 32f, 18f, 5f, 1f, Render2D.withAlpha(accent, 110));
                g.renderItem(new ItemStack(Items.TOTEM_OF_UNDYING), Math.round(tx + 1f), Math.round(ty + 1f));
                font.drawStringWithShadow(g, String.valueOf(totems), tx + 18f, ty + 5f, 8.5f, 0xFFFDE047);
            }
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
                int col = Render2D.withAlpha(p.crit ? 0x38BDF8 : 0xE0F2FE, alpha);
                font.drawCenteredString(g, p.text, sw * 0.5f + p.ox, sh * 0.5f - 18f - age * 26f, p.crit ? 11f : 9.5f, col);
            }
        }

        // ArrayList HUD
        VisualModules.ArrayListHud arr = mm.getModule(VisualModules.ArrayListHud.class);
        if (arr != null && arr.isEnabled()) {
            float px = 9f;
            List<Module> active = mm.getModules().stream()
                    .filter(Module::isEnabled)
                    .sorted(Comparator.comparingDouble((Module m) -> -font.getWidth(m.getName(), px)))
                    .toList();

            float curY = 8f;
            for (int idx = 0; idx < active.size(); idx++) {
                Module m = active.get(idx);
                String name = m.getName();
                float w = font.getWidth(name, px) + 12f;
                float h = 14f;
                float x = sw - w - 8f;
                int rowAccent = Render2D.lerpColor(accent, 0xFFE0F2FE, (idx % 6) / 6f);

                Render2D.fillRoundedRect(g, x, curY, w, h, 4f, 0xA80B1324);
                Render2D.fillRoundedRect(g, x + w - 2f, curY + 2f, 2f, h - 4f, 1f, rowAccent);
                font.drawStringWithShadow(g, name, x + 5f, curY + 2.5f, px, 0xFFE0F2FE);
                curY += h + 2f;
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
                Render2D.fillRoundedRect(g, 8f, py, lw, 15f, 4f, 0xB80B1324);
                font.drawString(g, label, 13f, py + 3.5f, 8.5f, 0xFFBAE6FD);
                py -= 18f;
            }
        }

        // Keystrokes HUD
        VisualModules.KeystrokesHud ks = mm.getModule(VisualModules.KeystrokesHud.class);
        if (ks != null && ks.isEnabled()) {
            float baseX = 8f;
            float baseY = 32f;
            float keySize = 18f;
            float gap = 2.5f;

            drawKey(g, font, "W", baseX + keySize + gap, baseY, keySize, keySize, mc.options.keyUp.isDown(), accent);
            drawKey(g, font, "A", baseX, baseY + keySize + gap, keySize, keySize, mc.options.keyLeft.isDown(), accent);
            drawKey(g, font, "S", baseX + keySize + gap, baseY + keySize + gap, keySize, keySize, mc.options.keyDown.isDown(), accent);
            drawKey(g, font, "D", baseX + (keySize + gap) * 2f, baseY + keySize + gap, keySize, keySize, mc.options.keyRight.isDown(), accent);

            if (ks.showMouse.getValue()) {
                float fullW = keySize * 3f + gap * 2f;
                float mouseW = (fullW - gap) * 0.5f;
                float mouseY = baseY + (keySize + gap) * 2f;
                drawKey(g, font, "LMB", baseX, mouseY, mouseW, 15f, mc.options.keyAttack.isDown(), accent);
                drawKey(g, font, "RMB", baseX + mouseW + gap, mouseY, mouseW, 15f, mc.options.keyUse.isDown(), accent);
            }
        }
    }

    private static void drawKey(GuiGraphics g, MetelFontRenderer font, String label, float x, float y, float w, float h, boolean down, int accent) {
        int bg = down ? Render2D.withAlpha(accent, 195) : 0xB00B1324;
        int border = down ? 0xFFE0F2FE : Render2D.withAlpha(accent, 95);
        int textCol = down ? 0xFF071120 : 0xFFE0F2FE;

        Render2D.fillRoundedRect(g, x, y, w, h, 4f, bg);
        Render2D.drawRoundedOutline(g, x, y, w, h, 4f, 1f, border);
        font.drawCenteredString(g, label, x + w * 0.5f, y + (h - 8f) * 0.5f, 8f, textCol);
    }

    private record DamagePopup(String text, float ox, float oy, boolean crit, long time) {
    }
}
