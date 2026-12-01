package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.handbook.HandbookArtwork;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import cn.or15.cargoverse.player.RecentNaturalTrade;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Recent natural trade points on the map chapter's left page. */
final class PlayerShippingProfileRecentTradesPage {
    private static final int INK = 0xFF70451F;
    private static final String LANG = "screen.cargoverse.player_shipping_profile.recent_trades.";
    private static final int ROW_STEP = 66;
    private static final int DATE_COLUMN_CENTER = 28;
    private static final int DATE_COLUMN_WIDTH = 44;
    private static final int SHOW_BUTTON_X = 114;
    private static final int SHOW_BUTTON_Y = 15;
    private static final int SHOW_BUTTON_WIDTH = 12;
    private static final int SHOW_BUTTON_HEIGHT = 10;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd")
        .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
        .withZone(ZoneId.systemDefault());

    private PlayerShippingProfileRecentTradesPage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        var trades = profile.careerStatistics().recentNaturalTrades();
        canvas.drawFittedAtCenter(Component.translatable(LANG + "title"), 65, 9, 46, 12, 0.7F, 0.5F, INK);
        if (trades.isEmpty()) {
            canvas.drawFittedAtCenter(Component.translatable(LANG + "empty"),
                DATE_COLUMN_CENTER, 33, DATE_COLUMN_WIDTH, 14, 0.75F, 0.5F, INK);
            return;
        }
        for (int index = 0; index < trades.size(); index++) {
            var trade = trades.get(index);
            int y = index * ROW_STEP;
            Instant completed = Instant.ofEpochMilli(trade.completedAtEpochMillis());
            canvas.drawFittedAtCenter(Component.literal(DATE.format(completed)),
                DATE_COLUMN_CENTER, y + 32, DATE_COLUMN_WIDTH, 9, 0.7F, 0.48F, INK);
            canvas.drawFittedAtCenter(Component.literal(TIME.format(completed)),
                DATE_COLUMN_CENTER, y + 44, DATE_COLUMN_WIDTH, 9, 0.7F, 0.48F, INK);
            canvas.drawFitted(Component.literal(trade.stationName()), 59, y + 28, 66, 13, 0.73F, 0.5F, INK);
            var pos = trade.position();
            canvas.drawFitted(Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()),
                59, y + 44, 66, 10, 0.55F, 0.42F, INK);
            drawShowButton(canvas, y, isCurrentDimension(trade));
        }
    }

    static boolean isCurrentDimension(RecentNaturalTrade trade) {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().location().equals(trade.dimension());
    }

    static void renderTooltip(GuiGraphics graphics, Font font, int bookLeft, int bookTop,
                              int mouseX, int mouseY, PlayerShippingProfileViewData profile) {
        var trades = profile.careerStatistics().recentNaturalTrades();
        int index = showOnMapIndexAt(mouseX, mouseY, bookLeft, bookTop, trades.size());
        if (index < 0) return;
        var trade = trades.get(index);
        Component text = isCurrentDimension(trade) ? Component.translatable(LANG + "show_on_map")
            : Component.translatable(LANG + "different_dimension", trade.dimension().toString());
        graphics.renderTooltip(font, text, mouseX, mouseY);
    }

    static int showOnMapIndexAt(double mouseX, double mouseY,
                                int bookLeft, int bookTop, int tradeCount) {
        int x = PlayerShippingProfileLayout.LEFT_PAGE.screenX(bookLeft, SHOW_BUTTON_X);
        if (mouseX < x || mouseX >= x + SHOW_BUTTON_WIDTH) return -1;
        for (int index = 0; index < Math.min(RecentNaturalTrade.MAX_STATIONS, tradeCount); index++) {
            int y = PlayerShippingProfileLayout.LEFT_PAGE.screenY(bookTop,
                SHOW_BUTTON_Y + index * ROW_STEP);
            if (mouseY >= y && mouseY < y + SHOW_BUTTON_HEIGHT) return index;
        }
        return -1;
    }

    private static void drawShowButton(PlayerShippingProfileContent.PageCanvas canvas,
                                       int y, boolean enabled) {
        var graphics = canvas.graphics();
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, enabled ? 1.0F : 0.35F);
        try {
            HandbookArtwork.SHOW_ON_MAP.draw(graphics, HandbookArtwork.ATLAS, canvas.screenX(SHOW_BUTTON_X),
                canvas.screenY(y + SHOW_BUTTON_Y), SHOW_BUTTON_WIDTH, SHOW_BUTTON_HEIGHT);
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (enabled) canvas.buttonFeedback(SHOW_BUTTON_X, y + SHOW_BUTTON_Y, SHOW_BUTTON_WIDTH, SHOW_BUTTON_HEIGHT);
    }
}
