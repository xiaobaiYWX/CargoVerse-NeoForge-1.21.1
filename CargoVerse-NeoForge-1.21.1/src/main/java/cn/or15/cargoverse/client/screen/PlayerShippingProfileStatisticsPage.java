package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.ProsperityArtwork;
import cn.or15.cargoverse.client.gui.TradePointDisplayValues;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Career totals and successful natural-station transactions in the handbook. */
final class PlayerShippingProfileStatisticsPage {
    private static final String LANG = "screen.cargoverse.player_shipping_profile.statistics.";
    private static final int INK = 0xFF70451F;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd")
        .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm")
        .withZone(ZoneId.systemDefault());
    private static final int TOTAL_TEXT_CENTER_X = 84;
    private static final int[] TOTAL_ROW_TOPS = {21, 52, 82, 113, 143, 173};
    private static final int VISIT_HEADER_CENTER_Y = 82;
    private static final int VISIT_ROW_HEIGHT = 12;
    private static final int VISIT_DATE_CENTER_X = 22;
    private static final int VISIT_STATION_CENTER_X = 66;
    private static final int VISIT_TIME_CENTER_X = 110;

    private PlayerShippingProfileStatisticsPage() {
    }

    static void renderLeft(PlayerShippingProfileContent.PageCanvas canvas,
                           PlayerShippingProfileViewData profile) {
        canvas.drawFittedAtCenter(text("title"), 64, 9, 42, 12, 0.85F, 0.43F, INK);
        var totals = profile.careerStatistics().totals();
        drawTotal(canvas, 0, "total_transport_mass", Component.literal(
            TradePointDisplayValues.tradeValue(totals.totalTransportMass()) + " Kpg"));
        drawTotal(canvas, 1, "total_carried_units",
            Component.translatable(LANG + "item_count", number(totals.totalCarriedItems())));
        drawTotal(canvas, 2, "completed_legs", Component.literal(number(totals.completedLegs())));
        drawTotal(canvas, 3, "cargo_purchase_spend", money(totals.totalCargoPurchaseSpend()));
        drawTotal(canvas, 4, "cargo_sale_revenue", money(totals.totalRevenue()));
        drawTotal(canvas, 5, "visited_trade_points", Component.literal(number(totals.visitedTradePointCount())));
    }

    static void renderRight(PlayerShippingProfileContent.PageCanvas canvas,
                            PlayerShippingProfileViewData profile) {
        var statistics = profile.careerStatistics();
        var preferred = statistics.preferredTradePoint();
        drawText(canvas, text("preferred_trade_point"), 92, 19, 67, 0.68F);
        if (preferred == null) {
            drawText(canvas, text("no_trades"), 92, 38, 65, 0.72F);
        } else {
            var icon = ProsperityArtwork.level(preferred.prosperityLevel());
            double scale = 46.0 / Math.max(icon.width(), icon.height());
            int width = (int) Math.round(icon.width() * scale);
            int height = (int) Math.round(icon.height() * scale);
            canvas.graphics().blit(ProsperityArtwork.ATLAS, canvas.screenX(32 - width / 2),
                canvas.screenY(34 - height / 2), width, height, icon.u(), icon.v(),
                icon.width(), icon.height(), ProsperityArtwork.ATLAS_SIZE, ProsperityArtwork.ATLAS_SIZE);
            drawStationName(canvas, preferred.name(), 92, 36, 66, 0.82F);
            drawText(canvas, money(preferred.amount()), 92, 49, 67, 0.85F);
        }

        canvas.drawFittedAtCenter(text("recent_visits"), 63, 64, 41, 12, 0.73F, 0.43F, INK);
        drawText(canvas, text("visit_date"), VISIT_DATE_CENTER_X, VISIT_HEADER_CENTER_Y, 30, 0.58F);
        drawText(canvas, text("visit_station"), VISIT_STATION_CENTER_X, VISIT_HEADER_CENTER_Y, 52, 0.58F);
        drawText(canvas, text("visit_time"), VISIT_TIME_CENTER_X, VISIT_HEADER_CENTER_Y, 30, 0.58F);
        for (int index = 0; index < statistics.recentVisits().size(); index++) {
            var visit = statistics.recentVisits().get(index);
            int y = VISIT_HEADER_CENTER_Y + (index + 1) * VISIT_ROW_HEIGHT;
            Instant completed = Instant.ofEpochMilli(visit.completedAtEpochMillis());
            String date = visit.completedAtEpochMillis() > 0 ? DATE.format(completed) : "-";
            String time = visit.completedAtEpochMillis() > 0 ? TIME.format(completed) : "-";
            drawText(canvas, Component.literal(date), VISIT_DATE_CENTER_X, y, 30, 0.55F);
            drawStationName(canvas, visit.stationName(), VISIT_STATION_CENTER_X, y, 52, 0.68F);
            drawText(canvas, Component.literal(time), VISIT_TIME_CENTER_X, y, 30, 0.59F);
        }
    }

    private static void drawTotal(PlayerShippingProfileContent.PageCanvas canvas, int row,
                                  String label, Component value) {
        int top = TOTAL_ROW_TOPS[row];
        drawText(canvas, text(label), TOTAL_TEXT_CENTER_X, top + 9, 78, 0.68F);
        drawText(canvas, value, TOTAL_TEXT_CENTER_X, top + 18, 78, 0.92F);
    }

    private static void drawStationName(PlayerShippingProfileContent.PageCanvas canvas,
                                        String name, int centerX, int centerY, int width, float scale) {
        Component title = Component.literal(name);
        int height = 10;
        var layout = canvas.drawFittedAtCenter(title, centerX, centerY, width, height, scale, 0.48F, INK);
        if (layout.truncated() && canvas.isMouseOver(centerX - width / 2, centerY - height / 2, width, height)) {
            var screen = Minecraft.getInstance().screen;
            if (screen != null) screen.setTooltipForNextRenderPass(title);
        }
    }

    private static void drawText(PlayerShippingProfileContent.PageCanvas canvas, Component text,
                                 int centerX, int centerY, int width, float scale) {
        canvas.drawFittedAtCenter(text, centerX, centerY, width, 9, scale, 0.43F, INK);
    }

    private static Component text(String key) {
        return Component.translatable(LANG + key);
    }

    private static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static Component money(long amount) {
        return Component.literal(number(amount) + " VB");
    }
}
