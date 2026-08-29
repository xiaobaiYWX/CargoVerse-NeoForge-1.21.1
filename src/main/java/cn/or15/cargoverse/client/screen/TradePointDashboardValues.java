package cn.or15.cargoverse.client.screen;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.math.RoundingMode;
import java.util.Locale;

/** Presentation only: the server snapshot remains the source of activity and effective trade value. */
final class TradePointDashboardValues {
    private TradePointDashboardValues() {}

    static double activity(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }

    static String activityPercent(double value) {
        return Math.round(activity(value) * 100) + "%";
    }

    static String tradeValue(double value) {
        DecimalFormat format = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(Double.isFinite(value) ? Math.max(0, value) : 0);
    }
}
