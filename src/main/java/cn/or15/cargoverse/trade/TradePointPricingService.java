package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Owns all dynamic price calculations and daily price recovery. */
public final class TradePointPricingService {

    private TradePointPricingService() {
    }

    public static int baseUnitPrice(ServerLevel level, String pointId, String itemKey, boolean acquisition) {
        return baseUnitPrice(TradePointDayProcessor.recoveredState(level, pointId), itemKey, acquisition);
    }

    public static int baseUnitPrice(TradePointState state, String itemKey, boolean acquisition) {
        return acquisition ? state.resourceCatalog().acquisition(itemKey).map(TradePointResourceCatalog.AcquisitionEntry::unitPrice).orElse(0)
            : state.resourceCatalog().sale(itemKey).map(TradePointResourceCatalog.SaleEntry::unitPrice).orElse(0);
    }

    public static double currentBuyModifier(ServerLevel level, String tradePointId, String cargoGood) {
        TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, tradePointId);
        return currentBuyModifier(state, definition, cargoGood);
    }

    public static double currentBuyModifier(TradePointState state,
                                            TradePointDefinition definition,
                                            String cargoGood) {
        return buyModifier(state, definition, cargoGood);
    }

    static double buyModifier(TradePointState state,
                              TradePointDefinition definition,
                              String cargoGood) {
        ItemMarketEconomyState stats = stats(state, cargoGood);
        double resourceMultiplier = state.resourceCatalog()
            .sale(ItemCargoKey.normalize(cargoGood))
            .map(TradePointResourceCatalog.SaleEntry::priceMultiplier)
            .orElse(1.0D);
        return (definition.pricing().dynamicEnabled()
            ? clamp(stats.buyModifier(), definition) : 1.0D) * resourceMultiplier;
    }

    public static double currentSellModifier(ServerLevel level, String tradePointId, String cargoGood) {
        TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, tradePointId);
        return currentSellModifier(state, definition, cargoGood);
    }

    public static double currentSellModifier(TradePointState state,
                                             TradePointDefinition definition,
                                             String cargoGood) {
        return sellModifier(state, definition, cargoGood);
    }

    static double sellModifier(TradePointState state,
                               TradePointDefinition definition,
                               String cargoGood) {
        ItemMarketEconomyState stats = stats(state, cargoGood);
        double resourceMultiplier = state.resourceCatalog()
            .acquisition(ItemCargoKey.normalize(cargoGood))
            .map(TradePointResourceCatalog.AcquisitionEntry::priceMultiplier)
            .orElse(1.0D);
        return (definition.pricing().dynamicEnabled()
            ? clamp(stats.sellModifier(), definition) : 1.0D) * resourceMultiplier;
    }

    public static int deltaPercent(double current, double previous) {
        if (previous <= 0.0D) {
            return 0;
        }
        return (int) Math.round(((current - previous) / previous) * 100.0D);
    }

    static Map<String, ItemMarketEconomyState> recoverPrices(
        Map<String, ItemMarketEconomyState> cargoEconomy,
        TradePointDefinition definition,
        long days
    ) {
        if (days <= 0L || cargoEconomy.isEmpty()) {
            return cargoEconomy;
        }
        Map<String, ItemMarketEconomyState> updated = new LinkedHashMap<>();
        for (Map.Entry<String, ItemMarketEconomyState> entry : cargoEconomy.entrySet()) {
            ItemMarketEconomyState stats = entry.getValue();
            double previousBuy = stats.buyModifier();
            double previousSell = stats.sellModifier();
            double firstDayBuy = !definition.pricing().dynamicEnabled() ? 1 : clamp(
                moveTowardOne(stats.buyModifier(), definition.pricing().dailyRecoveryStep())
                    + stats.pendingBuyTrades() * definition.pricing().tradeStep(),
                definition
            );
            double firstDaySell = !definition.pricing().dynamicEnabled() ? 1 : clamp(
                moveTowardOne(stats.sellModifier(), definition.pricing().dailyRecoveryStep())
                    - stats.pendingSellTrades() * definition.pricing().tradeStep(),
                definition
            );
            double remainingRecovery = Math.max(0.0D, definition.pricing().dailyRecoveryStep()) * Math.max(0L, days - 1L);
            updated.put(entry.getKey(), new ItemMarketEconomyState(
                stats.cargoGood(),
                definition.pricing().dynamicEnabled() ? clamp(moveTowardOne(firstDayBuy, remainingRecovery), definition) : 1,
                definition.pricing().dynamicEnabled() ? clamp(moveTowardOne(firstDaySell, remainingRecovery), definition) : 1,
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

    private static ItemMarketEconomyState stats(TradePointState state,
                                                String cargoGood) {
        String type = ItemCargoKey.normalize(cargoGood);
        return state.cargoGoodEconomy().getOrDefault(type, ItemMarketEconomyState.empty(type));
    }

    private static double moveTowardOne(double value, double step) {
        if (value > 1.0D) return Math.max(1.0D, value - step);
        if (value < 1.0D) return Math.min(1.0D, value + step);
        return value;
    }

    private static double clamp(double value, TradePointDefinition definition) {
        return Math.max(definition.pricing().minModifier(), Math.min(definition.pricing().maxModifier(), value));
    }
}
