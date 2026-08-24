package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.ClientTerminalClock;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class TradePointInfoPanel {
    void renderBackground(GuiGraphics graphics, int left, int top) {
        UiSkin.drawCargoVersePanel(graphics, left + TradePointScreenLayout.INFO_X,
            top + TradePointScreenLayout.INFO_Y, TradePointScreenLayout.INFO_W, TradePointScreenLayout.INFO_H);
    }

    void render(GuiGraphics graphics, Font font, TradePointSnapshot snapshot, long remainingTicks) {
        int x = TradePointScreenLayout.INFO_X;
        int y = TradePointScreenLayout.INFO_Y;
        int width = TradePointScreenLayout.INFO_W;
        int inset = TradePointScreenLayout.PANEL_INSET;
        centered(graphics, font, trim(font, Component.literal(snapshot.displayName()), width - inset * 2),
            x + width / 2, y + 12, 0xFFFFFFFF);

        int activityX = x + 23;
        int activityY = y + 32;
        graphics.fill(activityX, activityY - 6, activityX + 60, activityY + 19, 0xFF2A160B);
        centered(graphics, font, Component.literal(percent(snapshot.activity())),
            x + width / 2, activityY + 2, 0xFFFFFFFF);
        centered(graphics, font, Component.translatable("screen.cargoverse.trade_point.activity"),
            x + width / 2, activityY + 23, 0xFFEFEFEF);

        int infoY = y + 70;
        CargoCompactText.draw(graphics, font, trim(font, Component.translatable(
            "screen.cargoverse.trade_point.info.recent_trades", snapshot.recentTradeCount()), width - inset * 2),
            x + inset, infoY, 0xFFEFEFEF, false);
        CargoCompactText.draw(graphics, font, trim(font, Component.translatable(
            "screen.cargoverse.trade_point.info.restock_time", ClientTerminalClock.formatTicks(snapshot.ticksPerDay())),
            width - inset * 2), x + inset, infoY + 13, 0xFFEFEFEF, false);
        CargoCompactText.draw(graphics, font, trim(font, Component.translatable(
            "screen.cargoverse.trade_point.info.display_count", snapshot.displayCount()), width - inset * 2),
            x + inset, infoY + 26, 0xFFEFEFEF, false);
        CargoCompactText.draw(graphics, font, trim(font, Component.translatable(
            "screen.cargoverse.trade_point.info.next_day", ClientTerminalClock.formatTicks(remainingTicks)),
            width - inset * 2), x + inset, infoY + 39, 0xFFEFEFEF, false);
    }

    private static String percent(double value) {
        return Math.round(Math.max(0.0D, Math.min(1.0D, value)) * 100.0D) + "%";
    }

    private static Component trim(Font font, Component text, int width) {
        return CargoCompactText.trim(font, text, width);
    }

    private static void centered(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        CargoCompactText.centered(graphics, font, text, x, y, color, false);
    }

}
