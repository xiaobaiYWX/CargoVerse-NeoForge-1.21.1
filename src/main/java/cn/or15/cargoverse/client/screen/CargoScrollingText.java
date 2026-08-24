package cn.or15.cargoverse.client.screen;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Draws overflowing text as a clipped, horizontally oscillating marquee. */
final class CargoScrollingText {
    private static final long END_HOLD_MS = 900L;
    private static final float PIXELS_PER_SECOND = 12.0F;

    private CargoScrollingText() {
    }

    static void drawLabeled(GuiGraphics graphics, Font font, String label, String value,
                            int x, int y, int width, int color, boolean shadow,
                            int screenLeft, int screenTop) {
        String safeLabel = label == null ? "" : label;
        int labelWidth = font.width(safeLabel);
        if (!safeLabel.isEmpty()) {
            CargoCompactText.draw(graphics, font, safeLabel, x, y, color, shadow);
        }
        int valueWidth = width - labelWidth;
        if (valueWidth <= 0) return;
        draw(graphics, font, value, x + labelWidth, y, valueWidth,
            color, shadow, screenLeft, screenTop);
    }

    static void draw(GuiGraphics graphics, Font font, Component text,
                     int x, int y, int width, int color, boolean shadow,
                     int screenLeft, int screenTop) {
        Component value = text == null ? Component.empty() : text;
        int safeWidth = Math.max(1, width);
        int overflow = font.width(value) - safeWidth;
        if (overflow <= 0) {
            CargoCompactText.draw(graphics, font, value, x, y, color, shadow);
            return;
        }

        int offset = offsetAt(overflow, Util.getMillis());
        enableScissor(graphics, x, y, safeWidth, font.lineHeight, screenLeft, screenTop);
        try {
            CargoCompactText.draw(graphics, font, value, x - offset, y, color, shadow);
        } finally {
            graphics.disableScissor();
        }
    }

    static void draw(GuiGraphics graphics, Font font, String text,
                     int x, int y, int width, int color, boolean shadow,
                     int screenLeft, int screenTop) {
        String value = text == null ? "" : text;
        int safeWidth = Math.max(1, width);
        int overflow = font.width(value) - safeWidth;
        if (overflow <= 0) {
            CargoCompactText.draw(graphics, font, value, x, y, color, shadow);
            return;
        }

        int offset = offsetAt(overflow, Util.getMillis());
        enableScissor(graphics, x, y, safeWidth, font.lineHeight, screenLeft, screenTop);
        try {
            CargoCompactText.draw(graphics, font, value, x - offset, y, color, shadow);
        } finally {
            graphics.disableScissor();
        }
    }

    private static void enableScissor(GuiGraphics graphics, int x, int y, int width, int height,
                                      int screenLeft, int screenTop) {
        graphics.enableScissor(screenLeft + x, screenTop + y,
            screenLeft + x + width, screenTop + y + height);
    }

    private static int offsetAt(int overflow, long timeMs) {
        long travelMs = Math.max(1L, Math.round(overflow * 1000.0F / PIXELS_PER_SECOND));
        long cycleMs = END_HOLD_MS * 2L + travelMs * 2L;
        long phase = Math.floorMod(timeMs, cycleMs);
        if (phase < END_HOLD_MS) return 0;
        phase -= END_HOLD_MS;
        if (phase < travelMs) return Math.round(overflow * phase / (float) travelMs);
        phase -= travelMs;
        if (phase < END_HOLD_MS) return overflow;
        phase -= END_HOLD_MS;
        return overflow - Math.round(overflow * phase / (float) travelMs);
    }
}
