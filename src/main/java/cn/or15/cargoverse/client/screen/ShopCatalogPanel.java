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
        if (x < ShopTerminalLayout.ENTRY_X || x > ShopTerminalLayout.LIST_X + ShopTerminalLayout.LIST_W - 5
            || y < ShopTerminalLayout.ENTRY_Y || y >= ShopTerminalLayout.LIST_Y + ShopTerminalLayout.LIST_H - 5) return false;
        int index = (y - ShopTerminalLayout.ENTRY_Y) / ShopTerminalLayout.ENTRY_H;
        if (index < 0 || index >= entries.size()) return false;
        selectedIndex = index;
        return true;
    }

    void render(GuiGraphics graphics, Font font, List<ShopTerminalMenu.CommodityEntry> entries,
                int screenLeft, int screenTop) {
        if (entries.isEmpty()) {
            CargoEmptyState.render(graphics, font, ShopTerminalLayout.LIST_X, ShopTerminalLayout.LIST_Y,
                ShopTerminalLayout.LIST_W, ShopTerminalLayout.LIST_H);
            return;
        }
        int maxRows = Math.max(0, (ShopTerminalLayout.LIST_Y + ShopTerminalLayout.LIST_H - 5 - ShopTerminalLayout.ENTRY_Y) / ShopTerminalLayout.ENTRY_H);
        int right = ShopTerminalLayout.LIST_X + ShopTerminalLayout.LIST_W - UiSkin.CAROVERSE_PANEL_BORDER;
        for (int i = 0; i < Math.min(entries.size(), maxRows); i++) {
            ShopTerminalMenu.CommodityEntry entry = entries.get(i);
            int y = ShopTerminalLayout.ENTRY_Y + i * ShopTerminalLayout.ENTRY_H;
            if (i == selectedIndex) graphics.fill(ShopTerminalLayout.LIST_X + UiSkin.CAROVERSE_PANEL_BORDER, y - 2, right, y + ShopTerminalLayout.ENTRY_H - 4, 0x99446EA6);
            int iconX = right - 25;
            CargoScrollingText.draw(graphics, font, ShopItemPresentation.name(entry),
                ShopTerminalLayout.ENTRY_X, y, iconX - ShopTerminalLayout.ENTRY_X - 2,
                0xFFFFFFFF, false, screenLeft, screenTop);
            CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.list.price", ShopItemPresentation.price(entry.currencyId(), entry.price())), ShopTerminalLayout.ENTRY_X, y + 11, 0xFFE8D36A, false);
            var stack = ShopItemPresentation.stack(entry.itemId());
            if (!stack.isEmpty()) graphics.renderItem(stack, iconX, y + 4);
            CargoCompactText.draw(graphics, font, Component.literal("x" + entry.count()), iconX + 16, y + 8, 0xFFFFFFFF, false);
        }
    }
}
