package cn.or15.cargoverse.trade;

import java.util.Arrays;
import java.util.Map;

public record TradePointState(
    String tradePointId, int prosperityLevel, double prosperityExperience, double activity,
    long totalTradeValue, int totalCargoBought, int totalCargoSold, long lastTradeGameTime,
    int inactiveDays, long pendingTradeValue, int pendingTradeCount, int pendingCargoBought,
    int pendingCargoSold, long lastProcessedDay, int[] recentDailyTradeCounts,
    Map<String, Double> inputsCargoUnits, Map<String, Double> outputCargoUnits,
    Map<String, CargoTypeEconomyState> cargoTypeEconomy
) {
    public TradePointState {
        tradePointId = TradePointStateSupport.safe(tradePointId);
        prosperityLevel = Math.max(0, Math.min(5, prosperityLevel));
        prosperityExperience = Math.max(0.0D, prosperityExperience);
        activity = Math.max(0.0D, Math.min(1.0D, activity));
        totalTradeValue = Math.max(0L, totalTradeValue);
        totalCargoBought = Math.max(0, totalCargoBought);
        totalCargoSold = Math.max(0, totalCargoSold);
        inactiveDays = Math.max(0, inactiveDays);
        pendingTradeValue = Math.max(0L, pendingTradeValue);
        pendingTradeCount = Math.max(0, pendingTradeCount);
        pendingCargoBought = Math.max(0, pendingCargoBought);
        pendingCargoSold = Math.max(0, pendingCargoSold);
        lastProcessedDay = Math.max(0L, lastProcessedDay);
        recentDailyTradeCounts = recentDailyTradeCounts == null
            ? new int[0] : Arrays.copyOf(recentDailyTradeCounts, recentDailyTradeCounts.length);
        inputsCargoUnits = TradePointStateSupport.immutableCargoUnits(inputsCargoUnits);
        outputCargoUnits = TradePointStateSupport.immutableCargoUnits(outputCargoUnits);
        cargoTypeEconomy = cargoTypeEconomy == null ? Map.of() : Map.copyOf(cargoTypeEconomy);
    }

    static TradePointState initial(String tradePointId, long gameTime, TradePointDefinition definition) {
        return new TradePointState(TradePointStateSupport.safe(tradePointId),
            definition == null ? TradePointDefinition.DEFAULT_INITIAL_PROSPERITY_LEVEL : definition.initialProsperityLevel(),
            definition == null ? TradePointDefinition.DEFAULT_INITIAL_PROSPERITY_EXPERIENCE : definition.initialProsperityExperience(),
            definition == null ? TradePointDefinition.DEFAULT_INITIAL_ACTIVITY : definition.initialActivity(),
            0L, 0, 0, 0L, 0, 0L, 0, 0, 0,
            TradePointStateSupport.dayIndex(gameTime,
                definition == null ? TradePointDefinition.DEFAULT_TICKS_PER_DAY : definition.ticksPerDay()),
            new int[Math.max(1, definition == null
                ? TradePointDefinition.DEFAULT_ACTIVITY_WINDOW_DAYS : definition.activityWindowDays())],
            TradePointStateSupport.initialInputs(definition), TradePointStateSupport.initialOutputs(definition), Map.of());
    }

    public double prosperity() {
        return this.prosperityLevel;
    }

    public TradePointState withCargoTypeEconomy(Map<String, CargoTypeEconomyState> economy) {
        return new TradePointState(tradePointId, prosperityLevel, prosperityExperience, activity,
            totalTradeValue, totalCargoBought, totalCargoSold, lastTradeGameTime, inactiveDays,
            pendingTradeValue, pendingTradeCount, pendingCargoBought, pendingCargoSold,
            lastProcessedDay, recentDailyTradeCounts, inputsCargoUnits, outputCargoUnits, economy);
    }
}
