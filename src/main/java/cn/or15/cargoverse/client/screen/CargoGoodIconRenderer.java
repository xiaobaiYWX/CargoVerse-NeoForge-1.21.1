package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

final class CargoGoodIconRenderer {
    private static final int ICON_SIZE = 18;
    private static final int STEP_X = 21;
    private static final int STEP_Y = 19;

    private CargoGoodIconRenderer() {
    }

    static Component render(GuiGraphics graphics, List<String> cargoGoods, int x, int y, int width,
                            int mouseX, int mouseY) {
        if (cargoGoods == null || cargoGoods.isEmpty()) return null;
        int columns = Math.max(1, width / STEP_X);
        Component hovered = null;
        for (int i = 0; i < cargoGoods.size(); i++) {
            String type = CargoGood.normalize(cargoGoods.get(i));
            int cellX = x + (i % columns) * STEP_X;
            int cellY = y + (i / columns) * STEP_Y;
            TradePointCargoIconRenderer.render(graphics, type, cellX, cellY, ICON_SIZE);
            if (mouseX >= cellX && mouseX < cellX + ICON_SIZE && mouseY >= cellY && mouseY < cellY + ICON_SIZE) {
                hovered = cn.or15.cargoverse.client.CargoGoodNames.name(type);
            }
        }
        return hovered;
    }

}
