package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class ShopCommodityDetailPanel {
    void render(GuiGraphics graphics, Font font, ShopTerminalMenu.CommodityEntry entry) {
        if (entry == null) {
            CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.placeholder.preview"),
                ShopTerminalLayout.PREVIEW_X + 58, ShopTerminalLayout.PREVIEW_Y + 72, 0xFFB9C9D9, false);
            return;
        }
        int x = ShopTerminalLayout.INFO_X + 8, y = ShopTerminalLayout.INFO_Y + 25;
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.item_count", entry.count()), x, y, 0xFFB9C9D9, false);
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.required_license", entry.requiredLicense()), x, y + 14, 0xFFB9C9D9, false);
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.required_prosperity", (int) entry.requiredProsperity()), x, y + 28, 0xFFB9C9D9, false);
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.info.stock", entry.stockRemaining()), x, y + 42, 0xFFB9C9D9, false);
    }
}
