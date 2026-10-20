package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoClassIcon;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.TradePointDisplayValues;
import cn.or15.cargoverse.player.PlayerCareerStatisticsViewData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Career-statistics labels and server-authored values. */
final class PlayerShippingProfileStatisticsPage {
    private static final String LANG =
        "screen.cargoverse.player_shipping_profile.statistics.";
    private static final int COLOR = 0xFF70451F;
    private static final float LABEL_SCALE = 0.45F;
    private static final int RECENT_DELIVERY_FIRST_ROW_Y = 91;
    private static final int RECENT_DELIVERY_ROW_HEIGHT = 12;
    private static final DateTimeFormatter DATE_FORMAT =
        DateTimeFormatter.ofPattern("yyyy/MM/dd")
            .withZone(ZoneId.systemDefault());

    private PlayerShippingProfileStatisticsPage() {
    }

    static void renderLeft(PlayerShippingProfileContent.PageCanvas canvas,
                           PlayerShippingProfileViewData profile) {
        canvas.drawCentered(text("title"), 5, COLOR);

        centeredLabel(canvas, "total_transport_mass", 44, 23, 39);
        centeredLabel(canvas, "successful_delivery_mass", 108, 23, 31);
        centeredLabel(canvas, "total_carried_units", 44, 54, 36);
        centeredLabel(canvas, "successful_delivery_units", 108, 54, 31);
        centeredLabel(canvas, "average_cargo_loss_rate", 44, 85, 35);
        centeredLabel(canvas, "completed_legs", 108, 85, 29);
        centeredLabel(canvas, "cargo_sale_revenue", 44, 116, 33);
        centeredLabel(canvas, "cargo_purchase_spend", 108, 116, 30);
        centeredLabel(canvas, "net_transport_revenue", 44, 147, 33);
        centeredLabel(canvas, "highest_single_revenue", 108, 147, 30);
        centeredLabel(canvas, "visited_trade_points", 62, 177, 76);

        PlayerCareerStatisticsViewData statistics = profile.careerStatistics();
        PlayerCareerStatisticsViewData.Totals totals = statistics.totals();
        centeredValue(canvas, mass(totals.totalTransportMass()),
            44, 34, 39);
        centeredValue(canvas, mass(totals.totalDeliveredMass()),
            108, 34, 31);
        centeredValue(canvas, units(totals.totalCarriedUnits()),
            44, 65, 36);
        centeredValue(canvas, units(totals.totalDeliveredUnits()),
            108, 65, 31);
        centeredValue(canvas, percent(totals.averageCargoLossRatio()),
            44, 96, 35);
        centeredValue(canvas, number(totals.completedLegs()),
            108, 96, 29);
        centeredValue(canvas, number(totals.totalRevenue()),
            44, 127, 36);
        centeredValue(canvas, number(totals.totalCargoPurchaseSpend()),
            108, 127, 31);
        centeredValue(canvas, signedNumber(totals.netTransportRevenue()),
            44, 158, 36);
        centeredValue(canvas, number(totals.highestSingleRevenue()),
            108, 158, 31);
        centeredValue(canvas, number(totals.visitedTradePointCount()),
            108, 189, 31);
    }

    static void renderRight(PlayerShippingProfileContent.PageCanvas canvas,
                            PlayerShippingProfileViewData profile) {
        PlayerCareerStatisticsViewData statistics = profile.careerStatistics();
        PlayerCareerStatisticsViewData.FavoriteCargoClass favorite =
            statistics.favoriteCargoClass();
        CargoClassIcon.render(canvas.graphics(),
            favorite.cargoClassId(), canvas.screenX(7),
            canvas.screenY(3), 55);
        label(canvas, "favorite_cargo_class", 70, 7, 58, 0.72F);
        label(canvas, "transport_total", 68, 21, 56);
        label(canvas, "total_carried", 68, 39, 56);
        centeredValue(canvas,
            mass(favorite.transportMass()),
            96, 30, 45);
        centeredValue(canvas,
            units(favorite.carriedUnits()),
            96, 48, 45);

        canvas.drawCentered(text("recent_legs"), 60, COLOR);
        centeredLabel(canvas, "completion_date", 22, 80, 34);
        centeredLabel(canvas, "transported_cargo", 65, 80, 48);
        centeredLabel(canvas, "net_profit", 111, 80, 34);
        for (int index = 0;
             index < statistics.recentDeliveries().size(); index++) {
            var delivery = statistics.recentDeliveries().get(index);
            int y = RECENT_DELIVERY_FIRST_ROW_Y
                + index * RECENT_DELIVERY_ROW_HEIGHT;
            centeredSmallValue(canvas,
                formatDate(delivery.completedAtEpochMillis()), 22, y, 34);
            ItemCargoIcon.render(canvas.graphics(), delivery.cargoGoodId(),
                canvas.screenX(60), canvas.screenY(y - 2), 10);
            centeredSmallValue(canvas, signedNumber(delivery.netProfit()),
                111, y, 34);
        }
    }

    private static void centeredLabel(
        PlayerShippingProfileContent.PageCanvas canvas, String key,
        int centerX, int y, int maximumWidth) {
        Component value = text(key);
        float scale = fittedScale(canvas, value, LABEL_SCALE, maximumWidth);
        canvas.drawScaledCenteredAt(value, centerX, y, scale, COLOR);
    }

    private static void centeredValue(
        PlayerShippingProfileContent.PageCanvas canvas, String value,
        int centerX, int y, int maximumWidth) {
        Component text = Component.literal(value);
        canvas.drawScaledCenteredAt(text, centerX, y,
            fittedScale(canvas, text, 0.72F, maximumWidth), COLOR);
    }

    private static void centeredSmallValue(
        PlayerShippingProfileContent.PageCanvas canvas, String value,
        int centerX, int y, int maximumWidth) {
        Component text = Component.literal(value);
        canvas.drawScaledCenteredAt(text, centerX, y,
            fittedScale(canvas, text, 0.45F, maximumWidth), COLOR);
    }

    private static String mass(double value) {
        return TradePointDisplayValues.tradeValue(value) + "Kpg";
    }

    private static String units(long value) {
        return number(value) + " 个";
    }

    private static String number(long value) {
        return String.format(java.util.Locale.ROOT, "%,d", Math.max(0L,
            value));
    }

    private static String signedNumber(long value) {
        return String.format(java.util.Locale.ROOT, "%,d", value);
    }

    private static String percent(double ratio) {
        double safe = Double.isFinite(ratio)
            ? Math.max(0.0D, Math.min(1.0D, ratio)) : 0.0D;
        return Math.round(safe * 100.0D) + "%";
    }

    private static String formatDate(long epochMillis) {
        if (epochMillis <= 0L) return "-";
        return DATE_FORMAT.format(Instant.ofEpochMilli(epochMillis));
    }

    private static void label(PlayerShippingProfileContent.PageCanvas canvas,
                              String key, int x, int y, int maximumWidth) {
        label(canvas, key, x, y, maximumWidth, LABEL_SCALE);
    }

    private static void label(PlayerShippingProfileContent.PageCanvas canvas,
                              String key, int x, int y, int maximumWidth,
                              float maximumScale) {
        Component value = text(key);
        canvas.drawScaled(value, x, y,
            fittedScale(canvas, value, maximumScale, maximumWidth), COLOR);
    }

    private static float fittedScale(
        PlayerShippingProfileContent.PageCanvas canvas, Component value,
        float maximumScale, int maximumWidth) {
        return Math.min(maximumScale,
            maximumWidth / (float) Math.max(1, canvas.font().width(value)));
    }

    private static Component text(String key) {
        return Component.translatable(LANG + key);
    }
}
