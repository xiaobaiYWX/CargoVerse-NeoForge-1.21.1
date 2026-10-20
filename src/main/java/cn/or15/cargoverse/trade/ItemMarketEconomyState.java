package cn.or15.cargoverse.trade;

public record ItemMarketEconomyState(
    String cargoGood, double buyModifier, double sellModifier, double previousBuyModifier,
    double previousSellModifier, int pendingBuyTrades, int pendingSellTrades,
    int boughtCount, int soldCount, long tradeValue, long lastTradeGameTime
) {
    static ItemMarketEconomyState empty(String cargoGood) {
        return new ItemMarketEconomyState(ItemCargoKey.normalize(cargoGood), 1.0D, 1.0D,
            1.0D, 1.0D, 0, 0, 0, 0, 0L, 0L);
    }

    ItemMarketEconomyState withTotals(int bought, int sold, long value, long lastTrade) {
        return new ItemMarketEconomyState(cargoGood, buyModifier, sellModifier, previousBuyModifier,
            previousSellModifier, pendingBuyTrades, pendingSellTrades, bought, sold, value, lastTrade);
    }
}
