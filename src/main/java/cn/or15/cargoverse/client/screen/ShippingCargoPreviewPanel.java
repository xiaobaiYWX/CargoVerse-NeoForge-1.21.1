package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.preview.CargoStructurePreview;
import cn.or15.cargoverse.menu.ShippingTerminalMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class ShippingCargoPreviewPanel {
    void render(GuiGraphics graphics, Font font, ShippingTerminalMenu menu, ShippingTerminalMenu.CargoEntry selected) {
        ShippingTerminalLayout.Rect area = ShippingTerminalLayout.contentArea(ShippingTerminalLayout.MODEL_X,
            ShippingTerminalLayout.MODEL_Y, ShippingTerminalLayout.MODEL_W, ShippingTerminalLayout.MODEL_H, 10, 10);
        if (selected == null) {
            CargoCompactText.draw(graphics, font, text("label.no_cargo_selected"), area.x() + 8, area.y() + area.height() / 2 - 4, 0xD0D0D0, false);
            return;
        }
        CargoStructurePreview.draw(graphics, font, menu.getStructurePreview(selected.cargoDefinitionId()),
            area.x(), area.y(), area.width(), area.height(), 0xD0D0D0, text("label.preview_unavailable"));
    }

    private static String text(String key) { return Component.translatable("screen.cargoverse.shipping_terminal." + key).getString(); }
}
