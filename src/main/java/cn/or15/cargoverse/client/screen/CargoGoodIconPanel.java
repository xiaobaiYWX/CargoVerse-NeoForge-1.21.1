package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGoodIcon;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Layout only; individual goods and their tooltips belong to CargoGoodIcon. */
final class CargoGoodIconPanel {
    private CargoGoodIconPanel() {
    }

    static void render(GuiGraphics graphics, Font font, Component title,
                       List<String> cargoGoods, int x, int y, int width, int height) {
        CargoCompactText.draw(graphics, font, title, x, y, 0xF2F2F2, false);
        if (cargoGoods.isEmpty()) {
            CargoEmptyState.render(graphics, font, x, y, width, height);
            return;
        }
        CargoGoodIcon.renderGrid(graphics, cargoGoods, x, y + 13, width, 18, 3, 1);
    }
}
