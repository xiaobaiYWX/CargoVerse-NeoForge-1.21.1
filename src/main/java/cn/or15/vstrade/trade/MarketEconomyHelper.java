package cn.or15.vstrade.trade;

import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

public final class MarketEconomyHelper {
    private MarketEconomyHelper() {
    }

    public static double currentBuyModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, marketId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(marketId);
        return clamp(stats.buyModifier(), config()) * definition.sensitivityFor(stats.cargoType()).sellPriceModifier();
    }

    public static double yesterdayBuyModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, marketId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(marketId);
        return clamp(stats.previousBuyModifier(), config()) * definition.sensitivityFor(stats.cargoType()).sellPriceModifier();
    }

    public static double currentSellModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, marketId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(marketId);
        return clamp(stats.sellModifier(), config()) * definition.sensitivityFor(stats.cargoType()).buyPriceModifier();
    }

    public static double yesterdaySellModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, marketId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(marketId);
        return clamp(stats.previousSellModifier(), config()) * definition.sensitivityFor(stats.cargoType()).buyPriceModifier();
    }

    public static double shopPriceModifier(ServerLevel level, String marketId, String cargoType) {
        TradePointDefinition definition = tradePointDefinition(marketId);
        TradePointDefinition.CargoTypeSensitivity sensitivity = definition.sensitivityFor(cargoType);
        return sensitivity.sellPriceModifier();
    }

    public static double shopStockModifier(ServerLevel level, String marketId, String cargoType) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, marketId);
        TradePointDefinition definition = tradePointDefinition(marketId);
        return Math.max(0.0D, state.prosperity() * definition.sensitivityFor(cargoType).activityModifier());
    }

    public static double shopRefreshModifier(ServerLevel level, String marketId) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, marketId);
        return 1.0D / Math.max(0.1D, state.prosperity());
    }

    public static void recordPurchase(ServerLevel level, String marketId, String cargoDefinitionId) {
        recordPurchase(level, marketId, cargoDefinitionId, 0);
    }

    public static void recordPurchase(ServerLevel level, String marketId, String cargoDefinitionId, int tradeValue) {
        recordTrade(level, marketId, cargoDefinitionId, Math.max(0, tradeValue), true);
    }

    public static void recordSale(ServerLevel level, String marketId, String cargoDefinitionId) {
        recordSale(level, marketId, cargoDefinitionId, 0);
    }

    public static void recordSale(ServerLevel level, String marketId, String cargoDefinitionId, int tradeValue) {
        recordTrade(level, marketId, cargoDefinitionId, Math.max(0, tradeValue), false);
    }

    public static void recordShopSale(ServerLevel level, String marketId, String cargoType, int tradeValue, int units) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return;
        }
        MarketEconomyConfig config = config();
        TradePointDefinition definition = tradePointDefinition(marketId);
        long gameTime = level.getDayTime();
        TradePointEconomySavedData.TradePointState state = recover(
            data.getOrCreate(effectiveMarketId(marketId, cargoType), gameTime, config, definition),
            gameTime,
            config,
            definition
        );
        String safeCargoType = safe(cargoType);
        int safeUnits = Math.max(0, units);
        int safeTradeValue = Math.max(0, tradeValue);
        long weightedTradeValue = Math.round(safeTradeValue * definition.sensitivityFor(safeCargoType).activityModifier());

        Map<String, TradePointEconomySavedData.CargoTypeStats> cargoTypes = new LinkedHashMap<>(state.cargoTypeStats());
        TradePointEconomySavedData.CargoTypeStats typeStats = cargoTypes.getOrDefault(safeCargoType, TradePointEconomySavedData.CargoTypeStats.empty(safeCargoType));
        cargoTypes.put(safeCargoType, new TradePointEconomySavedData.CargoTypeStats(
            safeCargoType,
            typeStats.boughtCount(),
            typeStats.soldCount() + safeUnits,
            typeStats.tradeValue() + safeTradeValue,
            gameTime
        ));

        data.put(new TradePointEconomySavedData.TradePointState(
            state.marketId(),
            state.prosperity(),
            state.activity(),
            state.totalTradeValue() + safeTradeValue,
            state.totalCargoBought(),
            state.totalCargoSold() + safeUnits,
            gameTime,
            state.inactiveDays(),
            state.pendingTradeValue() + weightedTradeValue,
            state.pendingCargoBought(),
            state.pendingCargoSold() + safeUnits,
            state.lastProcessedDay(),
            Map.copyOf(cargoTypes),
            state.cargoDefinitionStats()
        ));
    }

    private static void recordTrade(ServerLevel level, String marketId, String cargoDefinitionId, int tradeValue, boolean tradePointSoldCargo) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return;
        }
        MarketEconomyConfig config = config();
        TradePointDefinition definition = tradePointDefinition(marketId);
        long gameTime = level.getDayTime();
        TradePointEconomySavedData.TradePointState state = recover(
            data.getOrCreate(effectiveMarketId(marketId, cargoDefinitionId), gameTime, config, definition),
            gameTime,
            config,
            definition
        );
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        String cargoType = cargoType(safeCargoDefinitionId);
        TradePointDefinition.CargoTypeSensitivity sensitivity = definition.sensitivityFor(cargoType);
        long weightedTradeValue = Math.round(tradeValue * sensitivity.activityModifier());

        Map<String, TradePointEconomySavedData.CargoTypeStats> cargoTypes = new LinkedHashMap<>(state.cargoTypeStats());
        TradePointEconomySavedData.CargoTypeStats typeStats = cargoTypes.getOrDefault(cargoType, TradePointEconomySavedData.CargoTypeStats.empty(cargoType));
        cargoTypes.put(cargoType, new TradePointEconomySavedData.CargoTypeStats(
            cargoType,
            typeStats.boughtCount() + (tradePointSoldCargo ? 0 : 1),
            typeStats.soldCount() + (tradePointSoldCargo ? 1 : 0),
            typeStats.tradeValue() + tradeValue,
            gameTime
        ));

        Map<String, TradePointEconomySavedData.CargoDefinitionStats> cargoDefinitions = new LinkedHashMap<>(state.cargoDefinitionStats());
        TradePointEconomySavedData.CargoDefinitionStats stats = cargoDefinitions.getOrDefault(safeCargoDefinitionId, TradePointEconomySavedData.CargoDefinitionStats.empty(safeCargoDefinitionId, cargoType));
        cargoDefinitions.put(safeCargoDefinitionId, new TradePointEconomySavedData.CargoDefinitionStats(
            safeCargoDefinitionId,
            cargoType,
            stats.buyModifier(),
            stats.sellModifier(),
            stats.previousBuyModifier(),
            stats.previousSellModifier(),
            stats.pendingBuyTrades() + (tradePointSoldCargo ? 1 : 0),
            stats.pendingSellTrades() + (tradePointSoldCargo ? 0 : 1),
            stats.boughtCount() + (tradePointSoldCargo ? 0 : 1),
            stats.soldCount() + (tradePointSoldCargo ? 1 : 0),
            stats.tradeValue() + tradeValue,
            gameTime
        ));

        data.put(new TradePointEconomySavedData.TradePointState(
            state.marketId(),
            state.prosperity(),
            state.activity(),
            state.totalTradeValue() + tradeValue,
            state.totalCargoBought() + (tradePointSoldCargo ? 0 : 1),
            state.totalCargoSold() + (tradePointSoldCargo ? 1 : 0),
            gameTime,
            state.inactiveDays(),
            state.pendingTradeValue() + weightedTradeValue,
            state.pendingCargoBought() + (tradePointSoldCargo ? 0 : 1),
            state.pendingCargoSold() + (tradePointSoldCargo ? 1 : 0),
            state.lastProcessedDay(),
            Map.copyOf(cargoTypes),
            Map.copyOf(cargoDefinitions)
        ));
    }

    private static TradePointEconomySavedData.CargoDefinitionStats recoveredStats(ServerLevel level, String marketId, String cargoDefinitionId) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, marketId, cargoDefinitionId);
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        return state.cargoDefinitionStats().getOrDefault(safeCargoDefinitionId, TradePointEconomySavedData.CargoDefinitionStats.empty(safeCargoDefinitionId, cargoType(safeCargoDefinitionId)));
    }

    private static TradePointEconomySavedData.TradePointState recoveredState(ServerLevel level, String marketId) {
        return recoveredState(level, marketId, marketId);
    }

    private static TradePointEconomySavedData.TradePointState recoveredState(ServerLevel level, String marketId, String fallback) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return TradePointEconomySavedData.TradePointState.initial(effectiveMarketId(marketId, fallback), 0L, config(), tradePointDefinition(marketId));
        }
        MarketEconomyConfig config = config();
        TradePointDefinition definition = tradePointDefinition(marketId);
        long gameTime = level.getDayTime();
        TradePointEconomySavedData.TradePointState state = recover(
            data.getOrCreate(effectiveMarketId(marketId, fallback), gameTime, config, definition),
            gameTime,
            config,
            definition
        );
        data.put(state);
        return state;
    }

    private static TradePointEconomySavedData.TradePointState recover(TradePointEconomySavedData.TradePointState state,
                                                                      long gameTime,
                                                                      MarketEconomyConfig config,
                                                                      TradePointDefinition definition) {
        long currentDay = TradePointEconomySavedData.dayIndex(gameTime, config.ticksPerDay());
        long elapsedDays = Math.max(0L, currentDay - state.lastProcessedDay());
        if (elapsedDays <= 0L) {
            return state;
        }

        double prosperity = state.prosperity();
        double activity = state.activity();
        int inactiveDays = state.inactiveDays();
        long pendingTradeValue = state.pendingTradeValue();
        int pendingCargoBought = state.pendingCargoBought();
        int pendingCargoSold = state.pendingCargoSold();
        Map<String, TradePointEconomySavedData.CargoDefinitionStats> cargoDefinitions = new LinkedHashMap<>(state.cargoDefinitionStats());

        for (long i = 0; i < elapsedDays; i++) {
            activity = Math.min(4.0D, pendingTradeValue / (double) Math.max(1L, definition.targetDailyTradeValue()));
            if (pendingCargoBought > 0 || pendingCargoSold > 0 || pendingTradeValue > 0L) {
                inactiveDays = 0;
                prosperity += activity * definition.prosperityGainPerTarget();
            } else {
                inactiveDays++;
                prosperity -= definition.prosperityDecayPerInactiveDay();
            }
            prosperity = clamp(prosperity, config);

            Map<String, TradePointEconomySavedData.CargoDefinitionStats> updated = new LinkedHashMap<>();
            for (Map.Entry<String, TradePointEconomySavedData.CargoDefinitionStats> entry : cargoDefinitions.entrySet()) {
                TradePointEconomySavedData.CargoDefinitionStats stats = entry.getValue();
                double previousBuy = stats.buyModifier();
                double previousSell = stats.sellModifier();
                double buy = clamp(moveTowardOne(stats.buyModifier(), config.dailyRecoveryStep()) + stats.pendingBuyTrades() * config.tradeStep(), config);
                double sell = clamp(moveTowardOne(stats.sellModifier(), config.dailyRecoveryStep()) - stats.pendingSellTrades() * config.tradeStep(), config);
                updated.put(entry.getKey(), new TradePointEconomySavedData.CargoDefinitionStats(
                    stats.cargoDefinitionId(),
                    stats.cargoType(),
                    buy,
                    sell,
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
            cargoDefinitions = updated;
            pendingTradeValue = 0L;
            pendingCargoBought = 0;
            pendingCargoSold = 0;
        }

        return new TradePointEconomySavedData.TradePointState(
            state.marketId(),
            prosperity,
            activity,
            state.totalTradeValue(),
            state.totalCargoBought(),
            state.totalCargoSold(),
            state.lastTradeGameTime(),
            inactiveDays,
            pendingTradeValue,
            pendingCargoBought,
            pendingCargoSold,
            currentDay,
            state.cargoTypeStats(),
            Map.copyOf(cargoDefinitions)
        );
    }

    public static int deltaPercent(double current, double previous) {
        if (previous <= 0.0D) {
            return 0;
        }
        return (int) Math.round(((current - previous) / previous) * 100.0D);
    }

    private static double moveTowardOne(double value, double step) {
        if (value > 1.0D) {
            return Math.max(1.0D, value - step);
        }
        if (value < 1.0D) {
            return Math.min(1.0D, value + step);
        }
        return value;
    }

    private static double clamp(double value, MarketEconomyConfig config) {
        return Math.max(config.minModifier(), Math.min(config.maxModifier(), value));
    }

    private static MarketEconomyConfig config() {
        return MarketEconomyConfigReloadListener.INSTANCE.get();
    }

    private static TradePointDefinition tradePointDefinition(String marketId) {
        return TradePointDefinitionReloadListener.INSTANCE.get(marketId);
    }

    private static String cargoType(String cargoDefinitionId) {
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(safe(cargoDefinitionId));
        return definition == null ? "" : safe(definition.cargoType());
    }

    private static String effectiveMarketId(String marketId, String fallback) {
        String safeMarketId = safe(marketId);
        return safeMarketId.isBlank() ? safe(fallback) : safeMarketId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
