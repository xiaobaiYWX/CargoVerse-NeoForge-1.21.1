package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ShopCartPileRenderer {
    private static final int CENTER_X = ShopTerminalLayout.PREVIEW_X + ShopTerminalLayout.PREVIEW_W - 44;
    private static final int CENTER_Y = ShopTerminalLayout.PREVIEW_Y + 51;
    private static final int RADIUS = 35;

    void render(GuiGraphics graphics, Font font, ShopCartState cart,
                List<ShopTerminalMenu.CommodityEntry> commodities, int screenLeft, int screenTop) {
        if (cart.isEmpty()) {
            CargoEmptyState.render(graphics, font, ShopTerminalLayout.PREVIEW_X, ShopTerminalLayout.PREVIEW_Y,
                ShopTerminalLayout.PREVIEW_W, ShopTerminalLayout.PREVIEW_H);
            return;
        }
        pileArea(graphics);
        for (int i = 0; i < cart.visualIcons().size(); i++) {
            ShopCartState.VisualIcon icon = cart.visualIcons().get(i);
            ShopTerminalMenu.CommodityEntry commodity = byId(commodities, icon.commodityId());
            if (commodity == null) continue;
            ItemStack stack = ShopItemPresentation.stack(commodity.itemId());
            if (!stack.isEmpty()) pileIcon(graphics, stack, icon.slot(), i);
        }
        int x = ShopTerminalLayout.PREVIEW_X + 8, y = ShopTerminalLayout.PREVIEW_Y + 20;
        totals(graphics, font, cart, commodities);
        int row = 0;
        for (Map.Entry<String, Integer> line : cart.quantities().entrySet()) {
            ShopTerminalMenu.CommodityEntry commodity = byId(commodities, line.getKey());
            if (commodity == null) continue;
            int lineY = y + row * 11;
            if (lineY > ShopTerminalLayout.PREVIEW_Y + ShopTerminalLayout.PREVIEW_H - 12) { CargoCompactText.draw(graphics, font, "...", x, lineY, 0xFFB9C9D9, false); break; }
            Component text = lineText(commodity, line.getValue());
            int textWidth = cartLineWidth(x);
            CargoScrollingText.draw(graphics, font, text, x, lineY, textWidth,
                0xFFFFFFFF, false, screenLeft, screenTop);
            CargoCompactText.draw(graphics, font, "-", x + textWidth + 3, lineY, 0xFFFF9A8A, false);
            row++;
        }
    }

    String removeIdAt(int x, int y, ShopCartState cart, List<ShopTerminalMenu.CommodityEntry> commodities) {
        int lineX = ShopTerminalLayout.PREVIEW_X + 8, lineY = ShopTerminalLayout.PREVIEW_Y + 20, row = 0;
        for (Map.Entry<String, Integer> line : cart.quantities().entrySet()) {
            ShopTerminalMenu.CommodityEntry commodity = byId(commodities, line.getKey());
            if (commodity == null) continue;
            int currentY = lineY + row * 11;
            if (currentY > ShopTerminalLayout.PREVIEW_Y + ShopTerminalLayout.PREVIEW_H - 12) break;
            int removeX = lineX + cartLineWidth(lineX) + 3;
            if (x >= removeX && x < removeX + 10 && y >= currentY && y < currentY + 10) return line.getKey();
            row++;
        }
        return null;
    }

    private void totals(GuiGraphics graphics, Font font, ShopCartState cart, List<ShopTerminalMenu.CommodityEntry> commodities) {
        Map<String, Integer> totals = new LinkedHashMap<>();
        cart.quantities().forEach((id, units) -> { ShopTerminalMenu.CommodityEntry item = byId(commodities, id); if (item != null) totals.merge(item.currencyId(), item.price() * units, Integer::sum); });
        int row = 0, y = ShopTerminalLayout.PREVIEW_Y + ShopTerminalLayout.PREVIEW_H - 22;
        for (Map.Entry<String, Integer> total : totals.entrySet()) {
            CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.shop.cart.total", ShopItemPresentation.price(total.getKey(), total.getValue())), ShopTerminalLayout.PREVIEW_X + 8, y + row++ * 11, 0xFFE8D36A, false);
        }
    }

    private void pileArea(GuiGraphics graphics) {
        for (int dy = -RADIUS; dy <= RADIUS; dy += 2) { int half = (int) Math.sqrt(RADIUS * RADIUS - dy * dy); graphics.fill(CENTER_X - half, CENTER_Y + dy, CENTER_X + half, CENTER_Y + dy + 2, 0x2230180C); }
        for (int dy = -RADIUS; dy <= RADIUS; dy += 4) { int half = (int) Math.sqrt(RADIUS * RADIUS - dy * dy); graphics.fill(CENTER_X - half, CENTER_Y + dy, CENTER_X + half, CENTER_Y + dy + 1, 0x183A2A18); }
    }

    private void pileIcon(GuiGraphics graphics, ItemStack stack, int slot, int drawIndex) {
        double angle = slot * 2.399963229728653D;
        double normalized = Math.min(1, Math.floorMod(slot, ShopCartState.MAX_VISUAL_ICONS) / (double) (ShopCartState.MAX_VISUAL_ICONS - 1));
        double radius = (0.26 + Math.sqrt(normalized) * 0.74) * RADIUS * 0.78 + (noise(slot, 17) - 0.5) * 14;
        graphics.pose().pushPose();
        graphics.pose().translate(CENTER_X + Math.cos(angle) * radius, CENTER_Y + Math.sin(angle) * radius, 160 + drawIndex * 8);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) (noise(slot, 43) * 24 - 12)));
        graphics.pose().scale(1.1F, 1.1F, 1);
        graphics.renderItem(stack, -8, -8);
        graphics.pose().popPose();
    }

    private static Component lineText(ShopTerminalMenu.CommodityEntry commodity, int units) { return Component.literal("").append(ShopItemPresentation.name(commodity)).append(Component.literal(" x" + commodity.count() * units)); }
    private static int cartLineWidth(int lineX) { return Math.max(1, CENTER_X - RADIUS - lineX - 4); }
    private static ShopTerminalMenu.CommodityEntry byId(List<ShopTerminalMenu.CommodityEntry> entries, String id) { for (var entry : entries) if (entry.id().equals(id)) return entry; return null; }
    private static double noise(int index, int salt) { int value = index * 1103515245 + salt * 12345; value ^= value >>> 16; return (value & 0x7fffffff) / (double) 0x7fffffff; }
}
