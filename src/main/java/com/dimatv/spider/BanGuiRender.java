package com.dimatv.spider;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/** Lightweight 1.21.11 GUI primitives; uses the bundled SF font and true circular corners. */
public final class BanGuiRender {
    private static final Identifier HUD_FONT = Identifier.fromNamespaceAndPath("banclient", "hud");
    private BanGuiRender() {}

    private static Component hudText(String value) {
        // SF is used for its Latin glyphs; Minecraft's full fallback font handles Cyrillic,
        // symbols and player/server text so missing glyph boxes can never leak into the HUD.
        if (value.codePoints().anyMatch(codePoint -> codePoint > 0x7F)) return Component.literal(value);
        return Component.literal(value).withStyle(style -> style.withFont(new FontDescription.Resource(HUD_FONT)));
    }

    public static int hudWidth(Font fallback, String value) {
        return fallback.width(hudText(value));
    }

    public static void drawString(GuiGraphics graphics, Font fallback, String value,
                                  int x, int y, int color, boolean shadow) {
        graphics.drawString(fallback, hudText(value), x, y, color, shadow);
    }

    public static void drawCenteredString(GuiGraphics graphics, Font fallback, String value,
                                          int centerX, int y, int color) {
        graphics.drawCenteredString(fallback, hudText(value), centerX, y, color);
    }

    /** Uses Minecraft's complete fallback font for player names, server addresses and Cyrillic. */
    public static int vanillaWidth(Font font, String value) {
        return font.width(value == null ? "" : value);
    }

    public static void drawVanillaString(GuiGraphics graphics, Font font, String value,
                                         int x, int y, int color, boolean shadow) {
        graphics.drawString(font, value == null ? "" : value, x, y, color, shadow);
    }

    public static void drawVanillaCenteredString(GuiGraphics graphics, Font font, String value,
                                                  int centerX, int y, int color) {
        graphics.drawCenteredString(font, value == null ? "" : value, centerX, y, color);
    }

    public static void roundedRect(GuiGraphics graphics, int x, int y, int width, int height,
                                   int radius, int color) {
        if (width <= 0 || height <= 0) return;
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        if (r == 0) {
            graphics.fill(x, y, x + width, y + height, color);
            return;
        }
        double rr = (double) r * r;
        for (int row = 0; row < height; row++) {
            double dy = row < r ? r - (row + 0.5)
                    : row >= height - r ? row - (height - r) + 0.5 : 0.0;
            int inset = dy == 0.0 ? 0 : (int) Math.ceil(r - Math.sqrt(Math.max(0.0, rr - dy * dy)));
            graphics.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
        }
    }

    public static void roundedOutline(GuiGraphics graphics, int x, int y, int width, int height,
                                      int radius, int borderColor, int fillColor) {
        roundedRect(graphics, x, y, width, height, radius, borderColor);
        roundedRect(graphics, x + 1, y + 1, width - 2, height - 2,
                Math.max(0, radius - 1), fillColor);
    }
}
