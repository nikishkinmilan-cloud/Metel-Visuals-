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
 * Supports crisp Inter-Medium (primary) and Inter-Regular (secondary/descriptions)
 * directly from assets/metel/fonts/ using GuiGraphics.blit(RenderPipelines.GUI_TEXTURED, ...).
 */
public final class MetelFontRenderer {
    private static final Identifier MEDIUM_ATLAS = Identifier.fromNamespaceAndPath("metel", "fonts/metel_font.png");
    private static final Identifier MEDIUM_META = Identifier.fromNamespaceAndPath("metel", "fonts/metel_font.json");
    private static final Identifier REGULAR_ATLAS = Identifier.fromNamespaceAndPath("metel", "fonts/metel_font_regular.png");
    private static final Identifier REGULAR_META = Identifier.fromNamespaceAndPath("metel", "fonts/metel_font_regular.json");

    private static final MetelFontRenderer INSTANCE = new MetelFontRenderer();

    private final FontFace mediumFace = new FontFace(MEDIUM_ATLAS, MEDIUM_META);
    private final FontFace regularFace = new FontFace(REGULAR_ATLAS, REGULAR_META);

    private MetelFontRenderer() {
    }

    public static MetelFontRenderer get() {
        INSTANCE.ensureLoaded();
        return INSTANCE;
    }

    public synchronized void reload() {
        mediumFace.reset();
        regularFace.reset();
        ensureLoaded();
    }

    private void ensureLoaded() {
        mediumFace.ensureLoaded();
        regularFace.ensureLoaded();
    }

    public float getScale(float targetPx) {
        return mediumFace.getScale(targetPx);
    }

    public float getLineHeight(float targetPx) {
        return mediumFace.getLineHeight(targetPx);
    }

    public float getWidth(String text, float targetPx) {
        ensureLoaded();
        return mediumFace.getWidth(text, targetPx);
    }

    public float getRegularWidth(String text, float targetPx) {
        ensureLoaded();
        FontFace face = regularFace.initialized ? regularFace : mediumFace;
        return face.getWidth(text, targetPx);
    }

    public String trimToWidth(String text, float maxWidth, float targetPx) {
        ensureLoaded();
        return mediumFace.trimToWidth(text, maxWidth, targetPx);
    }

    public String trimRegularToWidth(String text, float maxWidth, float targetPx) {
        ensureLoaded();
        FontFace face = regularFace.initialized ? regularFace : mediumFace;
        return face.trimToWidth(text, maxWidth, targetPx);
    }

    public void drawString(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor) {
        drawString(graphics, text, x, y, targetPx, argbColor, false);
    }

    public void drawRegular(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor) {
        ensureLoaded();
        FontFace face = regularFace.initialized ? regularFace : mediumFace;
        face.drawString(graphics, text, x, y, targetPx, argbColor, false);
    }

    public void drawStringWithShadow(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor) {
        drawString(graphics, text, x, y, targetPx, argbColor, true);
    }

    public void drawCenteredString(GuiGraphics graphics, String text, float centerX, float y, float targetPx, int argbColor) {
        float w = getWidth(text, targetPx);
        drawString(graphics, text, centerX - w / 2f, y, targetPx, argbColor, false);
    }

    public void drawCenteredRegular(GuiGraphics graphics, String text, float centerX, float y, float targetPx, int argbColor) {
        float w = getRegularWidth(text, targetPx);
        drawRegular(graphics, text, centerX - w / 2f, y, targetPx, argbColor);
    }

    public void drawString(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor, boolean shadow) {
        ensureLoaded();
        mediumFace.drawString(graphics, text, x, y, targetPx, argbColor, shadow);
    }

    private static final class FontFace {
        private final Identifier atlasTexture;
        private final Identifier metadataPath;
        private final Map<Integer, Glyph> glyphs = new HashMap<>();
        private boolean initialized = false;
        private int fontSize = 44;
        private int lineHeight = 54;
        private int atlasWidth = 2048;
        private int atlasHeight = 256;

        private FontFace(Identifier atlasTexture, Identifier metadataPath) {
            this.atlasTexture = atlasTexture;
            this.metadataPath = metadataPath;
        }

        private void reset() {
            initialized = false;
            glyphs.clear();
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
                Optional<Resource> resource = mc.getResourceManager().getResource(metadataPath);
                if (resource.isEmpty()) {
                    return;
                }
                try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    this.fontSize = root.get("fontSize").getAsInt();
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

        private float getScale(float targetPx) {
            return targetPx / (float) Math.max(1, fontSize);
        }

        private float getLineHeight(float targetPx) {
            return lineHeight * getScale(targetPx);
        }

        private float getWidth(String text, float targetPx) {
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

        private String trimToWidth(String text, float maxWidth, float targetPx) {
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

        private void drawString(GuiGraphics graphics, String text, float x, float y, float targetPx, int argbColor, boolean shadow) {
            if (text == null || text.isEmpty() || !initialized) {
                return;
            }
            int alpha = (argbColor >>> 24) & 0xFF;
            if (alpha <= 2) {
                return;
            }

            if (shadow) {
                int shadowAlpha = Math.max(10, (int) (alpha * 0.42f));
                int shadowColor = (shadowAlpha << 24) | 0x050C18;
                renderPass(graphics, text, x + 0.7f, y + 0.7f, targetPx, shadowColor);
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
                            atlasTexture,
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
}
