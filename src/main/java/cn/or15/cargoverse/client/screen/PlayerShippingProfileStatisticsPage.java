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
    private static final int FIRST_VISIT_ROW = 88;
    private static final int VISIT_ROW_HEIGHT = 12;

    private PlayerShippingProfileStatisticsPage() {
    }

    static void renderLeft(PlayerShippingProfileContent.PageCanvas canvas,
                           PlayerShippingProfileViewData profile) {
        drawText(canvas, text("title"), 64, 6, 43, 0.85F);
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
        drawText(canvas, text("preferred_trade_point"), 92, 15, 67, 0.68F);
        if (preferred == null) {
            drawText(canvas, text("no_trades"), 92, 34, 65, 0.72F);
        } else {
            var icon = ProsperityArtwork.level(preferred.prosperityLevel());
            double scale = 46.0 / Math.max(icon.width(), icon.height());
            int width = (int) Math.round(icon.width() * scale);
            int height = (int) Math.round(icon.height() * scale);
            canvas.graphics().blit(ProsperityArtwork.ATLAS, canvas.screenX(32 - width / 2),
                canvas.screenY(34 - height / 2), width, height, icon.u(), icon.v(),
                icon.width(), icon.height(), ProsperityArtwork.ATLAS_SIZE, ProsperityArtwork.ATLAS_SIZE);
            drawStationName(canvas, preferred.name(), 92, 31, 67, 0.82F);
            drawText(canvas, money(preferred.amount()), 92, 45, 67, 0.85F);
        }

        drawText(canvas, text("recent_visits"), 63, 63, 41, 0.73F);
        drawText(canvas, text("visit_date"), 22, 79, 30, 0.58F);
        drawText(canvas, text("visit_station"), 66, 79, 53, 0.58F);
        drawText(canvas, text("visit_time"), 110, 79, 31, 0.58F);
        for (int index = 0; index < statistics.recentVisits().size(); index++) {
            var visit = statistics.recentVisits().get(index);
            int y = FIRST_VISIT_ROW + index * VISIT_ROW_HEIGHT + 3;
            Instant completed = Instant.ofEpochMilli(visit.completedAtEpochMillis());
            String date = visit.completedAtEpochMillis() > 0 ? DATE.format(completed) : "-";
            String time = visit.completedAtEpochMillis() > 0 ? TIME.format(completed) : "-";
            drawText(canvas, Component.literal(date), 22, y, 30, 0.55F);
            drawStationName(canvas, visit.stationName(), 66, y, 52, 0.68F);
            drawText(canvas, Component.literal(time), 110, y, 31, 0.59F);
        }
    }

    private static void drawTotal(PlayerShippingProfileContent.PageCanvas canvas, int row,
                                  String label, Component value) {
        int top = TOTAL_ROW_TOPS[row];
        drawText(canvas, text(label), TOTAL_TEXT_CENTER_X, top + 5, 78, 0.68F);
        drawText(canvas, value, TOTAL_TEXT_CENTER_X, top + 14, 78, 0.92F);
    }

    private static void drawStationName(PlayerShippingProfileContent.PageCanvas canvas,
                                        String name, int centerX, int y, int width, float scale) {
        int sourceWidth = (int) (width / scale);
        String visible = name;
        if (canvas.font().width(name) > sourceWidth) {
            String suffix = "...";
            visible = canvas.font().plainSubstrByWidth(name, sourceWidth - canvas.font().width(suffix)) + suffix;
            if (canvas.isMouseOver(centerX - width / 2, y - 1, width, 10)) {
                var screen = Minecraft.getInstance().screen;
                if (screen != null) screen.setTooltipForNextRenderPass(Component.literal(name));
            }
        }
        canvas.drawScaledCenteredAt(Component.literal(visible), centerX, y, scale, INK);
    }

    private static void drawText(PlayerShippingProfileContent.PageCanvas canvas, Component text,
                                 int centerX, int y, int width, float scale) {
        float fitted = Math.min(scale, width / (float) Math.max(1, canvas.font().width(text)));
        canvas.drawScaledCenteredAt(text, centerX, y, fitted, INK);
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
