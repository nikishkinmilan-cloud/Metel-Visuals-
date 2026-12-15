package cloud.nikishkinmilan.metelvisuals.module.modules.misc;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.function.Consumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import cloud.nikishkinmilan.metelvisuals.MetelVisualsClient;
import cloud.nikishkinmilan.metelvisuals.events.RenderHudEvent;
import cloud.nikishkinmilan.metelvisuals.events.Subscribe;
import cloud.nikishkinmilan.metelvisuals.font.BitmapFont;
import cloud.nikishkinmilan.metelvisuals.gui.ClickGuiTheme;
import cloud.nikishkinmilan.metelvisuals.module.Module;
import cloud.nikishkinmilan.metelvisuals.module.ModuleCategory;

/**
 * Toggle toast notifications in the bottom-right corner. The module installs
 * itself as the manager's toggle sink while enabled; each toast lives a few
 * seconds and slides in.
 */
public final class NotificationsModule extends Module implements Consumer<Module> {
    private static final long TOAST_LIFETIME_NANOS = 3_000_000_000L;
    private static final float ANIMATION_SPEED = 9.0f;

    private final BitmapFont font = new BitmapFont();
    private final Deque<Toast> toasts = new ArrayDeque<>();

    public NotificationsModule() {
        super("Notifications", "Toast messages when modules toggle", ModuleCategory.MISC);
    }

    @Override
    protected void onEnable() {
        MetelVisualsClient.modules().addToggleListener(this);
    }

    @Override
    protected void onDisable() {
        MetelVisualsClient.modules().removeToggleListener(this);
    }

    /** Toggle sink: called by the module manager for every module toggle. */
    @Override
    public void accept(Module module) {
        toasts.addLast(new Toast(module.name() + " " + (module.isEnabled() ? "ON" : "OFF"),
                System.nanoTime()));
        if (toasts.size() > 6) {
            toasts.removeFirst();
        }
    }

    @Subscribe
    public void onRenderHud(RenderHudEvent event) {
        DrawContext graphics = event.graphics();
        int screenWidth = graphics.getScaledWindowWidth();
        long now = System.nanoTime();

        Iterator<Toast> iterator = toasts.iterator();
        int y = graphics.getScaledWindowHeight() - BitmapFont.CELL_HEIGHT - 8;
        while (iterator.hasNext()) {
            Toast toast = iterator.next();
            float age = (now - toast.bornNanos()) / (float) TOAST_LIFETIME_NANOS;
            if (age >= 1.0f) {
                iterator.remove();
                continue;
            }
            float appear = Math.min(1.0f, age * ANIMATION_SPEED * 3.0f);
            int alpha = Math.round(Math.min(1.0f, 1.0f - Math.max(0.0f, age - 0.8f) * 5.0f) * 255.0f);
            int width = font.width(toast.text()) + 8;
            int x = screenWidth - width + Math.round((1.0f - appear) * (width + 8.0f));

            graphics.fill(x, y, x + width, y + BitmapFont.CELL_HEIGHT + 6,
                    withAlpha(ClickGuiTheme.PANEL_BACKGROUND, alpha));
            graphics.fill(x, y, x + 2, y + BitmapFont.CELL_HEIGHT + 6,
                    withAlpha(ClickGuiTheme.ACCENT_ICE, alpha));
            font.draw(graphics, toast.text(), x + 5, y + 3, withAlpha(ClickGuiTheme.TEXT_PRIMARY, alpha));
            y -= BitmapFont.CELL_HEIGHT + 8;
        }
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private record Toast(String text, long bornNanos) {
    }
}
