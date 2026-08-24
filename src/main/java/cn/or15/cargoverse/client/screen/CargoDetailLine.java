package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** One terminal detail row with a fixed translated label and independently scrolling value. */
record CargoDetailLine(String label, String value, int color) {
    private static final String VALUE_MARKER = "\uF8FF";
    private static final CargoDetailLine EMPTY = new CargoDetailLine("", "", 0);

    CargoDetailLine {
        label = label == null ? "" : label;
        value = value == null ? "" : value;
    }

    static CargoDetailLine empty() {
        return EMPTY;
    }

    static CargoDetailLine translated(String translationKey, Object value, int color) {
        String formatted = Component.translatable(translationKey, VALUE_MARKER).getString();
        int marker = formatted.indexOf(VALUE_MARKER);
        if (marker < 0) return new CargoDetailLine("", formatted, color);
        return new CargoDetailLine(formatted.substring(0, marker),
            String.valueOf(value) + formatted.substring(marker + VALUE_MARKER.length()), color);
    }

    boolean isEmpty() {
        return label.isBlank() && value.isBlank();
    }

    void render(GuiGraphics graphics, Font font, int x, int y, int width,
                int screenLeft, int screenTop) {
        CargoScrollingText.drawLabeled(graphics, font, label, value,
            x, y, width, color, false, screenLeft, screenTop);
    }
}
