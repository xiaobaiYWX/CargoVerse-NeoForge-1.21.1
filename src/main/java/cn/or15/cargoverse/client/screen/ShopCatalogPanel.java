package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

final class ShopCatalogPanel {
    private int selectedIndex = -1;

    ShopTerminalMenu.CommodityEntry selected(List<ShopTerminalMenu.CommodityEntry> entries) {
        return selectedIndex >= 0 && selectedIndex < entries.size() ? entries.get(selectedIndex) : null;
    }

    boolean selectAt(int x, int y, List<ShopTerminalMenu.CommodityEntry> entries) {
        if (x < ShopTerminalLayout.ENTRY_X || x > ShopTerminalLayout.LIST_X + ShopTerminalLayout.LIST_W - 8
            || y < ShopTerminalLayout.ENTRY_Y || y >= ShopTerminalLayout.LIST_Y + ShopTerminalLayout.LIST_H - 8) return false;
        int index = (y - ShopTerminalLayout.ENTRY_Y) / ShopTerminalLayout.ENTRY_H;
        if (index < 0 || index >= entries.size()) return false;
        selectedIndex = index;
        return true;
    }

    void render(GuiGraphics graphics, Font font, List<ShopTerminalMenu.CommodityEntry> entries) {
        if (entries.isEmpty()) {
            CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.placeholder.empty_list"),
                ShopTerminalLayout.LIST_X + 18, ShopTerminalLayout.LIST_Y + 118, 0xFFB9C9D9, false);
            return;
        }
        int maxRows = Math.max(0, (ShopTerminalLayout.LIST_Y + ShopTerminalLayout.LIST_H - 8 - ShopTerminalLayout.ENTRY_Y) / ShopTerminalLayout.ENTRY_H);
        int right = ShopTerminalLayout.LIST_X + ShopTerminalLayout.LIST_W - UiSkin.CAROVERSE_PANEL_BORDER;
        for (int i = 0; i < Math.min(entries.size(), maxRows); i++) {
            ShopTerminalMenu.CommodityEntry entry = entries.get(i);
            int y = ShopTerminalLayout.ENTRY_Y + i * ShopTerminalLayout.ENTRY_H;
            if (i == selectedIndex) graphics.fill(ShopTerminalLayout.LIST_X + UiSkin.CAROVERSE_PANEL_BORDER, y - 2, right, y + ShopTerminalLayout.ENTRY_H - 4, 0x99446EA6);
            CargoCompactText.draw(graphics, font, ShopItemPresentation.name(entry), ShopTerminalLayout.ENTRY_X, y, 0xFFFFFFFF, false);
            CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.list.price", ShopItemPresentation.price(entry.currencyId(), entry.price())), ShopTerminalLayout.ENTRY_X, y + 12, 0xFFE8D36A, false);
            int iconX = right - 38;
            var stack = ShopItemPresentation.stack(entry.itemId());
            if (!stack.isEmpty()) graphics.renderItem(stack, iconX, y + 6);
            CargoCompactText.draw(graphics, font, Component.literal("x " + entry.count()), iconX + 19, y + 10, 0xFFFFFFFF, false);
        }
    }
}
