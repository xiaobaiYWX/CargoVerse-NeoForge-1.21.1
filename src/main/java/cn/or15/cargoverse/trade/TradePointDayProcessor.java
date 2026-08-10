package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Advances persisted trade-point state to a requested game day.
 *
 * <p>This is the only service allowed to perform day catch-up. Inventory,
 * activity and price recovery are delegated to their domain services so a
 * long-unvisited point is solved in bounded work rather than one loop per day.</p>
 */
public final class TradePointDayProcessor {

    private TradePointDayProcessor() {
    }

    static TradePointEconomySavedData.TradePointState recoveredState(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        TradePointDefinition definition = TradePointEconomyHelper.tradePointDefinition(level, tradePointId);
        String effectiveId = TradePointIds.effective(tradePointId);
        if (data == null) {
            return TradePointEconomySavedData.TradePointState.initial(effectiveId, 0L, definition);
        }
        long gameTime = level.getGameTime();
        TradePointEconomySavedData.TradePointState recovered = recover(
            data.getOrCreate(effectiveId, gameTime, definition), gameTime, definition
        );
        data.put(recovered);
        return recovered;
    }

    public static boolean advanceTradeDays(ServerLevel level, String tradePointId, int days) {
        int safeDays = Math.max(1, Math.min(10_000, days));
        if (!TradePointEconomyHelper.isTradePointActive(level, tradePointId)) {
            return false;
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return false;
        }
        String effectiveId = TradePointIds.effective(tradePointId);
        TradePointDefinition definition = TradePointEconomyHelper.tradePointDefinition(level, effectiveId);
        long gameTime = level.getGameTime();
        TradePointEconomySavedData.TradePointState current = recover(
            data.getOrCreate(effectiveId, gameTime, definition), gameTime, definition
        );
        long advancedDay = current.lastProcessedDay() > Long.MAX_VALUE - safeDays
            ? Long.MAX_VALUE : current.lastProcessedDay() + safeDays;
        long period = Math.max(1L, definition.ticksPerDay());
        long syntheticGameTime = advancedDay > Long.MAX_VALUE / period
            ? Long.MAX_VALUE : advancedDay * period;
        TradePointEconomySavedData.TradePointState advanced = recover(current, syntheticGameTime, definition);
        data.put(copyWithLastProcessedDay(
            advanced, TradePointEconomySavedData.dayIndex(gameTime, period)
        ));
        return true;
    }

    static TradePointEconomySavedData.TradePointState recover(
        TradePointEconomySavedData.TradePointState state,
        long gameTime,
        TradePointDefinition definition
    ) {
        long currentDay = TradePointEconomySavedData.dayIndex(gameTime, definition.ticksPerDay());
        if (currentDay < state.lastProcessedDay()) {
            return copyWithLastProcessedDay(state, currentDay);
        }
        long elapsedDays = currentDay - state.lastProcessedDay();
        if (elapsedDays <= 0L) {
            return state;
        }

        int[] recentCounts = TradePointProgressionService.normalizedRecentTradeCounts(
            state.recentDailyTradeCounts(), definition.activityWindowDays()
        );
        TradePointProgressionService.ActivityRecovery activity = TradePointProgressionService.recoverActivity(
            state.activity(), recentCounts, elapsedDays, state.pendingTradeCount(), definition
        );
        TradePointInventoryService.Recovery inventories = TradePointInventoryService.recover(
            new LinkedHashMap<>(state.inputsCargoUnits()),
            new LinkedHashMap<>(state.outputCargoUnits()),
            definition,
            elapsedDays,
            activity.activity(),
            state.prosperityLevel()
        );
        boolean hadTrade = state.pendingCargoBought() > 0 || state.pendingCargoSold() > 0
            || state.pendingTradeValue() > 0L || state.pendingTradeCount() > 0;
        int inactiveDays = hadTrade
            ? saturatedIntAdd(0, elapsedDays - 1L)
            : saturatedIntAdd(state.inactiveDays(), elapsedDays);
        Map<String, TradePointEconomySavedData.CargoTypeEconomyState> economy =
            TradePointPricingService.recoverPrices(
                new LinkedHashMap<>(state.cargoTypeEconomy()), definition, elapsedDays, activity.firstDayActivity()
            );

        return new TradePointEconomySavedData.TradePointState(
            state.tradePointId(), state.prosperityLevel(), state.prosperityExperience(), activity.activity(),
            state.totalTradeValue(), state.totalCargoBought(), state.totalCargoSold(), state.lastTradeGameTime(),
            inactiveDays, 0L, 0, 0, 0, currentDay, activity.recentDailyTradeCounts(),
            Map.copyOf(inventories.inputs()), Map.copyOf(inventories.outputs()), Map.copyOf(economy)
        );
    }

    private static int saturatedIntAdd(int value, long added) {
        if (added <= 0L) return Math.max(0, value);
        long result = Math.max(0L, value) + added;
        return result >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) result;
    }

    private static TradePointEconomySavedData.TradePointState copyWithLastProcessedDay(
        TradePointEconomySavedData.TradePointState state, long day
    ) {
        return new TradePointEconomySavedData.TradePointState(
            state.tradePointId(), state.prosperityLevel(), state.prosperityExperience(), state.activity(),
            state.totalTradeValue(), state.totalCargoBought(), state.totalCargoSold(), state.lastTradeGameTime(),
            state.inactiveDays(), state.pendingTradeValue(), state.pendingTradeCount(), state.pendingCargoBought(),
            state.pendingCargoSold(), Math.max(0L, day), state.recentDailyTradeCounts(),
            state.inputsCargoUnits(), state.outputCargoUnits(), state.cargoTypeEconomy()
        );
    }
}
