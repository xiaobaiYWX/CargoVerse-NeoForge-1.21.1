package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Owns all dynamic price calculations and daily price recovery. */
public final class TradePointPricingService {

    private TradePointPricingService() {
    }

    public static double currentBuyModifier(ServerLevel level, String tradePointId, String cargoType) {
        TradePointEconomySavedData.CargoTypeEconomyState stats = recoveredStats(level, tradePointId, cargoType);
        TradePointDefinition definition = TradePointEconomyHelper.tradePointDefinition(level, tradePointId);
        return clamp(stats.buyModifier(), definition) * definition.outputResource(stats.cargoType()).sellPriceModifier();
    }

    public static double currentSellModifier(ServerLevel level, String tradePointId, String cargoType) {
        TradePointEconomySavedData.CargoTypeEconomyState stats = recoveredStats(level, tradePointId, cargoType);
        TradePointDefinition definition = TradePointEconomyHelper.tradePointDefinition(level, tradePointId);
        return clamp(stats.sellModifier(), definition) * definition.inputResource(stats.cargoType()).buyPriceModifier();
    }

    public static double shopPriceModifier(ServerLevel level, String tradePointId, String cargoType) {
        return TradePointEconomyHelper.tradePointDefinition(level, tradePointId)
            .outputResource(cargoType)
            .sellPriceModifier();
    }

    public static int deltaPercent(double current, double previous) {
        if (previous <= 0.0D) {
            return 0;
        }
        return (int) Math.round(((current - previous) / previous) * 100.0D);
    }

    static Map<String, TradePointEconomySavedData.CargoTypeEconomyState> recoverPrices(
        Map<String, TradePointEconomySavedData.CargoTypeEconomyState> cargoEconomy,
        TradePointDefinition definition,
        long days,
        double firstDayActivity
    ) {
        if (days <= 0L || cargoEconomy.isEmpty()) {
            return cargoEconomy;
        }
        Map<String, TradePointEconomySavedData.CargoTypeEconomyState> updated = new LinkedHashMap<>();
        for (Map.Entry<String, TradePointEconomySavedData.CargoTypeEconomyState> entry : cargoEconomy.entrySet()) {
            TradePointEconomySavedData.CargoTypeEconomyState stats = entry.getValue();
            double previousBuy = stats.buyModifier();
            double previousSell = stats.sellModifier();
            double firstDayBuy = clamp(
                moveTowardOne(stats.buyModifier(), definition.dailyPriceRecoveryStep())
                    + stats.pendingBuyTrades() * definition.tradePriceStep() * firstDayActivity,
                definition
            );
            double firstDaySell = clamp(
                moveTowardOne(stats.sellModifier(), definition.dailyPriceRecoveryStep())
                    - stats.pendingSellTrades() * definition.tradePriceStep() * firstDayActivity,
                definition
            );
            double remainingRecovery = Math.max(0.0D, definition.dailyPriceRecoveryStep()) * Math.max(0L, days - 1L);
            updated.put(entry.getKey(), new TradePointEconomySavedData.CargoTypeEconomyState(
                stats.cargoType(),
                clamp(moveTowardOne(firstDayBuy, remainingRecovery), definition),
                clamp(moveTowardOne(firstDaySell, remainingRecovery), definition),
                previousBuy,
                previousSell,
                0,
                0,
                stats.boughtCount(),
                stats.soldCount(),
                stats.tradeValue(),
                stats.lastTradeGameTime()
            ));
        }
        return updated;
    }

    private static TradePointEconomySavedData.CargoTypeEconomyState recoveredStats(
        ServerLevel level,
        String tradePointId,
        String cargoType
    ) {
        TradePointEconomySavedData.TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        String type = CargoType.normalize(cargoType);
        return state.cargoTypeEconomy().getOrDefault(type, TradePointEconomySavedData.CargoTypeEconomyState.empty(type));
    }

    private static double moveTowardOne(double value, double step) {
        if (value > 1.0D) return Math.max(1.0D, value - step);
        if (value < 1.0D) return Math.min(1.0D, value + step);
        return value;
    }

    private static double clamp(double value, TradePointDefinition definition) {
        return Math.max(definition.minPriceModifier(), Math.min(definition.maxPriceModifier(), value));
    }
}
