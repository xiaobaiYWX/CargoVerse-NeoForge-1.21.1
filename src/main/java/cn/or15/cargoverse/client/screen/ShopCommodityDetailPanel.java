package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class ShopCommodityDetailPanel {
    void render(GuiGraphics graphics, Font font, ShopTerminalMenu.CommodityEntry entry) {
        if (entry == null) {
            CargoEmptyState.render(graphics, font, ShopTerminalLayout.INFO_X, ShopTerminalLayout.INFO_Y,
                ShopTerminalLayout.INFO_W, ShopTerminalLayout.INFO_H);
            return;
        }
        int x = ShopTerminalLayout.INFO_X + 5, y = ShopTerminalLayout.INFO_Y + 14;
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.item_count", entry.count()), x, y, 0xFFB9C9D9, false);
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.required_license", entry.requiredLicense()), x, y + 9, 0xFFB9C9D9, false);
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.required_prosperity", (int) entry.requiredProsperity()), x, y + 18, 0xFFB9C9D9, false);
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.stock", entry.stockRemaining()), x, y + 27, 0xFFB9C9D9, false);
    }
}
