package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Centralizes terminal text measurement and rendering without changing scale. */
final class CargoCompactText {
    private CargoCompactText() {
    }

    static void draw(GuiGraphics graphics, Font font, Component text,
                     int x, int y, int color, boolean shadow) {
        graphics.drawString(font, text, x, y, color, shadow);
    }

    static void draw(GuiGraphics graphics, Font font, String text,
                     int x, int y, int color, boolean shadow) {
        graphics.drawString(font, text, x, y, color, shadow);
    }

    static void draw(GuiGraphics graphics, Font font, FormattedCharSequence text,
                     int x, int y, int color, boolean shadow) {
        graphics.drawString(font, text, x, y, color, shadow);
    }

    static void centered(GuiGraphics graphics, Font font, Component text,
                         int centerX, int y, int color, boolean shadow) {
        draw(graphics, font, text, centerX - width(font, text) / 2, y, color, shadow);
    }

    static void centered(GuiGraphics graphics, Font font, String text,
                         int centerX, int y, int color, boolean shadow) {
        draw(graphics, font, text, centerX - width(font, text) / 2, y, color, shadow);
    }

    static int width(Font font, Component text) {
        return font.width(text);
    }

    static int width(Font font, String text) {
        return font.width(text);
    }

    static int lineHeight(Font font) {
        return font.lineHeight;
    }

    static String trim(Font font, String text, int renderedWidth) {
        return font.plainSubstrByWidth(text, sourceWidth(renderedWidth));
    }

    static Component trim(Font font, Component text, int renderedWidth) {
        return Component.literal(font.plainSubstrByWidth(text.getString(), sourceWidth(renderedWidth)));
    }

    static List<FormattedCharSequence> split(Font font, Component text, int renderedWidth) {
        return font.split(text, sourceWidth(renderedWidth));
    }

    static int sourceWidth(int renderedWidth) {
        return Math.max(1, renderedWidth);
    }
}
