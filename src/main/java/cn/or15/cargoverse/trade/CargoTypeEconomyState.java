package cn.or15.cargoverse.trade;

public record CargoTypeEconomyState(
    String cargoType, double buyModifier, double sellModifier, double previousBuyModifier,
    double previousSellModifier, int pendingBuyTrades, int pendingSellTrades,
    int boughtCount, int soldCount, long tradeValue, long lastTradeGameTime
) {
    static CargoTypeEconomyState empty(String cargoType) {
        return new CargoTypeEconomyState(CargoType.normalize(cargoType), 1.0D, 1.0D,
            1.0D, 1.0D, 0, 0, 0, 0, 0L, 0L);
    }

    CargoTypeEconomyState withTotals(int bought, int sold, long value, long lastTrade) {
        return new CargoTypeEconomyState(cargoType, buyModifier, sellModifier, previousBuyModifier,
            previousSellModifier, pendingBuyTrades, pendingSellTrades, bought, sold, value, lastTrade);
    }
}
