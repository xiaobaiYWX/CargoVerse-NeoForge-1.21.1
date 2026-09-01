package cn.or15.cargoverse.client.gui;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Shared trade-point value formatting for ordinary and world-facing displays. */
public final class TradePointDisplayValues {
    public static double activity(double value) {
        return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
    }

    public static String activityPercent(double value) {
        return Math.round(activity(value) * 100.0D) + "%";
    }

    public static String tradeValue(double value) {
        DecimalFormat format = new DecimalFormat("#,##0.##",
            DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D);
    }

    private TradePointDisplayValues() {
    }
}
