package cn.or15.cargoverse.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * Compact reusable solid-color progress bar.
 */
public final class SolidProgressBar {
    private final int width;
    private final int height;
    private final int trackColor;
    private final int fillColor;
    private final int borderColor;

    public SolidProgressBar(int width, int height, int trackColor, int fillColor, int borderColor) {
        this.width = Math.max(3, width);
        this.height = Math.max(3, height);
        this.trackColor = trackColor;
        this.fillColor = fillColor;
        this.borderColor = borderColor;
    }

    public void render(GuiGraphics graphics, int x, int y, double current, double maximum) {
        renderProgress(graphics, x, y, maximum <= 0.0D ? 0.0D : current / maximum);
    }

    public void render(GuiGraphics graphics, Font font, int x, int y, double current, double maximum, Component label) {
        render(graphics, x, y, current, maximum);
        if (font == null || label == null) {
            return;
        }
        int textX = x + Math.max(1, (this.width - font.width(label)) / 2);
        int textY = y + Math.max(1, (this.height - font.lineHeight) / 2);
        graphics.drawString(font, label, textX, textY, 0xFFFFFFFF, true);
    }

    public void renderProgress(GuiGraphics graphics, int x, int y, double progress) {
        double clamped = Math.max(0.0D, Math.min(1.0D, progress));
        int innerWidth = this.width - 2;
        int filledWidth = (int) Math.round(innerWidth * clamped);
        graphics.fill(x, y, x + this.width, y + this.height, this.borderColor);
        graphics.fill(x + 1, y + 1, x + this.width - 1, y + this.height - 1, this.trackColor);
        if (filledWidth > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + filledWidth, y + this.height - 1, this.fillColor);
        }
    }

    public int width() {
        return this.width;
    }

    public int height() {
        return this.height;
    }
}
