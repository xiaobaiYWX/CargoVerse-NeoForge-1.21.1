package cn.or15.cargoverse.client.screen;

import java.util.Locale;

/** Canonical player-facing formatter for cargo quantities: one cargo unit is displayed as 1t. */
final class CargoUnitFormatter {
    static final String SYMBOL = "t";

    private CargoUnitFormatter() {}

    static String amount(double value) {
        return number(value) + SYMBOL;
    }

    static String range(double current, double maximum) {
        return number(current) + "/" + number(maximum) + SYMBOL;
    }

    private static String number(double value) {
        double safe = Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
        return safe == Math.rint(safe)
            ? Long.toString(Math.round(safe))
            : String.format(Locale.ROOT, "%.1f", safe);
    }
}
