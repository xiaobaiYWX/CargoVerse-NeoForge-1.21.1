package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Applies purchases, buybacks, and shop sales to authoritative state. */
public final class TradePointTransactionService {
    private TradePointTransactionService() {}

    public static void recordPurchase(ServerLevel level, String tradePointId, String cargoType, int tradeValue) {
        recordTrade(level, tradePointId, cargoType, Math.max(0, tradeValue), true, 0, 0);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoType, int tradeValue,
                           int tradePointExperience, int cargoUnits) {
        recordTrade(level, tradePointId, cargoType, Math.max(0, tradeValue), false,
            Math.max(0, tradePointExperience), Math.max(0, cargoUnits));
    }

    public static void recordShopSale(ServerLevel level, String tradePointId, String cargoType,
                               int tradeValue, int units) {
        if (!TradePointEconomyHelper.isTradePointActive(level, tradePointId)) return;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        TradePointDefinition definition = TradePointEconomyHelper.tradePointDefinition(level, tradePointId);
        long gameTime = level.getGameTime();
        TradePointState state = TradePointDayProcessor.recover(
            data.getOrCreate(TradePointIds.effective(tradePointId), gameTime, definition), gameTime, definition);
        String type = CargoType.normalize(cargoType);
        int safeUnits = Math.max(0, units);
        int safeValue = Math.max(0, tradeValue);
        Map<String, CargoTypeEconomyState> economy = new LinkedHashMap<>(state.cargoTypeEconomy());
        CargoTypeEconomyState stats = economy.getOrDefault(type,
            CargoTypeEconomyState.empty(type));
        economy.put(type, new CargoTypeEconomyState(type, stats.buyModifier(),
            stats.sellModifier(), stats.previousBuyModifier(), stats.previousSellModifier(),
            stats.pendingBuyTrades(), stats.pendingSellTrades(), stats.boughtCount(),
            stats.soldCount() + safeUnits, stats.tradeValue() + safeValue, gameTime));
        data.put(copyState(state, state.prosperityLevel(), state.prosperityExperience(),
            state.totalTradeValue() + safeValue, state.totalCargoBought(), state.totalCargoSold() + safeUnits,
            gameTime, state.pendingTradeValue(), state.pendingTradeCount(), state.pendingCargoBought(),
            state.pendingCargoSold(), state.inputsCargoUnits(), Map.copyOf(economy)));
    }

    private static void recordTrade(ServerLevel level, String tradePointId, String cargoTypeValue,
                                    int tradeValue, boolean tradePointSoldCargo,
                                    int tradePointExperience, int cargoUnits) {
        if (!TradePointEconomyHelper.isTradePointActive(level, tradePointId)) return;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        TradePointDefinition definition = TradePointEconomyHelper.tradePointDefinition(level, tradePointId);
        long gameTime = level.getGameTime();
        TradePointState state = TradePointDayProcessor.recover(
            data.getOrCreate(TradePointIds.effective(tradePointId), gameTime, definition), gameTime, definition);
        String cargoType = CargoType.normalize(cargoTypeValue);
        TradePointDefinition.ResourceDefinition resource = tradePointSoldCargo
            ? definition.outputResource(cargoType) : definition.inputResource(cargoType);
        if (resource == null) return;
        double addedExperience = tradePointSoldCargo ? 0.0D
            : tradePointExperience * resource.prosperityExperienceModifier();
        TradePointProgressionService.ProsperityProgress progress =
            TradePointProgressionService.addProsperityExperience(definition, state.prosperityLevel(),
                state.prosperityExperience(), addedExperience);
        Map<String, CargoTypeEconomyState> economy = new LinkedHashMap<>(state.cargoTypeEconomy());
        CargoTypeEconomyState stats = economy.getOrDefault(cargoType,
            CargoTypeEconomyState.empty(cargoType));
        economy.put(cargoType, new CargoTypeEconomyState(cargoType,
            stats.buyModifier(), stats.sellModifier(), stats.previousBuyModifier(), stats.previousSellModifier(),
            stats.pendingBuyTrades() + (tradePointSoldCargo ? 1 : 0),
            stats.pendingSellTrades() + (tradePointSoldCargo ? 0 : 1),
            stats.boughtCount() + (tradePointSoldCargo ? 0 : 1),
            stats.soldCount() + (tradePointSoldCargo ? 1 : 0), stats.tradeValue() + tradeValue, gameTime));
        Map<String, Double> inputs = new LinkedHashMap<>(state.inputsCargoUnits());
        TradePointDefinition.ResourceDefinition consumed = definition.inputResource(cargoType);
        if (!tradePointSoldCargo && consumed != null && consumed.inventory().enabled())
            inputs.put(cargoType, Math.min(consumed.inventory().max(),
                inputs.getOrDefault(cargoType, 0.0D) + cargoUnits));
        data.put(copyState(state, progress.level(), progress.experience(), state.totalTradeValue() + tradeValue,
            state.totalCargoBought() + (tradePointSoldCargo ? 0 : 1),
            state.totalCargoSold() + (tradePointSoldCargo ? 1 : 0), gameTime,
            state.pendingTradeValue() + tradeValue, state.pendingTradeCount() + 1,
            state.pendingCargoBought() + (tradePointSoldCargo ? 0 : 1),
            state.pendingCargoSold() + (tradePointSoldCargo ? 1 : 0), Map.copyOf(inputs), Map.copyOf(economy)));
    }

    private static TradePointState copyState(
        TradePointState state, int prosperityLevel, double prosperityExperience,
        long totalTradeValue, int totalCargoBought, int totalCargoSold, long lastTradeGameTime,
        long pendingTradeValue, int pendingTradeCount, int pendingCargoBought, int pendingCargoSold,
        Map<String, Double> inputs, Map<String, CargoTypeEconomyState> economy
    ) {
        return new TradePointState(state.tradePointId(), prosperityLevel,
            prosperityExperience, state.activity(), totalTradeValue, totalCargoBought, totalCargoSold,
            lastTradeGameTime, state.inactiveDays(), pendingTradeValue, pendingTradeCount,
            pendingCargoBought, pendingCargoSold, state.lastProcessedDay(), state.recentDailyTradeCounts(),
            inputs, state.outputCargoUnits(), economy);
    }
}
