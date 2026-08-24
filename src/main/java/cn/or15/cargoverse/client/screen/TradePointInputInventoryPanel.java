package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.SegmentedTextureProgressBar;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;

final class TradePointInputInventoryPanel {
    private static final ResourceLocation SUPPLY_BOX = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/trade_point/supply_box.png");
    private static final SegmentedTextureProgressBar PROGRESS = new SegmentedTextureProgressBar(
        SUPPLY_BOX, 10, 18, 18, 17, 36, 30, 0.24F);

    void renderBackground(GuiGraphics graphics, int left, int top) {
        UiSkin.drawCargoVersePanel(graphics, left + TradePointScreenLayout.INPUT_X,
            top + TradePointScreenLayout.INPUT_Y, TradePointScreenLayout.INPUT_W, TradePointScreenLayout.INPUT_H);
    }

    void render(GuiGraphics graphics, Font font, TradePointSnapshot snapshot) {
        int x = TradePointScreenLayout.INPUT_X;
        int y = TradePointScreenLayout.INPUT_Y;
        int inset = TradePointScreenLayout.PANEL_INSET;
        CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.trade_point.supply"),
            x + inset, y + inset, 0xFFEBD8B5, false);
        List<TradePointSupplyEntry> entries = snapshot.supplyEntries();
        if (entries.isEmpty()) {
            CargoCompactText.draw(graphics, font, Component.translatable("screen.cargoverse.trade_point.supply.empty")
                .withStyle(ChatFormatting.GRAY), x + inset, y + 42, 0xFFA0A0A0, false);
            return;
        }
        int rowY = y + 30;
        for (int index = 0; index < Math.min(8, entries.size()); index++) {
            TradePointSupplyEntry entry = entries.get(index);
            int currentY = rowY + index * 19;
            TradePointCargoIconRenderer.render(graphics, entry.cargoType(), x + inset, currentY - 4, 20);
            Component type = Component.translatable(CargoType.translationKey(entry.cargoType()));
            CargoCompactText.draw(graphics, font, trim(font, type, 82), x + 31, currentY + 1, 0xFFEFEFEF, false);
            PROGRESS.render(graphics, x + 75, currentY - 2, entry.supply(), entry.maxSupply());
            CargoCompactText.draw(graphics, font, Component.literal(String.format(Locale.ROOT, "%.0f/%.0f",
                entry.supply(), entry.maxSupply())), x + 248, currentY + 3, 0xFFEFEFEF, false);
        }
    }

    private static Component trim(Font font, Component text, int width) {
        return CargoCompactText.trim(font, text, width);
    }
}
