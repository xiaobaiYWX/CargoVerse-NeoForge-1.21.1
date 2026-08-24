package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.SolidProgressBar;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

final class TradePointOutputResourcesPanel {
    private static final SolidProgressBar PROGRESS = new SolidProgressBar(
        93, 11, 0xFF2A160B, 0xFFD19A45, 0xFF8C5A2F);

    void renderBackground(GuiGraphics graphics, int left, int top) {
        UiSkin.drawCargoVersePanel(graphics, left + TradePointScreenLayout.OUTPUT_X,
            top + TradePointScreenLayout.OUTPUT_Y, TradePointScreenLayout.OUTPUT_W, TradePointScreenLayout.OUTPUT_H);
    }

    void render(GuiGraphics graphics, Font font, TradePointSnapshot snapshot) {
        int x = TradePointScreenLayout.OUTPUT_X;
        int y = TradePointScreenLayout.OUTPUT_Y;
        int inset = TradePointScreenLayout.PANEL_INSET;
        Component title = Component.translatable("screen.cargoverse.trade_point.output_resources");
        CargoCompactText.draw(graphics, font, trim(font, title, TradePointScreenLayout.OUTPUT_W - inset * 2),
            x + inset, y + inset, 0xFFEBD8B5, false);
        List<TradePointSupplyEntry> entries = snapshot.outputCargoUnitsEntries();
        if (entries.isEmpty()) {
            CargoCompactText.draw(graphics, font, Component.translatable(
                "screen.cargoverse.trade_point.output_resources.empty").withStyle(ChatFormatting.GRAY),
                x + inset, y + 42, 0xFFA0A0A0, false);
            return;
        }
        int rowY = y + 27;
        for (int index = 0; index < Math.min(6, entries.size()); index++) {
            TradePointSupplyEntry entry = entries.get(index);
            int currentY = rowY + index * 27;
            TradePointCargoIconRenderer.render(graphics, entry.cargoType(), x + inset, currentY - 5, 20);
            Component amount = Component.literal(String.format(Locale.ROOT, "%.0f/%.0f",
                entry.supply(), entry.maxSupply()));
            PROGRESS.render(graphics, x + 31, currentY, entry.supply(), entry.maxSupply());
            CargoCompactText.centered(graphics, font, amount,
                x + 31 + PROGRESS.width() / 2,
                currentY + (PROGRESS.height() - CargoCompactText.lineHeight(font)) / 2,
                0xFFFFFFFF, true);
        }
    }

    private static Component trim(Font font, Component text, int width) {
        return CargoCompactText.trim(font, text, width);
    }
}
