package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.TradePointDisplayValues;

/** Compatibility facade retained for the ordinary trade-point dashboard tests. */
final class TradePointDashboardValues {
    private TradePointDashboardValues() {
    }

    static double activity(double value) {
        return TradePointDisplayValues.activity(value);
    }

    static String activityPercent(double value) {
        return TradePointDisplayValues.activityPercent(value);
    }

    static String tradeValue(double value) {
        return TradePointDisplayValues.tradeValue(value);
    }
}
