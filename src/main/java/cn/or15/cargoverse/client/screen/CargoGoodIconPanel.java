package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Shared renderer for terminal panels that present cargo types as hoverable icons. */
final class CargoGoodIconPanel {
    private CargoGoodIconPanel() {
    }

    static Component render(GuiGraphics graphics, Font font, Component title,
                            List<String> cargoGoods, int x, int y, int width, int height,
                            int mouseX, int mouseY) {
        CargoCompactText.draw(graphics, font, title, x, y, 0xF2F2F2, false);
        if (cargoGoods.isEmpty()) {
            CargoEmptyState.render(graphics, font, x, y, width, height);
            return null;
        }
        return CargoGoodIconRenderer.render(graphics, cargoGoods, x, y + 13, width, mouseX, mouseY);
    }
}
