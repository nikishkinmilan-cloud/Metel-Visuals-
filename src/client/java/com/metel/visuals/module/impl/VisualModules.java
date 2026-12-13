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
        manager.register(new FullBright());
        manager.register(new NoHurtCam());
        manager.register(new OpticalZoom());
        manager.register(new WinterTint());

        manager.register(new WatermarkHud());
        manager.register(new ArrayListHud());
        manager.register(new KeystrokesHud());
        manager.register(new CoordsHud());

        manager.register(new SnowfallEffect());
        manager.register(new FrostVignette());

        manager.register(new GuiThemeSettings());
    }

    public static final class FullBright extends Module {
        public final Setting.ModeSetting mode = addSetting(
                new Setting.ModeSetting("Режим", "Способ осветления мира", "Гамма", "Гамма", "Ночное зрение")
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
            if (mc.player != null && "Ночное зрение".equals(mode.getValue())) {
                mc.player.removeEffect(MobEffects.NIGHT_VISION);
            }
        }
    }

    public static final class NoHurtCam extends Module {
        public final Setting.SliderSetting intensity = addSetting(
                new Setting.SliderSetting("Интенсивность", "Остаточная тряска при ударе (%)", 0.0, 0.0, 100.0, 5.0)
        );

        public NoHurtCam() {
            super("nohurtcam", "NoHurtCam", "Отключает тряску камеры при получении урона", "◈", Category.VISUALS, true);
        }
    }

    public static final class OpticalZoom extends Module {
        public final Setting.SliderSetting zoomFov = addSetting(
                new Setting.SliderSetting("Угол обзора", "Целевой FOV при приближении", 28.0, 10.0, 60.0, 1.0)
        );
        public final Setting.BooleanSetting smooth = addSetting(
                new Setting.BooleanSetting("Плавность", "Плавное изменение FOV", true)
        );

        public OpticalZoom() {
            super("zoom", "Zoom", "Плавное приближение камеры на клавишу C", "◎", Category.VISUALS, false);
        }
    }

    public static final class WinterTint extends Module {
        public final Setting.SliderSetting coldness = addSetting(
                new Setting.SliderSetting("Холод", "Сила ледяного оттенка на экране", 25.0, 5.0, 80.0, 5.0)
        );

        public WinterTint() {
            super("winter_tint", "Морозный фильтр", "Лёгкая ледяная цветокоррекция экрана", "❄", Category.VISUALS, false);
        }
    }

    public static final class WatermarkHud extends Module {
        public final Setting.BooleanSetting showFps = addSetting(
                new Setting.BooleanSetting("Показывать FPS", "Отображать счётчик кадров", true)
        );
        public final Setting.BooleanSetting showCoords = addSetting(
                new Setting.BooleanSetting("Показывать время", "Отображать системное время", true)
        );
        public final Setting.ColorSetting accent = addSetting(
                new Setting.ColorSetting("Акцент", "Основной цвет ледяного акцента", 0xFF38BDF8)
        );

        public WatermarkHud() {
            super("watermark", "Watermark", "Стильная шапка Metel Visuals в углу экрана", "◆", Category.HUD, true);
        }
    }

    public static final class ArrayListHud extends Module {
        public final Setting.BooleanSetting showOnlyVisuals = addSetting(
                new Setting.BooleanSetting("Только активные", "Скрывать служебные модули", false)
        );
        public final Setting.SliderSetting scale = addSetting(
                new Setting.SliderSetting("Масштаб", "Размер шрифта списка", 1.0, 0.75, 1.4, 0.05)
        );

        public ArrayListHud() {
            super("arraylist", "ArrayList", "Список включённых модулей справа сверху", "☰", Category.HUD, true);
        }
    }

    public static final class KeystrokesHud extends Module {
        public final Setting.BooleanSetting showMouse = addSetting(
                new Setting.BooleanSetting("Кнопки мыши", "Отображать ЛКМ и ПКМ", true)
        );

        public KeystrokesHud() {
            super("keystrokes", "Keystrokes", "Индикатор нажатий WASD и мыши", "⌨", Category.HUD, true);
        }
    }

    public static final class CoordsHud extends Module {
        public final Setting.BooleanSetting showDirection = addSetting(
                new Setting.BooleanSetting("Сторона света", "Показывать направление взгляда", true)
        );

        public CoordsHud() {
            super("coords", "Координаты", "Текущие координаты X / Y / Z игрока", "⌖", Category.HUD, true);
        }
    }

    public static final class SnowfallEffect extends Module {
        public final Setting.SliderSetting density = addSetting(
                new Setting.SliderSetting("Плотность", "Количество снежинок на экране", 65.0, 15.0, 150.0, 5.0)
        );
        public final Setting.BooleanSetting inGameHud = addSetting(
                new Setting.BooleanSetting("В игре (HUD)", "Падающий снег поверх игрового экрана", false)
        );

        public SnowfallEffect() {
            super("snowfall", "Снегопад", "Атмосферные снежинки в меню и в игре", "❄", Category.EFFECTS, true);
        }
    }

    public static final class FrostVignette extends Module {
        public final Setting.SliderSetting strength = addSetting(
                new Setting.SliderSetting("Плотность инея", "Интенсивность ледяной рамки", 35.0, 10.0, 90.0, 5.0)
        );

        public FrostVignette() {
            super("frost_vignette", "Иней по краям", "Мягкая ледяная виньетка по краям экрана", "✧", Category.EFFECTS, false);
        }
    }

    public static final class GuiThemeSettings extends Module {
        public final Setting.ColorSetting accentColor = addSetting(
                new Setting.ColorSetting("Цвет темы", "Главный цвет ClickGUI и HUD", 0xFF38BDF8)
        );
        public final Setting.SliderSetting bgOpacity = addSetting(
                new Setting.SliderSetting("Прозрачность фона", "Плотность тёмно-синей подложки", 88.0, 50.0, 100.0, 2.0)
        );
        public final Setting.BooleanSetting animations = addSetting(
                new Setting.BooleanSetting("Плавные анимации", "Анимация панелей и тумблеров", true)
        );

        public GuiThemeSettings() {
            super("gui_theme", "Оформление GUI", "Настройка зимней палитры и анимаций меню", "⚙", Category.MISC, true);
        }
    }
}
