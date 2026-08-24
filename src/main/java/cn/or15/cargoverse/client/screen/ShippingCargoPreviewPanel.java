package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.preview.CargoStructurePreview;
import cn.or15.cargoverse.menu.ShippingTerminalMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class ShippingCargoPreviewPanel {
    private static final int SAFE_INSET = 5;
    private static final float PREVIEW_SCALE = 1.1F;

    void render(GuiGraphics graphics, Font font, ShippingTerminalMenu menu, ShippingTerminalMenu.CargoEntry selected) {
        CargoScreenLayout.Rect area = new CargoScreenLayout.Rect(
            ShippingTerminalLayout.MODEL_X + SAFE_INSET,
            ShippingTerminalLayout.MODEL_Y + SAFE_INSET,
            ShippingTerminalLayout.MODEL_W - SAFE_INSET * 2,
            ShippingTerminalLayout.MODEL_H - SAFE_INSET * 2);
        if (selected == null) {
            CargoEmptyState.render(graphics, font, area.x(), area.y(), area.width(), area.height());
            return;
        }
        CargoStructurePreview.draw(graphics, font, menu.getStructurePreview(selected.cargoDefinitionId()),
            area.x(), area.y(), area.width(), area.height(), 0xD0D0D0,
            text("label.preview_unavailable"), PREVIEW_SCALE);
    }

    private static String text(String key) { return Component.translatable("screen.cargoverse.shipping_terminal." + key).getString(); }
}
