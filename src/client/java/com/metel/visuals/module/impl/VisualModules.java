package com.metel.visuals.module.impl;

import com.metel.visuals.module.Category;
import com.metel.visuals.module.Module;
import com.metel.visuals.module.ModuleManager;
import com.metel.visuals.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class VisualModules {
    private VisualModules() {
    }

    public static void registerAll(ModuleManager manager) {
        // Visuals (3D & Camera)
        manager.register(new JumpCircles());
        manager.register(new Trails());
        manager.register(new TargetEsp());
        manager.register(new ChinaHat());
        manager.register(new HitParticles());
        manager.register(new HitBubbles());
        manager.register(new EntityHitboxes());
        manager.register(new BlockHighlight());
        manager.register(new FullBright());
        manager.register(new NoHurtCam());
        manager.register(new OpticalZoom());

        // HUD
        manager.register(new WatermarkHud());
        manager.register(new TargetHud());
        manager.register(new RingCrosshair());
        manager.register(new ArrayListHud());
        manager.register(new CooldownsHud());
        manager.register(new CoordsHud());
        manager.register(new KeystrokesHud());
        manager.register(new ArmorPotionsHud());

        // Effects
        manager.register(new SnowfallEffect());
        manager.register(new DamageNumbers());
        manager.register(new FrostVignette());
        manager.register(new WinterTint());

        // Misc
        manager.register(new GuiThemeSettings());
    }

    public static final class JumpCircles extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Форма круга при прыжке", "Двойное", "Двойное", "Одинарное")
        );
        public final Setting.SliderSetting radius = addSetting(
                new Setting.SliderSetting("Радиус", "Максимальный размер круга", 1.35, 0.6, 2.5, 0.05)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет ледяного кольца", 0xFF38BDF8)
        );

        public JumpCircles() {
            super("jump_circles", "Jump Circles", "Светящиеся кольца под ногами при прыжке", "◎", Category.VISUALS, true);
        }
    }

    public static final class Trails extends Module {
        public final Setting.SliderSetting length = addSetting(
                new Setting.SliderSetting("Длина", "Количество точек шлейфа", 28.0, 10.0, 60.0, 2.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет ленты за игроком", 0xFF7DD3FC)
        );

        public Trails() {
            super("trails", "Trails", "Плавный светящийся шлейф при движении", "〰", Category.VISUALS, true);
        }
    }

    public static final class TargetEsp extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Вид подсветки цели", "Двойное", "Двойное", "Одинарное")
        );
        public final Setting.SliderSetting speed = addSetting(
                new Setting.SliderSetting("Скорость", "Скорость вращения кольца", 1.2, 0.4, 3.0, 0.1)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет подсветки цели", 0xFF38BDF8)
        );

        public TargetEsp() {
            super("target_esp", "Target ESP", "Вращающийся ледяной ореол вокруг цели", "◈", Category.VISUALS, true);
        }
    }

    public static final class ChinaHat extends Module {
        public final Setting.SliderSetting opacity = addSetting(
                new Setting.SliderSetting("Прозрачность", "Плотность шляпы (%)", 65.0, 20.0, 100.0, 5.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Основной цвет конуса", 0xFF7DD3FC)
        );

        public ChinaHat() {
            super("china_hat", "China Hat", "Стильная светящаяся шляпа в 3-м лице", "▲", Category.VISUALS, true);
        }
    }

    public static final class HitParticles extends Module {
        public final Setting.SliderSetting amount = addSetting(
                new Setting.SliderSetting("Количество", "Частиц за один удар", 14.0, 5.0, 30.0, 1.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет частиц при попадании", 0xFF38BDF8)
        );

        public HitParticles() {
            super("hit_particles", "Hit Particles", "Ледяные 3D-частицы при ударе по цели", "✦", Category.VISUALS, true);
        }
    }

    public static final class HitBubbles extends Module {
        public final Setting.SliderSetting size = addSetting(
                new Setting.SliderSetting("Размер", "Радиус расширяющейся волны", 1.1, 0.5, 2.0, 0.05)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет волны при попадании", 0xFF7DD3FC)
        );

        public HitBubbles() {
            super("hit_bubbles", "Hit Bubbles", "Расширяющаяся 3D-сфера в точке удара", "◯", Category.VISUALS, true);
        }
    }

    public static final class EntityHitboxes extends Module {
        public final Setting.BooleanSetting playersOnly = addSetting(
                new Setting.BooleanSetting("Только игроки", "Скрывать хитбоксы мобов", false)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет ледяных хитбоксов", 0xFF38BDF8)
        );

        public EntityHitboxes() {
            super("entity_hitboxes", "Hitboxes", "Полупрозрачные ледяные хитбоксы целей", "▢", Category.VISUALS, false);
        }
    }

    public static final class BlockHighlight extends Module {
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет заливки блока", 0xFF38BDF8)
        );

        public BlockHighlight() {
            super("block_highlight", "Block Highlight", "Плавная ледяная подсветка наведённого блока", "□", Category.VISUALS, true);
        }
    }

    public static final class FullBright extends Module {
        public final Setting.ModeSetting mode = addSetting(
                new Setting.ModeSetting("Режим", "Способ осветления", "Ночное зрение", "Ночное зрение", "Гамма")
        );

        public FullBright() {
            super("fullbright", "FullBright", "Убирает темноту в пещерах и ночью", "☀", Category.VISUALS, true);
        }

        @Override
        public void onTick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            if ("Ночное зрение".equals(mode.getValue())) {
                mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false));
            }
        }

        @Override
        protected void onDisable() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.removeEffect(MobEffects.NIGHT_VISION);
            }
        }
    }

    public static final class NoHurtCam extends Module {
        public NoHurtCam() {
            super("nohurtcam", "NoHurtCam", "Отключает тряску камеры при получении урона", "✕", Category.VISUALS, true);
        }
    }

    public static final class OpticalZoom extends Module {
        public final Setting.SliderSetting zoomFov = addSetting(
                new Setting.SliderSetting("Угол обзора", "Целевой FOV при приближении", 24.0, 10.0, 60.0, 1.0)
        );
        public final Setting.ModeSetting mode = addSetting(
                new Setting.ModeSetting("Режим", "Активация зума", "По кнопке (C)", "По кнопке (C)", "Всегда")
        );

        public OpticalZoom() {
            super("zoom", "Zoom", "Плавное приближение камеры на клавишу C", "◉", Category.VISUALS, true);
        }
    }

    // HUD
    public static final class WatermarkHud extends Module {
        public final Setting.BooleanSetting showFps = addSetting(
                new Setting.BooleanSetting("FPS", "Показывать счётчик FPS", true)
        );
        public final Setting.BooleanSetting showTime = addSetting(
                new Setting.BooleanSetting("Время", "Показывать текущее время", true)
        );

        public WatermarkHud() {
            super("watermark", "Watermark", "Компактная шапка Metel в углу экрана", "◆", Category.HUD, true);
        }
    }

    public static final class TargetHud extends Module {
        public TargetHud() {
            super("target_hud", "Target HUD", "Карточка цели с HP, дистанцией и бронёй", "♥", Category.HUD, true);
        }
    }

    public static final class RingCrosshair extends Module {
        public final Setting.SliderSetting radius = addSetting(
                new Setting.SliderSetting("Размер", "Радиус кольца прицела", 6.5, 4.0, 12.0, 0.5)
        );

        public RingCrosshair() {
            super("ring_crosshair", "Ring Crosshair", "Динамический прицел с индикатором кулдауна", "○", Category.HUD, true);
        }
    }

    public static final class ArrayListHud extends Module {
        public ArrayListHud() {
            super("arraylist", "ArrayList", "Список активных модулей справа сверху", "☰", Category.HUD, true);
        }
    }

    public static final class CooldownsHud extends Module {
        public CooldownsHud() {
            super("cooldowns", "Cooldowns", "Таймеры перезарядки пёрлов, щита и хоруса", "⏱", Category.HUD, true);
        }
    }

    public static final class CoordsHud extends Module {
        public final Setting.BooleanSetting showDirection = addSetting(
                new Setting.BooleanSetting("Направление", "Показывать сторону света", true)
        );

        public CoordsHud() {
            super("coords", "Координаты", "Текущие X/Y/Z и направление игрока", "⌖", Category.HUD, true);
        }
    }

    public static final class KeystrokesHud extends Module {
        public final Setting.BooleanSetting showMouse = addSetting(
                new Setting.BooleanSetting("Мышь", "Показывать ЛКМ и ПКМ", true)
        );

        public KeystrokesHud() {
            super("keystrokes", "Keystrokes", "Компактный индикатор WASD и кликов", "⌨", Category.HUD, false);
        }
    }

    public static final class ArmorPotionsHud extends Module {
        public ArmorPotionsHud() {
            super("armor_potions", "Armor & Potions", "Слот брони и активные эффекты зелий", "❖", Category.HUD, true);
        }
    }

    // Effects
    public static final class SnowfallEffect extends Module {
        public final Setting.SliderSetting density = addSetting(
                new Setting.SliderSetting("Плотность", "Количество снежинок", 55.0, 15.0, 140.0, 5.0)
        );
        public final Setting.BooleanSetting inGameHud = addSetting(
                new Setting.BooleanSetting("В игре", "Снежинки поверх игрового экрана", true)
        );

        public SnowfallEffect() {
            super("snowfall", "Снегопад", "Атмосферный снег в меню и на экране", "❄", Category.EFFECTS, true);
        }
    }

    public static final class DamageNumbers extends Module {
        public DamageNumbers() {
            super("damage_numbers", "Числа урона", "Всплывающие цифры урона при ударе", "⚡", Category.EFFECTS, true);
        }
    }

    public static final class FrostVignette extends Module {
        public final Setting.SliderSetting strength = addSetting(
                new Setting.SliderSetting("Интенсивность", "Плотность инея по краям", 30.0, 10.0, 80.0, 5.0)
        );

        public FrostVignette() {
            super("frost_vignette", "Иней по краям", "Мягкое ледяное свечение по краям экрана", "✧", Category.EFFECTS, false);
        }
    }

    public static final class WinterTint extends Module {
        public final Setting.SliderSetting coldness = addSetting(
                new Setting.SliderSetting("Холод", "Сила ледяного оттенка", 18.0, 5.0, 60.0, 5.0)
        );

        public WinterTint() {
            super("winter_tint", "Морозный фильтр", "Холодная цветокоррекция экрана", "❅", Category.EFFECTS, false);
        }
    }

    // Misc
    public static final class GuiThemeSettings extends Module {
        public final Setting.ColorSetting accentColor = addSetting(
                new Setting.ColorSetting("Акцент", "Основной цвет интерфейса", 0xFF38BDF8)
        );
        public final Setting.SliderSetting bgOpacity = addSetting(
                new Setting.SliderSetting("Фон GUI", "Плотность фона меню (%)", 88.0, 55.0, 100.0, 2.0)
        );
        public final Setting.BooleanSetting animations = addSetting(
                new Setting.BooleanSetting("Анимации", "Плавные переходы и тумблеры", true)
        );

        public GuiThemeSettings() {
            super("gui_theme", "Оформление GUI", "Настройка зимней палитры и анимаций", "⚙", Category.MISC, true);
        }
    }
}
