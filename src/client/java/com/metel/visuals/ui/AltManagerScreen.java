package com.metel.visuals.ui;

import com.metel.visuals.font.MetelFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/**
 * Offline Alt Manager screen matching the Metel Visuals Arctic glass theme.
 */
public class AltManagerScreen extends Screen {
    private final Screen parent;
    private EditBox nickBox;
    private String statusText = "";
    private int statusColor = 0xFF7DD3FC;

    public AltManagerScreen(Screen parent) {
        super(Component.literal("Alt Manager"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        int boxW = 220;
        int boxH = 22;
        int x = (this.width - boxW) / 2;
        int y = this.height / 2 - 14;
        String current = Minecraft.getInstance().getUser().getName();
        nickBox = new EditBox(this.font, x, y, boxW, boxH, Component.literal("Никнейм"));
        nickBox.setMaxLength(16);
        nickBox.setValue(current);
        addRenderableWidget(nickBox);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, this.width, this.height, 0xFF040A16, 0xFF0B1C36);
        Render2D.renderSnowfall(g, this.width, this.height, 28, 0.7f);

        float cardW = 280f;
        float cardH = 165f;
        float cx = (this.width - cardW) * 0.5f;
        float cy = (this.height - cardH) * 0.5f;
        Render2D.fillRoundedRect(g, cx, cy, cardW, cardH, 14f, 0xCC0D1B30);
        Render2D.drawRoundedOutline(g, cx, cy, cardW, cardH, 14f, 1.2f, 0x557DD3FC);

        MetelFontRenderer mf = MetelFontRenderer.get();
        mf.drawCenteredString(g, "Alt Manager", this.width * 0.5f, cy + 20f, 14f, 0xFFE0F2FE);
        mf.drawCenteredString(g, "Текущий ник: " + Minecraft.getInstance().getUser().getName(),
                this.width * 0.5f, cy + 40f, 10f, 0xFF94A3B8);

        super.render(g, mouseX, mouseY, partialTick);

        float btnY = cy + 106f;
        float btnW = 104f;
        float btnH = 26f;
        float leftX = this.width * 0.5f - btnW - 6f;
        float rightX = this.width * 0.5f + 6f;

        boolean hoverLogin = mouseX >= leftX && mouseX <= leftX + btnW && mouseY >= btnY && mouseY <= btnY + btnH;
        boolean hoverBack = mouseX >= rightX && mouseX <= rightX + btnW && mouseY >= btnY && mouseY <= btnY + btnH;

        Render2D.fillRoundedRect(g, leftX, btnY, btnW, btnH, 8f, hoverLogin ? 0xFF0284C7 : 0xFF0EA5E9);
        mf.drawCenteredString(g, "Войти", leftX + btnW * 0.5f, btnY + 8.5f, 10.5f, 0xFFFFFFFF);

        Render2D.fillRoundedRect(g, rightX, btnY, btnW, btnH, 8f, hoverBack ? 0xFF284266 : 0xFF162844);
        Render2D.drawRoundedOutline(g, rightX, btnY, btnW, btnH, 8f, 1f, 0x447DD3FC);
        mf.drawCenteredString(g, "Назад", rightX + btnW * 0.5f, btnY + 8.5f, 10.5f, 0xFFE2E8F0);

        if (!statusText.isEmpty()) {
            mf.drawCenteredString(g, statusText, this.width * 0.5f, cy + 144f, 9.5f, statusColor);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        float cardH = 165f;
        float cy = (this.height - cardH) * 0.5f;
        float btnY = cy + 106f;
        float btnW = 104f;
        float btnH = 26f;
        float leftX = this.width * 0.5f - btnW - 6f;
        float rightX = this.width * 0.5f + 6f;

        if (mx >= leftX && mx <= leftX + btnW && my >= btnY && my <= btnY + btnH) {
            applyOfflineNick(nickBox.getValue().trim());
            return true;
        }
        if (mx >= rightX && mx <= rightX + btnW && my >= btnY && my <= btnY + btnH) {
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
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
