package cloud.nikishkinmilan.metelvisuals.module.modules.misc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.MetelVisualsClient;
import cloud.nikishkinmilan.metelvisuals.events.RenderHudEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.gui.ClickGuiTheme;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;
import cloud.nikishkinmilan.metelvisuals.util.RenderUtils;

/**
 * HUD list of enabled modules on the right edge, sorted by text width and
 * animated in/out as modules toggle.
 */
public final class ArrayListModule extends Module {
    private static final int PADDING = 3;
    private static final float ANIMATION_SPEED = 8.0f;

    private final BitmapFont font = new BitmapFont();
    // Per-module name slide/fade factor: 1 = fully shown.
    private final Map<String, Float> visibility = new HashMap<>();

    public ArrayListModule() {
        super("ArrayList", "Lists enabled modules on the right edge", ModuleCategory.MISC);
    }

    @Subscribe
    public void onRenderHud(RenderHudEvent event) {
        MinecraftClient client = event.client();
        DrawContext graphics = event.graphics();
        int screenWidth = graphics.getScaledWindowWidth();
        float frameDelta = client.getCurrentFps() > 0 ? 1.0f / client.getCurrentFps() : 0.016f;

        List<Module> enabled = MetelVisualsClient.modules().all().stream()
                .filter(Module::isEnabled)
                .toList();
        List<VisibleEntry> entries = visibleEntries(enabled, frameDelta, screenWidth);

        int y = 4;
        for (VisibleEntry entry : entries) {
            int alpha = Math.round(entry.visibility() * 255.0f);
            int background = RenderUtils.blendColors(0x00101826, ClickGuiTheme.PANEL_BACKGROUND,
                    entry.visibility());
            int text = RenderUtils.blendColors(0x00FFFFFF, ClickGuiTheme.TEXT_PRIMARY, entry.visibility());
            int accent = RenderUtils.blendColors(0x008FD0FF, ClickGuiTheme.ACCENT_ICE, entry.visibility());
            int drawX = entry.x();

            graphics.fill(drawX, y, drawX + entry.width(), y + rowHeight(), background);
            graphics.fill(drawX + entry.width() - 2, y, drawX + entry.width(), y + rowHeight(), accent);
            font.draw(graphics, entry.text(), drawX + PADDING, y + PADDING, text);
            y += rowHeight();
        }

        // Fade out rows that just toggled off (they no longer exist as modules).
        visibility.keySet().removeIf(name -> enabled.stream().noneMatch(module -> module.name().equals(name))
                && visibility.get(name) <= 0.0f);
    }

    private List<VisibleEntry> visibleEntries(List<Module> enabled, float frameDelta, int screenWidth) {
        List<VisibleEntry> entries = new ArrayList<>();
        for (Module module : enabled) {
            float current = visibility.computeIfAbsent(module.name(), name -> 0.0f);
            float next = current + (1.0f - current) * Math.min(1.0f, ANIMATION_SPEED * frameDelta);
            visibility.put(module.name(), next);

            String text = module.name();
            int width = font.width(text) + PADDING * 2;
            // Slide from beyond the right edge while appearing.
            int slide = Math.round((1.0f - next) * (width + 6.0f));
            entries.add(new VisibleEntry(text, width, screenWidth - width + slide, next));
        }
        // Widest first: the classic right-edge "staircase" sort.
        entries.sort(Comparator.comparingInt(VisibleEntry::width).reversed());
        return entries;
    }

    private static int rowHeight() {
        return BitmapFont.CELL_HEIGHT + PADDING * 2;
    }

    private record VisibleEntry(String text, int width, int x, float visibility) {
    }
}
