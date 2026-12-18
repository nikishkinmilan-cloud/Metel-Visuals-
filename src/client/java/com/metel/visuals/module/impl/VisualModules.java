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
        // === VISUALS (12) ===
        manager.register(new TargetEsp());
        manager.register(new KillEffect());
        manager.register(new JumpCircles());
        manager.register(new Trails());
        manager.register(new AngelWings());
        manager.register(new ChinaHat());
        manager.register(new HitParticles());
        manager.register(new CustomHand());
        manager.register(new HitColor());
        manager.register(new BlockHighlight());
        manager.register(new Animations());
        manager.register(new AspectRatio());

        // === HUD (6) ===
        manager.register(new WatermarkHud());
        manager.register(new RingCrosshair());
        manager.register(new ArrowsHud());
        manager.register(new ArrayListHud());
        manager.register(new ArmorHud());
        manager.register(new PotionEffectsHud());

        // === EFFECTS (3) ===
        manager.register(new WorldCustomizer());
        manager.register(new FullBright());
        manager.register(new SnowfallEffect());

        // === MISC (4) ===
        manager.register(new HitSound());
        manager.register(new OpticalZoom());
        manager.register(new NoHurtCam());
        manager.register(new GuiThemeSettings());
    }

    // ==================== VISUALS ====================

    public static final class WorldCustomizer extends Module {
        public final Setting.ModeSetting skyMode = addSetting(
                new Setting.ModeSetting("Небо", "Режим кастомного неба", "Aurora", "Nebula", "Aurora", "Galaxy", "Sunset", "Lava", "Выкл")
        );
        public final Setting.BooleanSetting fog = addSetting(
                new Setting.BooleanSetting("Туман", "Атмосферный цветной туман у горизонта", true)
        );
        public final Setting.SliderSetting fogDensity = addSetting(
                new Setting.SliderSetting("Плотность тумана", "Насыщенность атмосферного тумана (%)", 65.0, 15.0, 100.0, 5.0)
        );
        public final Setting.SliderSetting density = addSetting(
                new Setting.SliderSetting("Яркость", "Интенсивность неба (%)", 75.0, 20.0, 100.0, 5.0)
        );
        public final Setting.BooleanSetting meteors = addSetting(
                new Setting.BooleanSetting("Метеоры", "Падающие звёзды и звездопад в небе", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Оттенок неба и тумана", 0xFF38BDF8)
        );

        public WorldCustomizer() {
            super("world_customizer", "Fog / Weather", "Цвет тумана, сила и фиксированное время суток", "❄", Category.EFFECTS, true);
        }
    }

    public static final class WorldParticles extends Module {
        public final Setting.ModeSetting type = addSetting(
                new Setting.ModeSetting("Тип", "Форма мировых частиц", "Снежинки", "Снежинки", "Звёзды", "Кометы", "Кольца", "Спирали", "Лучи", "Турбулентность")
        );
        public final Setting.SliderSetting count = addSetting(
                new Setting.SliderSetting("Количество", "Частиц вокруг игрока", 55.0, 15.0, 120.0, 5.0)
        );
        public final Setting.SliderSetting speed = addSetting(
                new Setting.SliderSetting("Скорость", "Скорость движения", 1.0, 0.3, 2.5, 0.1)
        );
        public final Setting.SliderSetting size = addSetting(
                new Setting.SliderSetting("Размер", "Масштаб частиц", 1.0, 0.4, 2.0, 0.1)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет частиц мира", 0xFF7DD3FC)
        );

        public WorldParticles() {
            super("world_particles", "World Particles", "Звёзды, кометы, спирали и лучи в мире", "❄", Category.VISUALS, true);
        }
    }

    public static final class Trails extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Режим", "Стиль шлейфа за игроком", "Лента + Частицы", "Лента + Частицы", "Лента", "Частицы", "Неон", "Снежинки")
        );
        public final Setting.SliderSetting length = addSetting(
                new Setting.SliderSetting("Длина", "Количество точек шлейфа", 36.0, 10.0, 80.0, 2.0)
        );
        public final Setting.SliderSetting size = addSetting(
                new Setting.SliderSetting("Размер", "Высота и толщина следа", 0.58, 0.2, 1.5, 0.05)
        );
        public final Setting.SliderSetting glow = addSetting(
                new Setting.SliderSetting("Свечение", "Сила свечения (%)", 78.0, 20.0, 100.0, 5.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Основной цвет шлейфа", 0xFF38BDF8)
        );
        public final Setting.ColorSetting secondColor = addSetting(
                new Setting.ColorSetting("Градиент", "Второй цвет шлейфа", 0xFFE0F2FE)
        );

        public Trails() {
            super("trails", "Trails", "Светящийся шлейф и градиент при движении", "⚡", Category.VISUALS, true);
        }
    }

    public static final class CustomHand extends Module {
        public final Setting.BooleanSetting outline = addSetting(
                new Setting.BooleanSetting("Обводка", "Подсветка при редактировании", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет подсветки рук", 0xFF38BDF8)
        );
        public final Setting.SliderSetting rightScale = addSetting(
                new Setting.SliderSetting("Размер прав.", "Масштаб правой руки", 1.0, 0.4, 1.8, 0.05)
        );
        public final Setting.SliderSetting rightX = addSetting(
                new Setting.SliderSetting("X прав.", "Смещение правой руки по X", 0.0, -1.0, 1.0, 0.02)
        );
        public final Setting.SliderSetting rightY = addSetting(
                new Setting.SliderSetting("Y прав.", "Смещение правой руки по Y", 0.0, -1.0, 1.0, 0.02)
        );
        public final Setting.SliderSetting leftScale = addSetting(
                new Setting.SliderSetting("Размер лев.", "Масштаб левой руки", 1.0, 0.4, 1.8, 0.05)
        );
        public final Setting.SliderSetting leftX = addSetting(
                new Setting.SliderSetting("X лев.", "Смещение левой руки по X", 0.0, -1.0, 1.0, 0.02)
        );
        public final Setting.SliderSetting leftY = addSetting(
                new Setting.SliderSetting("Y лев.", "Смещение левой руки по Y", 0.0, -1.0, 1.0, 0.02)
        );
        public final Setting.SliderSetting rightRotX = addSetting(
                new Setting.SliderSetting("Поворот X пр.", "Наклон правой руки по X", 0.0, -180.0, 180.0, 1.0)
        );
        public final Setting.SliderSetting rightRotY = addSetting(
                new Setting.SliderSetting("Поворот Y пр.", "Поворот правой руки по Y", 0.0, -180.0, 180.0, 1.0)
        );
        public final Setting.SliderSetting rightRotZ = addSetting(
                new Setting.SliderSetting("Поворот Z пр.", "Крен правой руки по Z", 0.0, -180.0, 180.0, 1.0)
        );
        public final Setting.SliderSetting leftRotX = addSetting(
                new Setting.SliderSetting("Поворот X лев.", "Наклон левой руки по X", 0.0, -180.0, 180.0, 1.0)
        );
        public final Setting.SliderSetting leftRotY = addSetting(
                new Setting.SliderSetting("Поворот Y лев.", "Поворот левой руки по Y", 0.0, -180.0, 180.0, 1.0)
        );
        public final Setting.SliderSetting leftRotZ = addSetting(
                new Setting.SliderSetting("Поворот Z лев.", "Крен левой руки по Z", 0.0, -180.0, 180.0, 1.0)
        );

        public CustomHand() {
            super("custom_hand", "ViewModel", "Сдвиг руки с предметом и её размер", "✥", Category.VISUALS, false);
        }
    }

    public static final class Animations extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль удара", "Анимация взмаха", "1.7", "Обычный", "1.7", "Плавный", "Откидывание", "Импульс", "Вращение")
        );
        public final Setting.SliderSetting speed = addSetting(
                new Setting.SliderSetting("Скорость", "Скорость анимации", 1.0, 0.4, 2.0, 0.05)
        );
        public final Setting.SliderSetting angle = addSetting(
                new Setting.SliderSetting("Угол", "Амплитуда взмаха", 1.0, 0.5, 1.5, 0.05)
        );

        public Animations() {
            super("animations", "SwingAnimations", "Своя анимация удара: IceSweep / Spin / Smooth", "⚔", Category.VISUALS, true);
        }
    }

    public static final class AspectRatio extends Module {
        public final Setting.SliderSetting ratio = addSetting(
                new Setting.SliderSetting("Соотношение", "Растяжение экрана", 1.78, 1.0, 2.4, 0.02)
        );

        public AspectRatio() {
            super("aspect_ratio", "AspectRatio", "Растягивание экрана под нужные пропорции", "▭", Category.VISUALS, false);
        }
    }

    public static final class BodyGlow extends Module {
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет ауры игроков", 0xFF38BDF8)
        );
        public final Setting.SliderSetting intensity = addSetting(
                new Setting.SliderSetting("Интенсивность", "Яркость свечения (%)", 55.0, 15.0, 100.0, 5.0)
        );
        public final Setting.BooleanSetting playersOnly = addSetting(
                new Setting.BooleanSetting("Только игроки", "Подсвечивать только игроков", true)
        );

        public BodyGlow() {
            super("body_glow", "Body Glow", "Мягкое свечение силуэтов персонажей", "❄", Category.VISUALS, false);
        }
    }

    public static final class JumpCircles extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Форма круга при прыжке", "Двойное", "Двойное", "Одинарное", "Снег", "Пульс")
        );
        public final Setting.SliderSetting radius = addSetting(
                new Setting.SliderSetting("Радиус", "Максимальный размер круга", 1.35, 0.6, 2.5, 0.05)
        );
        public final Setting.SliderSetting duration = addSetting(
                new Setting.SliderSetting("Длительность", "Время анимации (с)", 0.95, 0.4, 2.0, 0.05)
        );
        public final Setting.SliderSetting rotSpeed = addSetting(
                new Setting.SliderSetting("Вращение", "Скорость вращения руны", 2.2, 0.0, 5.0, 0.1)
        );
        public final Setting.SliderSetting glow = addSetting(
                new Setting.SliderSetting("Свечение", "Интенсивность ореола", 75.0, 0.0, 100.0, 5.0)
        );
        public final Setting.BooleanSetting particles = addSetting(
                new Setting.BooleanSetting("Искры", "Летающие снежные искры по краю", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет кольца при прыжке", 0xFF38BDF8)
        );

        public JumpCircles() {
            super("jump_circles", "JumpCircles", "Ледяные кольца на земле при прыжке", "◎", Category.VISUALS, true);
        }
    }

    public static final class HitBubbles extends Module {
        public final Setting.SliderSetting size = addSetting(
                new Setting.SliderSetting("Размер", "Радиус расширяющейся волны", 1.1, 0.5, 2.0, 0.05)
        );
        public final Setting.SliderSetting duration = addSetting(
                new Setting.SliderSetting("Длительность", "Время волны (с)", 0.55, 0.25, 1.5, 0.05)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет волны при попадании", 0xFF7DD3FC)
        );

        public HitBubbles() {
            super("hit_bubbles", "Hit Bubbles", "Расширяющаяся 3D-волна в точке удара", "◈", Category.VISUALS, true);
        }
    }

    public static final class EntityHitboxes extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Вид хитбокса", "Уголки", "Уголки", "Полный")
        );
        public final Setting.BooleanSetting fill = addSetting(
                new Setting.BooleanSetting("Заполнять", "Полупрозрачная заливка", true)
        );
        public final Setting.SliderSetting thickness = addSetting(
                new Setting.SliderSetting("Толщина", "Толщина линий", 2.0, 1.0, 4.0, 0.5)
        );
        public final Setting.BooleanSetting playersOnly = addSetting(
                new Setting.BooleanSetting("Только игроки", "Скрывать хитбоксы мобов", false)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет хитбоксов", 0xFF38BDF8)
        );

        public EntityHitboxes() {
            super("entity_hitboxes", "Hitbox Customizer", "Кастомные хитбоксы с уголками и заливкой", "◈", Category.VISUALS, false);
        }
    }

    public static final class BlockHighlight extends Module {
        public final Setting.BooleanSetting fill = addSetting(
                new Setting.BooleanSetting("Заливка", "Полупрозрачная заливка блока", true)
        );
        public final Setting.BooleanSetting outline = addSetting(
                new Setting.BooleanSetting("Обводка", "Угловая рамка блока", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет подсветки блока", 0xFF38BDF8)
        );

        public BlockHighlight() {
            super("block_highlight", "BlockOutline", "Светящаяся рамка и заливка блока под прицелом", "⬡", Category.VISUALS, true);
        }
    }

    public static final class FullBright extends Module {
        public final Setting.ModeSetting mode = addSetting(
                new Setting.ModeSetting("Режим", "Способ осветления", "Ночное зрение", "Ночное зрение", "Гамма")
        );

        public FullBright() {
            super("fullbright", "Fullbright", "Полная яркость — видно в темноте", "☼", Category.EFFECTS, true);
        }

        @Override
        public void onTick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            if ("Ночное зрение".equals(mode.getValue())) {
                mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false));
            } else {
                mc.options.gamma().set(1.0);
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

    public static final class TimeChanger extends Module {
        public final Setting.SliderSetting time = addSetting(
                new Setting.SliderSetting("Время суток", "Фиксированное время (тики)", 18000.0, 0.0, 24000.0, 500.0)
        );

        public TimeChanger() {
            super("time_changer", "Time Changer", "Фиксирует время суток (ночь, закат, день)", "★", Category.VISUALS, false);
        }
    }

    public static final class NoHurtCam extends Module {
        public NoHurtCam() {
            super("nohurtcam", "NoHurtCam", "Убирает тряску камеры при получении урона", "✕", Category.MISC, true);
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
            super("zoom", "Zoom", "Плавное приближение камеры на клавишу C", "⊕", Category.MISC, true);
        }
    }

    public static final class TracerLines extends Module {
        public final Setting.BooleanSetting playersOnly = addSetting(
                new Setting.BooleanSetting("Только игроки", "Линии только к игрокам", true)
        );
        public final Setting.SliderSetting distance = addSetting(
                new Setting.SliderSetting("Дистанция", "Макс. дальность (блоки)", 64.0, 16.0, 128.0, 8.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет линий к целям", 0xFF38BDF8)
        );

        public TracerLines() {
            super("tracer_lines", "Tracer Lines", "Визуальные линии к ближайшим сущностям", "★", Category.VISUALS, false);
        }
    }

    public static final class ScopeOverlay extends Module {
        public final Setting.SliderSetting opacity = addSetting(
                new Setting.SliderSetting("Прозрачность", "Плотность виньетки прицела (%)", 55.0, 15.0, 100.0, 5.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет подсветки прицела лука", 0xFF38BDF8)
        );

        public ScopeOverlay() {
            super("scope_overlay", "Scope Overlay", "Кастомная подсветка прицеливания с луком", "◈", Category.VISUALS, false);
        }
    }

    // ==================== COMBAT / PVP ====================

    public static final class HitParticles extends Module {
        public final Setting.ModeSetting type = addSetting(
                new Setting.ModeSetting("Тип", "Форма частиц удара", "Звёзды", "Звёзды", "Кубы", "Снежинки", "Искры")
        );
        public final Setting.SliderSetting amount = addSetting(
                new Setting.SliderSetting("Количество", "Частиц за удар", 16.0, 5.0, 40.0, 1.0)
        );
        public final Setting.SliderSetting size = addSetting(
                new Setting.SliderSetting("Размер", "Размер частиц", 1.0, 0.4, 2.0, 0.1)
        );
        public final Setting.SliderSetting speed = addSetting(
                new Setting.SliderSetting("Скорость", "Скорость разлёта", 1.1, 0.4, 2.5, 0.1)
        );
        public final Setting.SliderSetting spread = addSetting(
                new Setting.SliderSetting("Разброс", "Ширина разлёта", 1.0, 0.3, 2.5, 0.1)
        );
        public final Setting.SliderSetting duration = addSetting(
                new Setting.SliderSetting("Длительность", "Время жизни (с)", 0.85, 0.3, 2.0, 0.05)
        );
        public final Setting.BooleanSetting critOnly = addSetting(
                new Setting.BooleanSetting("Крит-эффект", "Усиленный эффект на критах", true)
        );
        public final Setting.BooleanSetting is3D = addSetting(
                new Setting.BooleanSetting("3D-частицы", "Объёмный рендер частиц", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет частиц при попадании", 0xFF38BDF8)
        );

        public HitParticles() {
            super("hit_particles", "HitEffects", "Эффекты при ударе: Искры / Лёд / Вспышка", "✦", Category.VISUALS, true);
        }
    }

    public static final class KillEffect extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Эффект", "3D-эффект при убийстве цели", "Колени",
                        "Шахед", "Колени", "Сингулярность", "Заморозка", "Сгорание",
                        "Распад", "Тюрьма", "Молния", "Душа", "Лёд", "Вихрь")
        );
        public final Setting.BooleanSetting sound = addSetting(
                new Setting.BooleanSetting("Звук", "Звуковой эффект при убийстве", true)
        );
        public final Setting.SliderSetting size = addSetting(
                new Setting.SliderSetting("Размер", "Масштаб взрыва и осколков", 1.2, 0.5, 2.5, 0.1)
        );
        public final Setting.SliderSetting duration = addSetting(
                new Setting.SliderSetting("Длительность", "Время анимации (с)", 1.3, 0.5, 2.5, 0.1)
        );
        public final Setting.BooleanSetting trails = addSetting(
                new Setting.BooleanSetting("Шлейф", "Светящийся шлейф за осколками", true)
        );
        public final Setting.BooleanSetting extraParticles = addSetting(
                new Setting.BooleanSetting("Частицы", "Дополнительные искры", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет эффекта убийства", 0xFF7DD3FC)
        );

        public KillEffect() {
            super("kill_effect", "KillEffects", "Шахед, Колени, Сингулярность, Заморозка, Сгорание и др.", "✦", Category.VISUALS, true);
        }
    }

    public static final class TargetEsp extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Режим", "Вид подсветки цели", "Кокон",
                        "Кокон", "Кольцо", "Призраки", "Кристаллы", "Ромб", "Цепи")
        );
        public final Setting.BooleanSetting targetPlate = addSetting(
                new Setting.BooleanSetting("Плашка цели", "Ник и HP рядом с прицелом", true)
        );
        public final Setting.BooleanSetting onlyOnAim = addSetting(
                new Setting.BooleanSetting("При наведении", "Показывать только при наведении прицела", false)
        );
        public final Setting.BooleanSetting hurtFlash = addSetting(
                new Setting.BooleanSetting("Вспышка удара", "Светящийся импульс при уроне цели", true)
        );
        public final Setting.SliderSetting ribbons = addSetting(
                new Setting.SliderSetting("Лент", "Количество лент вокруг цели", 3.0, 1.0, 4.0, 1.0)
        );
        public final Setting.SliderSetting speed = addSetting(
                new Setting.SliderSetting("Скорость", "Скорость вращения", 1.3, 0.4, 3.0, 0.1)
        );
        public final Setting.SliderSetting size = addSetting(
                new Setting.SliderSetting("Размер", "Масштаб радиуса", 1.0, 0.6, 1.8, 0.05)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет подсветки цели", 0xFF38BDF8)
        );

        public TargetEsp() {
            super("target_esp", "TargetESP", "Кокон, Кольцо, Призраки, Кристаллы, Ромб, Цепи", "◎", Category.VISUALS, true);
        }
    }

    public static final class HitColor extends Module {
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет окрашивания цели", 0xFFEC4899)
        );
        public final Setting.SliderSetting duration = addSetting(
                new Setting.SliderSetting("Длительность", "Время окрашивания (мс)", 320.0, 100.0, 800.0, 20.0)
        );
        public final Setting.SliderSetting intensity = addSetting(
                new Setting.SliderSetting("Интенсивность", "Плотность цвета (%)", 60.0, 20.0, 100.0, 5.0)
        );

        public HitColor() {
            super("hit_color", "HitColor", "Окрашивание цели при ударе в выбранный цвет", "◈", Category.VISUALS, true);
        }
    }

    public static final class HitSound extends Module {
        public final Setting.ModeSetting soundType = addSetting(
                new Setting.ModeSetting("Звук", "Звук при ударе", "Bell", "Bell", "Orb", "Pop", "Amethyst")
        );
        public final Setting.SliderSetting volume = addSetting(
                new Setting.SliderSetting("Громкость", "Уровень звука", 0.9, 0.1, 1.5, 0.05)
        );
        public final Setting.BooleanSetting critOnly = addSetting(
                new Setting.BooleanSetting("Только крит", "Проигрывать только при критах", false)
        );

        public HitSound() {
            super("hit_sounds", "Звуки", "Звуки удара, убийства и кликов меню", "♪", Category.MISC, true);
        }
    }

    public static final class HitCounter extends Module {
        public final Setting.BooleanSetting playersOnly = addSetting(
                new Setting.BooleanSetting("Только игроки", "Считать серию только по игрокам", false)
        );
        public final Setting.BooleanSetting resetOnMiss = addSetting(
                new Setting.BooleanSetting("Сброс при промахе", "Обнулять серию при промахе", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет счётчика серии", 0xFF38BDF8)
        );

        public HitCounter() {
            super("hit_counter", "Hit Counter", "Счётчик серии комбо-ударов в HUD", "⚡", Category.COMBAT, true);
        }
    }

    public static final class LowHpEffect extends Module {
        public final Setting.SliderSetting threshold = addSetting(
                new Setting.SliderSetting("Порог HP", "Когда включать эффект", 8.0, 4.0, 14.0, 1.0)
        );
        public final Setting.BooleanSetting redEdges = addSetting(
                new Setting.BooleanSetting("Подсветка краёв", "Красная виньетка по краям", true)
        );
        public final Setting.BooleanSetting pulseHeart = addSetting(
                new Setting.BooleanSetting("Пульс сердца", "Предупреждение и пульсация", true)
        );
        public final Setting.BooleanSetting heartbeatSound = addSetting(
                new Setting.BooleanSetting("Звук сердца", "Биение сердца при низком HP", false)
        );

        public LowHpEffect() {
            super("low_hp", "Low HP", "Красная подсветка и пульс при низком здоровье", "⚡", Category.COMBAT, true);
        }
    }

    public static final class HitRange extends Module {
        public final Setting.SliderSetting range = addSetting(
                new Setting.SliderSetting("Радиус", "Дистанция атаки (блоки)", 3.0, 2.5, 4.5, 0.1)
        );
        public final Setting.SliderSetting thickness = addSetting(
                new Setting.SliderSetting("Толщина", "Ширина кольца", 2.0, 1.0, 4.0, 0.5)
        );
        public final Setting.BooleanSetting alwaysShow = addSetting(
                new Setting.BooleanSetting("Всегда", "Показывать даже без цели", false)
        );

        public HitRange() {
            super("hit_range", "Hit Range", "Круг дистанции атаки (зелёный/красный)", "◈", Category.COMBAT, false);
        }
    }

    // ==================== HUD ====================

    public static final class WatermarkHud extends Module {
        public final Setting.BooleanSetting showFps = addSetting(
                new Setting.BooleanSetting("FPS", "Показывать счётчик FPS", true)
        );
        public final Setting.BooleanSetting showPing = addSetting(
                new Setting.BooleanSetting("Пинг", "Показывать пинг (мс)", true)
        );
        public final Setting.BooleanSetting showTime = addSetting(
                new Setting.BooleanSetting("Время", "Показывать текущее время", true)
        );
        public final Setting.BooleanSetting showServer = addSetting(
                new Setting.BooleanSetting("Сервер", "Показывать адрес сервера", true)
        );
        public final Setting.BooleanSetting showBg = addSetting(
                new Setting.BooleanSetting("Фон", "Тёмная подложка", true)
        );

        public WatermarkHud() {
            super("watermark", "Watermark", "Стильная шапка Metel с FPS и временем", "◆", Category.HUD, true);
        }
    }

    public static final class TargetHud extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Вид карточки цели", "Obsidian", "Obsidian", "Compact", "Pulse")
        );
        public final Setting.BooleanSetting showArmor = addSetting(
                new Setting.BooleanSetting("Броня", "Показывать броню цели", true)
        );

        public TargetHud() {
            super("target_hud", "Target HUD", "Панель цели с HP, дистанцией и бронёй", "⚡", Category.HUD, true);
        }
    }

    public static final class ArrayListHud extends Module {
        public final Setting.BooleanSetting showBg = addSetting(
                new Setting.BooleanSetting("Фон", "Подложка списка модулей", true)
        );

        public ArrayListHud() {
            super("arraylist", "Keybinds", "Список модулей с назначенными клавишами", "◆", Category.HUD, true);
        }
    }

    public static final class CooldownsHud extends Module {
        public CooldownsHud() {
            super("cooldowns", "Cooldowns HUD", "Таймеры перезарядки пёрлов, щита и яблок", "◆", Category.HUD, true);
        }
    }

    public static final class CoordsHud extends Module {
        public final Setting.BooleanSetting showDirection = addSetting(
                new Setting.BooleanSetting("Направление", "Показывать сторону света", true)
        );

        public CoordsHud() {
            super("coords", "Coordinates", "Текущие X/Y/Z и направление игрока", "◈", Category.HUD, true);
        }
    }

    public static final class RingCrosshair extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Форма прицела", "Кольцо", "Кольцо", "Крестик", "Динамический", "Точка")
        );
        public final Setting.SliderSetting radius = addSetting(
                new Setting.SliderSetting("Размер", "Размер прицела", 6.5, 3.5, 14.0, 0.5)
        );
        public final Setting.SliderSetting thickness = addSetting(
                new Setting.SliderSetting("Толщина", "Толщина линий или точек", 1.4, 1.0, 3.0, 0.2)
        );
        public final Setting.SliderSetting gap = addSetting(
                new Setting.SliderSetting("Отступ", "Отступ от центра", 2.5, 1.0, 7.0, 0.5)
        );
        public final Setting.BooleanSetting cooldown = addSetting(
                new Setting.BooleanSetting("Кулдаун", "Индикатор перезарядки удара", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет прицела", 0xFF38BDF8)
        );

        public RingCrosshair() {
            super("ring_crosshair", "Crosshair", "Динамический прицел с индикатором кулдауна", "★", Category.HUD, true);
        }
    }

    public static final class KeystrokesHud extends Module {
        public final Setting.BooleanSetting showMouse = addSetting(
                new Setting.BooleanSetting("Мышь", "Показывать ЛКМ и ПКМ", true)
        );
        public final Setting.BooleanSetting showCps = addSetting(
                new Setting.BooleanSetting("CPS", "Счётчик кликов в секунду", true)
        );

        public KeystrokesHud() {
            super("keystrokes", "Keystrokes", "Клавиши WASD и счётчик CPS", "◆", Category.HUD, false);
        }
    }

    public static final class ArmorPotionsHud extends Module {
        public ArmorPotionsHud() {
            super("armor_potions", "Armor & Potions", "Надетая броня и активные эффекты зелий", "◆", Category.HUD, true);
        }
    }

    public static final class InventoryHud extends Module {
        public final Setting.SliderSetting opacity = addSetting(
                new Setting.SliderSetting("Прозрачность", "Плотность фона (%)", 82.0, 30.0, 100.0, 5.0)
        );

        public InventoryHud() {
            super("inventory_hud", "Inventory HUD", "Отображение содержимого инвентаря на экране", "◆", Category.HUD, false);
        }
    }

    public static final class TotemBarHud extends Module {
        public TotemBarHud() {
            super("totem_bar", "Totem Bar", "Счётчик тотемов бессмертия в инвентаре", "◆", Category.HUD, true);
        }
    }

    public static final class SaturationHud extends Module {
        public SaturationHud() {
            super("saturation_hud", "Saturation HUD", "Уровень насыщенности (Saturation)", "◈", Category.HUD, true);
        }
    }

    public static final class SnowfallEffect extends Module {
        public final Setting.SliderSetting density = addSetting(
                new Setting.SliderSetting("Плотность", "Количество снежинок", 50.0, 15.0, 140.0, 5.0)
        );
        public final Setting.BooleanSetting inGameHud = addSetting(
                new Setting.BooleanSetting("В игре", "Снежинки поверх игрового экрана", false)
        );

        public SnowfallEffect() {
            super("snowfall", "Snow", "Светящиеся 3D-снежинки в мире и снег на экране", "❄", Category.EFFECTS, true);
        }
    }

    public static final class DamageNumbers extends Module {
        public DamageNumbers() {
            super("damage_numbers", "Damage Numbers", "Всплывающие цифры урона при ударе", "⚡", Category.HUD, true);
        }
    }

    public static final class FrostVignette extends Module {
        public final Setting.SliderSetting strength = addSetting(
                new Setting.SliderSetting("Интенсивность", "Плотность свечения по краям", 25.0, 10.0, 80.0, 5.0)
        );

        public FrostVignette() {
            super("frost_vignette", "Frost Vignette", "Мягкое свечение по краям экрана", "❄", Category.HUD, false);
        }
    }

    public static final class WinterTint extends Module {
        public final Setting.SliderSetting coldness = addSetting(
                new Setting.SliderSetting("Сила", "Насыщенность фильтра", 15.0, 5.0, 60.0, 5.0)
        );

        public WinterTint() {
            super("winter_tint", "Atmosphere Tint", "Атмосферная цветокоррекция экрана", "❄", Category.HUD, false);
        }
    }

    // ==================== UTILITY ====================

    public static final class ShiftTab extends Module {
        public final Setting.BooleanSetting numericPing = addSetting(
                new Setting.BooleanSetting("Пинг цифрами", "Показывать точный ms в Tab", true)
        );

        public ShiftTab() {
            super("shift_tab", "ShiftTab", "Улучшенный список игроков с пингом", "◆", Category.UTILITY, true);
        }
    }

    public static final class HealingHelper extends Module {
        public final Setting.SliderSetting hpThreshold = addSetting(
                new Setting.SliderSetting("Порог HP", "Напоминание о хиле", 10.0, 4.0, 16.0, 1.0)
        );

        public HealingHelper() {
            super("healing_helper", "Healing Helper", "Подсказка при критическом здоровье", "+", Category.UTILITY, false);
        }
    }

    public static final class ShulkerPreview extends Module {
        public ShulkerPreview() {
            super("shulker_preview", "Shulker Preview", "Предпросмотр содержимого шалкера при наведении", "◈", Category.UTILITY, true);
        }
    }

    public static final class ArmorNotifier extends Module {
        public final Setting.SliderSetting durabilityPct = addSetting(
                new Setting.SliderSetting("Порог (%)", "Когда предупреждать о поломке", 25.0, 10.0, 50.0, 5.0)
        );

        public ArmorNotifier() {
            super("armor_notifier", "Armor Notifier", "Уведомление при низкой прочности брони", "◆", Category.UTILITY, true);
        }
    }

    public static final class TotemTracker extends Module {
        public TotemTracker() {
            super("totem_tracker", "Totem Tracker", "Отслеживание использованных тотемов в бою", "❄", Category.UTILITY, true);
        }
    }

    public static final class Predictions extends Module {
        public final Setting.BooleanSetting pearls = addSetting(
                new Setting.BooleanSetting("Эндер-пёрлы", "Траектория броска пёрла", true)
        );
        public final Setting.BooleanSetting arrows = addSetting(
                new Setting.BooleanSetting("Стрелы", "Траектория полёта стрелы", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет линии траектории", 0xFF38BDF8)
        );

        public Predictions() {
            super("predictions", "Predictions", "Предсказание траектории пёрлов и стрел", "★", Category.UTILITY, true);
        }
    }

    public static final class MaceHelper extends Module {
        public final Setting.SliderSetting minHeight = addSetting(
                new Setting.SliderSetting("Мин. высота", "Высота падения для буста", 4.0, 2.0, 20.0, 1.0)
        );

        public MaceHelper() {
            super("mace_helper", "Mace Helper", "Индикатор заряда урона булавы в падении", "★", Category.UTILITY, false);
        }
    }

    public static final class FtHelper extends Module {
        public final Setting.BooleanSetting trapTimer = addSetting(
                new Setting.BooleanSetting("Таймер трапки", "Отсчёт времени трапок", true)
        );
        public final Setting.BooleanSetting plastTimer = addSetting(
                new Setting.BooleanSetting("Таймер пласта", "Отсчёт времени пластов", true)
        );

        public FtHelper() {
            super("ft_helper", "FT Helper", "Таймеры трапок, пластов и дезориентации", "◈", Category.UTILITY, false);
        }
    }

    public static final class StreamerMode extends Module {
        public StreamerMode() {
            super("streamer_mode", "Streamer Mode", "Скрывает никнейм и координаты в HUD", "◈", Category.UTILITY, false);
        }
    }

    public static final class GuiThemeSettings extends Module {
        public final Setting.ColorSetting accentColor = addSetting(
                new Setting.ColorSetting("Акцент", "Основной цвет интерфейса", 0xFF38BDF8)
        );
        public final Setting.SliderSetting bgOpacity = addSetting(
                new Setting.SliderSetting("Фон GUI", "Плотность фона меню (%)", 90.0, 55.0, 100.0, 2.0)
        );
        public final Setting.BooleanSetting animations = addSetting(
                new Setting.BooleanSetting("Анимации", "Плавные переходы и тумблеры", true)
        );

        public GuiThemeSettings() {
            super("gui_theme", "Меню", "Фон меню, главное меню Metel и экран загрузки", "⚙", Category.MISC, true);
        }
    }

    // ==================== COSMETICS ====================

    public static final class Nimb extends Module {
        public final Setting.SliderSetting radius = addSetting(
                new Setting.SliderSetting("Радиус", "Размер ангельского нимба", 0.42, 0.25, 0.70, 0.02)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет свечения нимба", 0xFF7DD3FC)
        );

        public Nimb() {
            super("nimb", "Nimbus", "Светящийся нимб над головой в 3-м лице", "★", Category.COSMETICS, true);
        }
    }

    public static final class AngelWings extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Вид", "Вид крыльев за спиной", "Ледяные 3D", "Ледяные 3D", "Картинка")
        );
        public final Setting.SliderSetting scale = addSetting(
                new Setting.SliderSetting("Размер", "Размах крыльев", 1.0, 0.6, 1.6, 0.05)
        );
        public final Setting.SliderSetting flapSpeed = addSetting(
                new Setting.SliderSetting("Взмахи", "Скорость взмахов", 1.0, 0.4, 2.5, 0.1)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет крыльев", 0xFFE0F2FE)
        );

        public AngelWings() {
            super("angel_wings", "Wings", "Ледяные 3D-крылья за спиной (от 3-го лица)", "❄", Category.VISUALS, false);
        }
    }

    public static final class ChinaHat extends Module {
        public final Setting.SliderSetting radius = addSetting(
                new Setting.SliderSetting("Радиус", "Ширина шляпы", 0.58, 0.42, 0.85, 0.02)
        );
        public final Setting.SliderSetting opacity = addSetting(
                new Setting.SliderSetting("Прозрачность", "Плотность шляпы (%)", 72.0, 20.0, 100.0, 5.0)
        );
        public final Setting.BooleanSetting wave = addSetting(
                new Setting.BooleanSetting("Перелив", "Плавная волна свечения по краю", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет края конуса", 0xFF38BDF8)
        );
        public final Setting.ColorSetting topColor = addSetting(
                new Setting.ColorSetting("Вершина", "Цвет вершины конуса", 0xFFE0F2FE)
        );

        public ChinaHat() {
            super("china_hat", "ChinaHat", "Светящаяся шляпа-конус над головой (от 3-го лица)", "△", Category.VISUALS, true);
        }
    }

    public static final class Backpacks extends Module {
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет 3D-кристалла за спиной", 0xFF38BDF8)
        );

        public Backpacks() {
            super("backpacks", "Backpacks", "Стильный 3D-кристалл/рюкзак за спиной", "◆", Category.COSMETICS, false);
        }
    }

    public static final class Pets extends Module {
        public final Setting.SliderSetting speed = addSetting(
                new Setting.SliderSetting("Скорость", "Скорость вращения питомца", 1.2, 0.5, 2.5, 0.1)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет 3D-спутника", 0xFF38BDF8)
        );

        public Pets() {
            super("pets", "Pets", "Летающий 3D-спутник рядом с персонажем", "❄", Category.COSMETICS, false);
        }
    }

    public static final class Capes extends Module {
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет энергетического плаща", 0xFF38BDF8)
        );

        public Capes() {
            super("capes", "Capes", "Светящийся кастомный 3D-плащ за спиной", "◆", Category.COSMETICS, false);
        }
    }

    public static final class ItemEsp extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Вид подсветки предметов", "Уголки", "Уголки", "Рамка")
        );
        public final Setting.SliderSetting range = addSetting(
                new Setting.SliderSetting("Дистанция", "Радиус поиска предметов", 24.0, 8.0, 48.0, 2.0)
        );
        public final Setting.BooleanSetting showLabel = addSetting(
                new Setting.BooleanSetting("Подпись", "Показывать количество над предметом", true)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет подсветки предметов", 0xFF38BDF8)
        );

        public ItemEsp() {
            super("item_esp", "Item ESP", "Аккуратная рамка вокруг лежащих предметов", "◈", Category.VISUALS, false);
        }
    }

    public static final class PlayerEsp extends Module {
        public final Setting.ModeSetting style = addSetting(
                new Setting.ModeSetting("Стиль", "Форма рамки вокруг игрока", "Уголки", "Уголки", "Рамка")
        );
        public final Setting.SliderSetting range = addSetting(
                new Setting.SliderSetting("Дистанция", "Дальность отображения", 32.0, 8.0, 64.0, 2.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет рамки видимых игроков", 0xFF38BDF8)
        );

        public PlayerEsp() {
            super("player_esp", "Player ESP", "Визуальная рамка вокруг видимых игроков", "◈", Category.VISUALS, false);
        }
    }

    public static final class CustomWeather extends Module {
        public final Setting.ModeSetting mode = addSetting(
                new Setting.ModeSetting("Погода", "Визуальный тип погоды", "Метель", "Метель", "Снег", "Ясно")
        );
        public final Setting.SliderSetting intensity = addSetting(
                new Setting.SliderSetting("Сила", "Интенсивность частиц (%)", 75.0, 20.0, 100.0, 5.0)
        );

        public CustomWeather() {
            super("custom_weather", "Custom Weather", "Зимняя метель, мягкий снег или ясное небо", "❄", Category.VISUALS, false);
        }
    }

    public static final class MotionBlur extends Module {
        public final Setting.SliderSetting strength = addSetting(
                new Setting.SliderSetting("Сила", "Интенсивность смазывания (%)", 55.0, 15.0, 100.0, 5.0)
        );

        public MotionBlur() {
            super("motion_blur", "Motion Blur", "Мягкий эффект скорости при быстром повороте", "⚡", Category.VISUALS, false);
        }
    }

    public static final class Bloom extends Module {
        public final Setting.SliderSetting intensity = addSetting(
                new Setting.SliderSetting("Яркость", "Сила ледяного свечения (%)", 45.0, 15.0, 100.0, 5.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Оттенок экранного свечения", 0xFF38BDF8)
        );

        public Bloom() {
            super("bloom", "Bloom", "Мягкое атмосферное свечение экрана", "★", Category.VISUALS, false);
        }
    }

    public static final class NotificationsHud extends Module {
        public NotificationsHud() {
            super("notifications", "Notifications", "Плавные уведомления при переключении функций", "◆", Category.HUD, true);
        }
    }

    public static final class CustomHotbarHud extends Module {
        public final Setting.BooleanSetting smoothSelector = addSetting(
                new Setting.BooleanSetting("Плавный выбор", "Плавное скольжение активного слота", true)
        );

        public CustomHotbarHud() {
            super("custom_hotbar", "Custom Hotbar", "Стильная зимняя подсветка хотбара", "◆", Category.HUD, false);
        }
    }


    public static final class ArrowsHud extends Module {
        public final Setting.BooleanSetting playersOnly = addSetting(
                new Setting.BooleanSetting("Только игроки", "Скрывать мобов и показывать только игроков", false)
        );
        public final Setting.SliderSetting radius = addSetting(
                new Setting.SliderSetting("Радиус", "Расстояние от прицела (px)", 46.0, 24.0, 90.0, 2.0)
        );
        public final Setting.ColorSetting color = addSetting(
                new Setting.ColorSetting("Цвет", "Цвет стрелок", 0xFF38BDF8)
        );

        public ArrowsHud() {
            super("arrows_hud", "Arrows", "Стрелки по кругу у прицела к игрокам и мобам", "➤", Category.HUD, false);
        }
    }

    public static final class ArmorHud extends Module {
        public final Setting.BooleanSetting showPercent = addSetting(
                new Setting.BooleanSetting("Проценты", "Показывать прочность в процентах", true)
        );

        public ArmorHud() {
            super("armor_hud", "Armor HUD", "Броня на экране с прочностью в процентах", "◆", Category.HUD, true);
        }
    }

    public static final class PotionEffectsHud extends Module {
        public PotionEffectsHud() {
            super("potion_effects_hud", "Potion Effects", "Панель с активными эффектами зелий", "◈", Category.HUD, true);
        }
    }
}
