package cn.or15.cargoverse.trade;

public record CargoGoodEconomyState(
    String cargoGood, double buyModifier, double sellModifier, double previousBuyModifier,
    double previousSellModifier, int pendingBuyTrades, int pendingSellTrades,
    int boughtCount, int soldCount, long tradeValue, long lastTradeGameTime
) {
    static CargoGoodEconomyState empty(String cargoGood) {
        return new CargoGoodEconomyState(CargoGood.normalize(cargoGood), 1.0D, 1.0D,
            1.0D, 1.0D, 0, 0, 0, 0, 0L, 0L);
    }

    CargoGoodEconomyState withTotals(int bought, int sold, long value, long lastTrade) {
        return new CargoGoodEconomyState(cargoGood, buyModifier, sellModifier, previousBuyModifier,
            previousSellModifier, pendingBuyTrades, pendingSellTrades, bought, sold, value, lastTrade);
    }
}
