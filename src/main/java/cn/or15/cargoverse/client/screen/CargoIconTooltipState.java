package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Collects icon hover results and applies a stable tooltip priority. */
final class CargoIconTooltipState {
    private Component affix;
    private Component cargoGood;

    void clear() {
        this.affix = null;
        this.cargoGood = null;
    }

    void setAffix(Component tooltip) { if (tooltip != null) this.affix = tooltip; }
    void setCargoGood(Component tooltip) { if (tooltip != null) this.cargoGood = tooltip; }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        Component tooltip = this.affix != null ? this.affix : this.cargoGood;
        if (tooltip != null) graphics.renderTooltip(font, tooltip, mouseX, mouseY);
    }
}
