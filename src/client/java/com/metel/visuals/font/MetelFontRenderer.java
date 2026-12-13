package com.metel.visuals.font;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix3x2fStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Custom bitmap-atlas font renderer for Metel Visuals.
 * Draws Cyrillic, Latin, and UI symbols directly from assets/metel/fonts/metel_font.png
 * using GuiGraphics.blit(RenderPipelines.GUI_TEXTURED, ...), bypassing vanilla font-provider.
 */
public final class MetelFontRenderer {
    private static final Identifier ATLAS_TEXTURE = Identifier.fromNamespaceAndPath("metel", "fonts/metel_font.png");
    private static final Identifier METADATA_PATH = Identifier.fromNamespaceAndPath("metel", "fonts/metel_font.json");

    private static final MetelFontRenderer INSTANCE = new MetelFontRenderer();

    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private boolean initialized = false;
    private int fontSize = 32;
    private int ascent = 28;
    private int lineHeight = 38;
    private int atlasWidth = 1024;
    private int atlasHeight = 256;

    private MetelFontRenderer() {
    }

    public static MetelFontRenderer get() {
        INSTANCE.ensureLoaded();
        return INSTANCE;
    }

    public synchronized void reload() {
        initialized = false;
        glyphs.clear();
        ensureLoaded();
    }

    private void ensureLoaded() {
        if (initialized) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getResourceManager() == null) {
            return;
        }
        try {
            Optional<Resource> resource = mc.getResourceManager().getResource(METADATA_PATH);
            if (resource.isEmpty()) {
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                this.fontSize = root.get("fontSize").getAsInt();
                this.ascent = root.get("ascent").getAsInt();
                this.lineHeight = root.get("lineHeight").getAsInt();
                this.atlasWidth = root.get("atlasWidth").getAsInt();
                this.atlasHeight = root.get("atlasHeight").getAsInt();

                JsonArray arr = root.getAsJsonArray("glyphs");
                for (JsonElement el : arr) {
                    JsonObject obj = el.getAsJsonObject();
                    int cp = obj.get("codepoint").getAsInt();
                    Glyph glyph = new Glyph(
                            cp,
                            obj.get("x").getAsInt(),
                            obj.get("y").getAsInt(),
                            obj.get("width").getAsInt(),
                            obj.get("height").getAsInt(),
                            obj.get("xOffset").getAsInt(),
                            obj.get("yOffset").getAsInt(),
                            obj.get("advance").getAsFloat()
                    );
                    glyphs.put(cp, glyph);
                }
                initialized = true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public float getScale(float targetPx) {
        return targetPx / (float) Math.max(1, fontSize);
    }

    public float getLineHeight(float targetPx) {
        return lineHeight * getScale(targetPx);
    }

    public float getWidth(String text, float targetPx) {
        ensureLoaded();
        if (text == null || text.isEmpty()) {
            return 0f;
        }
        float scale = getScale(targetPx);
        float width = 0f;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '§' && i < text.length()) {
                i += Character.charCount(text.codePointAt(i));
                continue;
            }
            Glyph g = glyphs.getOrDefault(cp, glyphs.get((int) '?'));
            if (g != null) {
                width += g.advance() * scale;
            } else {
                width += targetPx * 0.5f;
            }
        }
        return width;
    }

    public String trimToWidth(String text, float maxWidth, float targetPx) {
        if (getWidth(text, targetPx) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        float ellW = getWidth(ellipsis, targetPx);
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            if (getWidth(sb + ch, targetPx) + ellW > maxWidth) {
                break;
            }
            sb.append(ch);
            i += Character.charCount(cp);
        }
        return sb + ellipsis;
    }

    public void drawString(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor) {
        drawString(graphics, text, x, y, targetPx, argbColor, false);
    }

    public void drawStringWithShadow(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor) {
        drawString(graphics, text, x, y, targetPx, argbColor, true);
    }

    public void drawCenteredString(GuiGraphics graphics, String text, float centerX, float y, float targetPx, int argbColor) {
        float w = getWidth(text, targetPx);
        drawString(graphics, text, centerX - w / 2f, y, targetPx, argbColor, false);
    }

    public void drawString(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor, boolean shadow) {
        ensureLoaded();
        if (text == null || text.isEmpty() || !initialized) {
            return;
        }
        int alpha = (argbColor >>> 24) & 0xFF;
        if (alpha <= 2) {
            return;
        }

        if (shadow) {
            int shadowAlpha = Math.max(10, (int) (alpha * 0.45f));
            int shadowColor = (shadowAlpha << 24) | 0x050C18;
            renderPass(graphics, text, x + 0.75f, y + 0.75f, targetPx, shadowColor);
        }
        renderPass(graphics, text, x, y, targetPx, argbColor);
    }

    private void renderPass(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor) {
        float scale = getScale(targetPx);
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);

        float cursorX = 0f;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);

            if (cp == '§' && i < text.length()) {
                i += Character.charCount(text.codePointAt(i));
                continue;
            }

            Glyph g = glyphs.getOrDefault(cp, glyphs.get((int) '?'));
            if (g == null) {
                cursorX += fontSize * 0.5f;
                continue;
            }

            if (g.width() > 0 && g.height() > 0) {
                int drawX = Math.round(cursorX + g.xOffset());
                int drawY = Math.round(g.yOffset());
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        ATLAS_TEXTURE,
                        drawX,
                        drawY,
                        (float) g.x(),
                        (float) g.y(),
                        g.width(),
                        g.height(),
                        atlasWidth,
                        atlasHeight,
                        argbColor
                );
            }
            cursorX += g.advance();
        }

        pose.popMatrix();
    }
}
