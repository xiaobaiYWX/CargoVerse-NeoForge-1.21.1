package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Collects icon hover results and applies a stable tooltip priority. */
final class CargoIconTooltipState {
    private Component affix;
    private Component cargoType;

    void clear() {
        this.affix = null;
        this.cargoType = null;
    }

    void setAffix(Component tooltip) { if (tooltip != null) this.affix = tooltip; }
    void setCargoType(Component tooltip) { if (tooltip != null) this.cargoType = tooltip; }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        Component tooltip = this.affix != null ? this.affix : this.cargoType;
        if (tooltip != null) graphics.renderTooltip(font, tooltip, mouseX, mouseY);
    }
}
