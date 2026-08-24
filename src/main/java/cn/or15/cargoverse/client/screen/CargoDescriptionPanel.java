package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.CargoDescriptionText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;

/** Shared, stateful renderer for the scrollable cargo-description area used by cargo terminals. */
final class CargoDescriptionPanel {
    private static final int LINE_HEIGHT = 11;
    private static final int TEXT_COLOR = 0xD8B85C;
    private static final int HINT_COLOR = 0xA9B7C6;

    private int scrollOffset;

    void reset() {
        this.scrollOffset = 0;
    }

    void render(GuiGraphics graphics, Font font, String description, int x, int y, int width, int visibleLines) {
        List<FormattedCharSequence> lines = lines(font, description, width);
        this.scrollOffset = clampOffset(lines.size(), visibleLines);
        for (int i = 0; i < visibleLines && this.scrollOffset + i < lines.size(); i++) {
            CargoCompactText.draw(graphics, font, lines.get(this.scrollOffset + i),
                x, y + i * LINE_HEIGHT, TEXT_COLOR, false);
        }
        if (lines.size() > visibleLines) {
            CargoCompactText.draw(graphics, font, "↕", x + width - 7, y, HINT_COLOR, false);
        }
    }

    void scroll(Font font, String description, int width, int visibleLines, double scrollY) {
        int lineCount = lines(font, description, width).size();
        this.scrollOffset = Mth.clamp(
            this.scrollOffset + (scrollY < 0 ? 1 : -1),
            0,
            Math.max(0, lineCount - visibleLines)
        );
    }

    boolean contains(double mouseX, double mouseY, int screenLeft, int screenTop, int x, int y, int width, int height) {
        double localX = mouseX - screenLeft;
        double localY = mouseY - screenTop;
        return localX >= x && localX < x + width && localY >= y && localY < y + height;
    }

    private int clampOffset(int lineCount, int visibleLines) {
        return Mth.clamp(this.scrollOffset, 0, Math.max(0, lineCount - visibleLines));
    }

    private static List<FormattedCharSequence> lines(Font font, String description, int width) {
        return CargoDescriptionText.split(font, description == null ? "" : description,
            Math.max(1, width - 8));
    }
}
