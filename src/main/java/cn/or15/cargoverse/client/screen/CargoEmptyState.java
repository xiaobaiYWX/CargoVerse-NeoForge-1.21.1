package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Shared centered empty-state renderer for terminal panels. */
final class CargoEmptyState {
    private static final String TEXT = "No Data";
    private static final int COLOR = 0x888888;

    private CargoEmptyState() {
    }

    static void render(GuiGraphics graphics, Font font, int x, int y, int width, int height) {
        CargoCompactText.centered(graphics, font, TEXT, x + width / 2,
            y + Math.max(0, (height - font.lineHeight) / 2), COLOR, false);
    }
}
