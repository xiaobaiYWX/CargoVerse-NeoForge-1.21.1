package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Legacy affix tooltip state only; CargoGoodIcon owns all cargo-good hover behavior. */
final class CargoIconTooltipState {
    private Component affix;

    void clear() {
        this.affix = null;
    }

    void setAffix(Component tooltip) { if (tooltip != null) this.affix = tooltip; }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (this.affix != null) {
            var screen = net.minecraft.client.Minecraft.getInstance().screen;
            if (screen != null) screen.setTooltipForNextRenderPass(this.affix);
        }
    }
}
