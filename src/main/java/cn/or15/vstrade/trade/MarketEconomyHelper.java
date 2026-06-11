package cn.or15.vstrade.trade;

import net.minecraft.server.level.ServerLevel;

public final class MarketEconomyHelper {
    private MarketEconomyHelper() {
    }

    public static double currentBuyModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        MarketEconomySavedData data = MarketEconomySavedData.get(level);
        if (data == null) {
            return 1.0D;
        }
        MarketEconomyConfig config = MarketEconomyConfigReloadListener.INSTANCE.get();
        long dayTime = level.getDayTime();
        MarketEconomySavedData.Entry entry = recover(data.getOrCreate(effectiveMarketId(marketId, cargoDefinitionId), cargoDefinitionId, dayTime, config), dayTime, config);
        data.put(entry);
        return clamp(entry.buyModifier(), config);
    }

    public static double yesterdayBuyModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        MarketEconomySavedData data = MarketEconomySavedData.get(level);
        if (data == null) {
            return 1.0D;
        }
        MarketEconomyConfig config = MarketEconomyConfigReloadListener.INSTANCE.get();
        long dayTime = level.getDayTime();
        MarketEconomySavedData.Entry entry = recover(data.getOrCreate(effectiveMarketId(marketId, cargoDefinitionId), cargoDefinitionId, dayTime, config), dayTime, config);
        data.put(entry);
        return clamp(entry.previousBuyModifier(), config);
    }

    public static double currentSellModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        MarketEconomySavedData data = MarketEconomySavedData.get(level);
        if (data == null) {
            return 1.0D;
        }
        MarketEconomyConfig config = MarketEconomyConfigReloadListener.INSTANCE.get();
        long dayTime = level.getDayTime();
        MarketEconomySavedData.Entry entry = recover(data.getOrCreate(effectiveMarketId(marketId, cargoDefinitionId), cargoDefinitionId, dayTime, config), dayTime, config);
        data.put(entry);
        return clamp(entry.sellModifier(), config);
    }

    public static double yesterdaySellModifier(ServerLevel level, String marketId, String cargoDefinitionId) {
        MarketEconomySavedData data = MarketEconomySavedData.get(level);
        if (data == null) {
            return 1.0D;
        }
        MarketEconomyConfig config = MarketEconomyConfigReloadListener.INSTANCE.get();
        long dayTime = level.getDayTime();
        MarketEconomySavedData.Entry entry = recover(data.getOrCreate(effectiveMarketId(marketId, cargoDefinitionId), cargoDefinitionId, dayTime, config), dayTime, config);
        data.put(entry);
        return clamp(entry.previousSellModifier(), config);
    }

    public static void recordPurchase(ServerLevel level, String marketId, String cargoDefinitionId) {
        MarketEconomySavedData data = MarketEconomySavedData.get(level);
        if (data == null) {
            return;
        }
        MarketEconomyConfig config = MarketEconomyConfigReloadListener.INSTANCE.get();
        long dayTime = level.getDayTime();
        MarketEconomySavedData.Entry current = recover(data.getOrCreate(effectiveMarketId(marketId, cargoDefinitionId), cargoDefinitionId, dayTime, config), dayTime, config);
        data.put(new MarketEconomySavedData.Entry(
            current.marketId(),
            current.cargoDefinitionId(),
            current.buyModifier(),
            current.sellModifier(),
            current.previousBuyModifier(),
            current.previousSellModifier(),
            current.pendingBuyTrades() + 1,
            current.pendingSellTrades(),
            MarketEconomySavedData.dayIndex(dayTime, config.ticksPerDay())
        ));
    }

    public static void recordSale(ServerLevel level, String marketId, String cargoDefinitionId) {
        MarketEconomySavedData data = MarketEconomySavedData.get(level);
        if (data == null) {
            return;
        }
        MarketEconomyConfig config = MarketEconomyConfigReloadListener.INSTANCE.get();
        long dayTime = level.getDayTime();
        MarketEconomySavedData.Entry current = recover(data.getOrCreate(effectiveMarketId(marketId, cargoDefinitionId), cargoDefinitionId, dayTime, config), dayTime, config);
        data.put(new MarketEconomySavedData.Entry(
            current.marketId(),
            current.cargoDefinitionId(),
            current.buyModifier(),
            current.sellModifier(),
            current.previousBuyModifier(),
            current.previousSellModifier(),
            current.pendingBuyTrades(),
            current.pendingSellTrades() + 1,
            MarketEconomySavedData.dayIndex(dayTime, config.ticksPerDay())
        ));
    }

    private static MarketEconomySavedData.Entry recover(MarketEconomySavedData.Entry entry, long gameTime, MarketEconomyConfig config) {
        long currentDay = MarketEconomySavedData.dayIndex(gameTime, config.ticksPerDay());
        long elapsedDays = Math.max(0L, currentDay - entry.lastProcessedDay());
        if (elapsedDays <= 0L) {
            return entry;
        }

        double buy = entry.buyModifier();
        double sell = entry.sellModifier();
        double previousBuy = entry.previousBuyModifier();
        double previousSell = entry.previousSellModifier();
        int pendingBuyTrades = entry.pendingBuyTrades();
        int pendingSellTrades = entry.pendingSellTrades();
        for (long i = 0; i < elapsedDays; i++) {
            previousBuy = buy;
            previousSell = sell;
            buy = clamp(moveTowardOne(buy, config.dailyRecoveryStep()) + (pendingBuyTrades * config.tradeStep()), config);
            sell = clamp(moveTowardOne(sell, config.dailyRecoveryStep()) - (pendingSellTrades * config.tradeStep()), config);
            pendingBuyTrades = 0;
            pendingSellTrades = 0;
        }

        return new MarketEconomySavedData.Entry(
            entry.marketId(),
            entry.cargoDefinitionId(),
            clamp(buy, config),
            clamp(sell, config),
            clamp(previousBuy, config),
            clamp(previousSell, config),
            pendingBuyTrades,
            pendingSellTrades,
            currentDay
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

    private static String effectiveMarketId(String marketId, String fallback) {
        String safeMarketId = safe(marketId);
        return safeMarketId.isBlank() ? safe(fallback) : safeMarketId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
