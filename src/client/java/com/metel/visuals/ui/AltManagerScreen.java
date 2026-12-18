package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/**
 * Offline Alt Manager screen matching the Metel Visuals Arctic glass theme
 * with custom GPU-filtered SDF rounded input box and crisp Metel-Bold typography.
 */
public class AltManagerScreen extends Screen {
    private static final Identifier MENU_BG = Identifier.fromNamespaceAndPath("metel", "textures/gui/menu_bg.png");
    private static final Identifier METEL_LOGO = Identifier.fromNamespaceAndPath("metel", "textures/gui/metel_logo.png");

    private final Screen parent;
    private String nickInput = "";
    private boolean inputFocused = true;
    private String statusText = "";
    private int statusColor = 0xFF7DD3FC;

    public AltManagerScreen(Screen parent) {
        super(Component.literal("Alt Manager"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        if (nickInput.isEmpty()) {
            nickInput = Minecraft.getInstance().getUser().getName();
        }
        inputFocused = true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Real aurora winter forest backdrop with soft dim
        g.blit(RenderPipelines.GUI_TEXTURED, MENU_BG, 0, 0, 0f, 0f, this.width, this.height, 1280, 720, 1280, 720);
        g.fill(0, 0, this.width, this.height, 0x7A040A16);
        Render2D.renderSnowfall(g, this.width, this.height, 26, 0.7f);

        float cardW = 290f;
        float cardH = 190f;
        float cx = (this.width - cardW) * 0.5f;
        float cy = (this.height - cardH) * 0.5f + 30f;

        // Soft floating logo above the glass card
        int logoW = 122;
        int logoH = 74;
        g.blit(RenderPipelines.GUI_TEXTURED, METEL_LOGO,
                Math.round(this.width * 0.5f - logoW * 0.5f), Math.round(Math.max(4f, cy - logoH + 2f)),
                0f, 0f, logoW, logoH, 640, 387, 640, 387);

        // Soft ambient shadow + glass card
        Render2D.drawSoftShadow(g, cx, cy, cardW, cardH, 16f, 6, 175);
        Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 14f, 0xCC091527);
        Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 14f, 1.2f, 0x557DD3FC);

        MetelFontRenderer mf = MetelFontRenderer.get();
        mf.drawCenteredString(g, "Alt Manager", this.width * 0.5f, cy + 20f, 14.5f, 0xFFF0F9FF);
        mf.drawCenteredString(g, "Текущий ник: " + Minecraft.getInstance().getUser().getName(),
                this.width * 0.5f, cy + 40f, 9.5f, 0xFFA4B8CF);

        // Custom sleek frosted input box (no ugly vanilla black EditBox!)
        float boxW = 234f;
        float boxH = 26f;
        float bx = (this.width - boxW) * 0.5f;
        float by = cy + 68f;
        Render2D.fillRoundedRect(g, bx, by, boxW, boxH, 8f, 0xCC060F1D);
        Render2D.drawRoundedOutline(g, bx, by, boxW, boxH, 8f, 1f, inputFocused ? 0xFF38BDF8 : 0x447DD3FC);

        boolean blink = (System.currentTimeMillis() / 500L) % 2L == 0L;
        String disp = nickInput.isEmpty() && !inputFocused
                ? "Введите ник..."
                : nickInput + (inputFocused && blink ? "|" : "");
        mf.drawString(g, disp, bx + 11f, by + 7.5f, 11f, nickInput.isEmpty() ? 0xFF94A3B8 : 0xFFF0F9FF);

        // Action buttons
        float btnY = cy + 114f;
        float btnW = 110f;
        float btnH = 28f;
        float leftX = this.width * 0.5f - btnW - 7f;
        float rightX = this.width * 0.5f + 7f;

        boolean hoverLogin = mouseX >= leftX && mouseX <= leftX + btnW && mouseY >= btnY && mouseY <= btnY + btnH;
        boolean hoverBack = mouseX >= rightX && mouseX <= rightX + btnW && mouseY >= btnY && mouseY <= btnY + btnH;

        if (hoverLogin) {
            Render2D.drawGlow(g, leftX + btnW * 0.5f, btnY + btnH * 0.5f, 38f, 0x4438BDF8);
        }
        Render2D.fillRoundedRect(g, leftX, btnY, btnW, btnH, 9f, hoverLogin ? 0xFF0284C7 : 0xFF0EA5E9);
        mf.drawCenteredString(g, "Войти", leftX + btnW * 0.5f, btnY + 9f, 10.5f, 0xFFFFFFFF);

        Render2D.fillRoundedRect(g, rightX, btnY, btnW, btnH, 9f, hoverBack ? 0xCC243C5E : 0xAA13243B);
        Render2D.drawRoundedOutline(g, rightX, btnY, btnW, btnH, 9f, 1f, 0x4D7DD3FC);
        mf.drawCenteredString(g, "Назад", rightX + btnW * 0.5f, btnY + 9f, 10.5f, 0xFFE2E8F0);

        if (!statusText.isEmpty()) {
            mf.drawCenteredString(g, statusText, this.width * 0.5f, cy + 158f, 9.5f, statusColor);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        float cardH = 190f;
        float cy = (this.height - cardH) * 0.5f + 30f;
        float boxW = 234f;
        float boxH = 26f;
        float bx = (this.width - boxW) * 0.5f;
        float by = cy + 68f;
        inputFocused = mx >= bx && mx <= bx + boxW && my >= by && my <= by + boxH;

        float btnY = cy + 114f;
        float btnW = 110f;
        float btnH = 28f;
        float leftX = this.width * 0.5f - btnW - 7f;
        float rightX = this.width * 0.5f + 7f;

        if (mx >= leftX && mx <= leftX + btnW && my >= btnY && my <= btnY + btnH) {
            applyOfflineNick(nickInput.trim());
            return true;
        }
        if (mx >= rightX && mx <= rightX + btnW && my >= btnY && my <= btnY + btnH) {
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        if (inputFocused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !nickInput.isEmpty()) {
                nickInput = nickInput.substring(0, nickInput.length() - 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                applyOfflineNick(nickInput.trim());
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (inputFocused && nickInput.length() < 16) {
            String cp = event.codepointAsString();
            if (!cp.isEmpty()) {
                char ch = cp.charAt(0);
                if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9') || ch == '_') {
                    nickInput += ch;
                    return true;
                }
            }
        }
        return super.charTyped(event);
    }

    private void applyOfflineNick(String nick) {
        if (nick.isEmpty() || nick.length() > 16) {
            statusText = "Ник должен быть от 1 до 16 символов";
            statusColor = 0xFFF87171;
            return;
        }
        try {
            UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));
            User newUser = new User(nick, uuid, "0", Optional.empty(), Optional.empty());
            Minecraft mc = Minecraft.getInstance();
            Field userField = null;
            for (Field f : Minecraft.class.getDeclaredFields()) {
                if (f.getType() == User.class) {
                    userField = f;
                    break;
                }
            }
            if (userField != null) {
                userField.setAccessible(true);
                userField.set(mc, newUser);
                statusText = "Вы вошли как " + nick;
                statusColor = 0xFF4ADE80;
                NotificationManager.push("Alt Manager: " + nick, true);
            } else {
                statusText = "Не удалось сменить ник";
                statusColor = 0xFFF87171;
            }
        } catch (Exception e) {
            statusText = "Ошибка смены ника";
            statusColor = 0xFFF87171;
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
