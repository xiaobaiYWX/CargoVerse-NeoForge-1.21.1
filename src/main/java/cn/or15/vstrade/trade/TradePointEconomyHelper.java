package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.TradePointTerminalBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Collection;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TradePointEconomyHelper {
    private TradePointEconomyHelper() {
    }

    public static double currentBuyModifier(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.buyModifier(), definition) * definition.sensitivityFor(stats.cargoType()).sellPriceModifier();
    }

    public static double yesterdayBuyModifier(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.previousBuyModifier(), definition) * definition.sensitivityFor(stats.cargoType()).sellPriceModifier();
    }

    public static double currentSellModifier(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.sellModifier(), definition) * definition.sensitivityFor(stats.cargoType()).buyPriceModifier();
    }

    public static double yesterdaySellModifier(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoDefinitionId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.previousSellModifier(), definition) * definition.sensitivityFor(stats.cargoType()).buyPriceModifier();
    }

    public static double shopPriceModifier(ServerLevel level, String tradePointId, String cargoType) {
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        TradePointDefinition.CargoTypeSensitivity sensitivity = definition.sensitivityFor(cargoType);
        return sensitivity.sellPriceModifier();
    }

    public static double shopStockModifier(ServerLevel level, String tradePointId, String cargoType) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return stockModifier(state, definition);
    }

    public static double shopRefreshModifier(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return restockTimeModifier(state, definition);
    }

    public static int displayCountBonus(ServerLevel level, String tradePointId, Collection<String> cargoTypes) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        double supply = overallSupply(state, definition);
        return (int) Math.floor(supply * definition.initialListCount());
    }

    public static double cargoStockModifier(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return stockModifier(state, definition);
    }

    public static double currentProsperity(ServerLevel level, String tradePointId) {
        return recoveredState(level, tradePointId).prosperity();
    }

    public static double currentActivity(ServerLevel level, String tradePointId) {
        return recoveredState(level, tradePointId).activity();
    }

    public static long listRefreshTime(ServerLevel level, String tradePointId) {
        return tradePointDefinition(level, tradePointId).ticksPerDay();
    }

    public static int initialRestockTime(ServerLevel level, String tradePointId) {
        return tradePointDefinition(level, tradePointId).initialRestockTime();
    }

    public static int initialListCount(ServerLevel level, String tradePointId) {
        return tradePointDefinition(level, tradePointId).initialListCount();
    }

    public static TradePointSnapshot snapshot(ServerLevel level, String tradePointId) {
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        int nextRequirement = definition.prosperityRequirementForNextLevel(state.prosperityLevel());
        double overallSupply = overallSupply(state, definition);
        int recentTradeCount = Arrays.stream(state.recentDailyTradeCounts()).sum();
        long ticksPerDay = Math.max(1L, definition.ticksPerDay());
        long dayProgress = Math.floorMod(level.getDayTime(), ticksPerDay);
        long ticksToNextDay = dayProgress == 0L ? ticksPerDay : ticksPerDay - dayProgress;

        List<SupplyEntry> supplies = new ArrayList<>();
        for (String cargoType : definition.supplyCargoTypes().keySet()) {
            supplies.add(new SupplyEntry(cargoType, supplyFor(state, cargoType)));
        }

        return new TradePointSnapshot(
            definition.displayName(),
            state.prosperityLevel(),
            state.prosperityExperience(),
            nextRequirement,
            state.activity(),
            recentTradeCount,
            ticksToNextDay,
            definition.initialRestockTime(),
            restockTimeModifier(state, definition),
            definition.initialListCount(),
            definition.initialListCount() + (int) Math.floor(overallSupply * definition.initialListCount()),
            overallSupply,
            List.copyOf(supplies),
            List.copyOf(definition.highSensitivityCargoTypes().keySet()),
            List.copyOf(definition.lowSensitivityCargoTypes().keySet())
        );
    }

    public static void registerDefinition(ServerLevel level, String tradePointId, String tradePointDefinitionId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null) {
            data.registerTradePoint(
                effectiveTradePointId(tradePointId),
                tradePointDefinitionId,
                level.dimension().location().toString(),
                pos
            );
        }
    }

    public static void unregisterDefinition(ServerLevel level, String tradePointId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null) {
            data.unregisterTradePoint(effectiveTradePointId(tradePointId), level.dimension().location().toString(), pos);
        }
    }

    public static String ensureDefinitionRegistered(ServerLevel level, String tradePointId, String cachedTradePointDefinitionId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return "";
        }
        String effectiveTradePointId = effectiveTradePointId(tradePointId);
        String registeredDefinitionId = isTradePointActive(level, effectiveTradePointId)
            ? data.definitionIdFor(effectiveTradePointId)
            : "";
        if (!registeredDefinitionId.isBlank()) {
            return registeredDefinitionId;
        }
        return "";
    }

    public static boolean isTradePointActive(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return false;
        }
        String effectiveTradePointId = effectiveTradePointId(tradePointId);
        TradePointEconomySavedData.TradePointRegistration registration = data.registrationFor(effectiveTradePointId);
        if (registration == null || registration.definitionId().isBlank()) {
            return false;
        }
        if (!level.dimension().location().toString().equals(registration.dimensionId())) {
            return false;
        }
        BlockPos pos = registration.pos();
        if (pos == null || !level.isLoaded(pos)) {
            return true;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof TradePointTerminalBlockEntity terminal
            && effectiveTradePointId.equals(terminal.effectiveTradePointId())) {
            return true;
        }
        data.unregisterTradePoint(effectiveTradePointId, registration.dimensionId(), pos);
        return false;
    }

    public static void recordPurchase(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        recordPurchase(level, tradePointId, cargoDefinitionId, 0);
    }

    public static void recordPurchase(ServerLevel level, String tradePointId, String cargoDefinitionId, int tradeValue) {
        recordTrade(level, tradePointId, cargoDefinitionId, Math.max(0, tradeValue), true);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        recordSale(level, tradePointId, cargoDefinitionId, 0);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId, int tradeValue) {
        recordTrade(level, tradePointId, cargoDefinitionId, Math.max(0, tradeValue), false);
    }

    public static void recordShopSale(ServerLevel level, String tradePointId, String cargoType, int tradeValue, int units) {
        if (!isTradePointActive(level, tradePointId)) {
            return;
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return;
        }
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        long gameTime = level.getDayTime();
        TradePointEconomySavedData.TradePointState state = recover(
            data.getOrCreate(effectiveTradePointId(tradePointId), gameTime, definition),
            gameTime,
            definition
        );
        String safeCargoType = CargoType.normalize(cargoType);
        int safeUnits = Math.max(0, units);
        int safeTradeValue = Math.max(0, tradeValue);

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
            state.tradePointId(),
            state.prosperityLevel(),
            state.prosperityExperience(),
            state.activity(),
            state.totalTradeValue() + safeTradeValue,
            state.totalCargoBought(),
            state.totalCargoSold() + safeUnits,
            gameTime,
            state.inactiveDays(),
            state.pendingTradeValue(),
            state.pendingTradeCount(),
            0.0D,
            state.pendingCargoBought(),
            state.pendingCargoSold(),
            state.lastProcessedDay(),
            state.recentDailyTradeCounts(),
            state.supplyByCargoType(),
            Map.copyOf(cargoTypes),
            state.cargoDefinitionStats()
        ));
    }

    private static void recordTrade(ServerLevel level, String tradePointId, String cargoDefinitionId, int tradeValue, boolean tradePointSoldCargo) {
        if (!isTradePointActive(level, tradePointId)) {
            return;
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return;
        }
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        long gameTime = level.getDayTime();
        TradePointEconomySavedData.TradePointState state = recover(
            data.getOrCreate(effectiveTradePointId(tradePointId), gameTime, definition),
            gameTime,
            definition
        );
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        String cargoType = cargoType(safeCargoDefinitionId);
        TradePointDefinition.CargoTypeSensitivity sensitivity = definition.sensitivityFor(cargoType);
        CargoDefinition cargoDefinition = CargoDefinitionReloadListener.INSTANCE.get(safeCargoDefinitionId);
        double prosperityExperience = cargoDefinition == null ? 0.0D : cargoDefinition.tradePointExperience() * sensitivity.prosperityExperienceModifier();
        ProsperityProgress prosperityProgress = addProsperityExperience(definition, state.prosperityLevel(), state.prosperityExperience(), prosperityExperience);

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

        Map<String, Double> supplyByCargoType = new LinkedHashMap<>(state.supplyByCargoType());
        TradePointDefinition.CargoSupply cargoSupply = definition.supplyCargoTypes().get(cargoType);
        if (!tradePointSoldCargo && cargoSupply != null) {
            double currentSupply = supplyByCargoType.getOrDefault(cargoType, 0.0D);
            double supplyGain = cargoSizeCoefficient(cargoDefinition == null ? CargoLevel.DEFAULT : cargoDefinition.cargoLevel())
                * cargoSupply.supplyGrowthMultiplier();
            supplyByCargoType.put(cargoType, clamp01(currentSupply + supplyGain));
        }

        data.put(new TradePointEconomySavedData.TradePointState(
            state.tradePointId(),
            prosperityProgress.level(),
            prosperityProgress.experience(),
            state.activity(),
            state.totalTradeValue() + tradeValue,
            state.totalCargoBought() + (tradePointSoldCargo ? 0 : 1),
            state.totalCargoSold() + (tradePointSoldCargo ? 1 : 0),
            gameTime,
            state.inactiveDays(),
            state.pendingTradeValue() + tradeValue,
            state.pendingTradeCount() + 1,
            0.0D,
            state.pendingCargoBought() + (tradePointSoldCargo ? 0 : 1),
            state.pendingCargoSold() + (tradePointSoldCargo ? 1 : 0),
            state.lastProcessedDay(),
            state.recentDailyTradeCounts(),
            Map.copyOf(supplyByCargoType),
            Map.copyOf(cargoTypes),
            Map.copyOf(cargoDefinitions)
        ));
    }

    private static TradePointEconomySavedData.CargoDefinitionStats recoveredStats(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId, cargoDefinitionId);
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        return state.cargoDefinitionStats().getOrDefault(safeCargoDefinitionId, TradePointEconomySavedData.CargoDefinitionStats.empty(safeCargoDefinitionId, cargoType(safeCargoDefinitionId)));
    }

    private static TradePointEconomySavedData.TradePointState recoveredState(ServerLevel level, String tradePointId) {
        return recoveredState(level, tradePointId, tradePointId);
    }

    private static TradePointEconomySavedData.TradePointState recoveredState(ServerLevel level, String tradePointId, String fallback) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return TradePointEconomySavedData.TradePointState.initial(effectiveTradePointId(tradePointId), 0L, tradePointDefinition(level, tradePointId));
        }
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        long gameTime = level.getDayTime();
        TradePointEconomySavedData.TradePointState state = recover(
            data.getOrCreate(effectiveTradePointId(tradePointId), gameTime, definition),
            gameTime,
            definition
        );
        data.put(state);
        return state;
    }

    private static TradePointEconomySavedData.TradePointState recover(TradePointEconomySavedData.TradePointState state,
                                                                      long gameTime,
                                                                      TradePointDefinition definition) {
        long currentDay = TradePointEconomySavedData.dayIndex(gameTime, definition.ticksPerDay());
        long elapsedDays = Math.max(0L, currentDay - state.lastProcessedDay());
        if (elapsedDays <= 0L) {
            return state;
        }

        int prosperityLevel = state.prosperityLevel();
        double prosperityExperience = state.prosperityExperience();
        double activity = state.activity();
        int inactiveDays = state.inactiveDays();
        long pendingTradeValue = state.pendingTradeValue();
        int pendingTradeCount = state.pendingTradeCount();
        int pendingCargoBought = state.pendingCargoBought();
        int pendingCargoSold = state.pendingCargoSold();
        int[] recentDailyTradeCounts = normalizedRecentTradeCounts(state.recentDailyTradeCounts(), definition.activityWindowDays());
        Map<String, Double> supplyByCargoType = new LinkedHashMap<>(state.supplyByCargoType());
        Map<String, TradePointEconomySavedData.CargoDefinitionStats> cargoDefinitions = new LinkedHashMap<>(state.cargoDefinitionStats());

        for (long i = 0; i < elapsedDays; i++) {
            int dayTrades = i == 0L ? Math.max(0, pendingTradeCount) : 0;
            recentDailyTradeCounts = appendDailyTradeCount(recentDailyTradeCounts, dayTrades);
            double actual = clamp01(Arrays.stream(recentDailyTradeCounts).sum() / (double) Math.max(1, definition.expectedDailyTrades() * definition.activityWindowDays()));
            activity = clamp01(activity + definition.activityStep() * (actual - activity));

            if (pendingCargoBought > 0 || pendingCargoSold > 0 || pendingTradeValue > 0L || dayTrades > 0) {
                inactiveDays = 0;
            } else {
                inactiveDays++;
            }
            supplyByCargoType.replaceAll((type, supply) -> clamp01(supply * (1.0D - supplyDailyDecay(definition, type))));

            Map<String, TradePointEconomySavedData.CargoDefinitionStats> updated = new LinkedHashMap<>();
            for (Map.Entry<String, TradePointEconomySavedData.CargoDefinitionStats> entry : cargoDefinitions.entrySet()) {
                TradePointEconomySavedData.CargoDefinitionStats stats = entry.getValue();
                double previousBuy = stats.buyModifier();
                double previousSell = stats.sellModifier();
                double buy = clamp(moveTowardOne(stats.buyModifier(), definition.dailyPriceRecoveryStep()) + stats.pendingBuyTrades() * definition.tradePriceStep() * activity, definition);
                double sell = clamp(moveTowardOne(stats.sellModifier(), definition.dailyPriceRecoveryStep()) - stats.pendingSellTrades() * definition.tradePriceStep() * activity, definition);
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
            pendingTradeCount = 0;
            pendingCargoBought = 0;
            pendingCargoSold = 0;
        }

        return new TradePointEconomySavedData.TradePointState(
            state.tradePointId(),
            prosperityLevel,
            prosperityExperience,
            activity,
            state.totalTradeValue(),
            state.totalCargoBought(),
            state.totalCargoSold(),
            state.lastTradeGameTime(),
            inactiveDays,
            pendingTradeValue,
            pendingTradeCount,
            0.0D,
            pendingCargoBought,
            pendingCargoSold,
            currentDay,
            recentDailyTradeCounts,
            Map.copyOf(supplyByCargoType),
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

    private static double clamp(double value, TradePointDefinition definition) {
        return Math.max(definition.minPriceModifier(), Math.min(definition.maxPriceModifier(), value));
    }

    private static double stockModifier(TradePointEconomySavedData.TradePointState state, TradePointDefinition definition) {
        return 1.0D + overallSupply(state, definition);
    }

    private static double restockTimeModifier(TradePointEconomySavedData.TradePointState state, TradePointDefinition definition) {
        double activity = clamp01(state.activity());
        return Math.max(0.0D, 1.0D - activity * (1.0D - definition.restockMinMultiplier()));
    }

    private static double supplyFor(TradePointEconomySavedData.TradePointState state, String cargoType) {
        if (state == null || state.supplyByCargoType() == null) {
            return 0.0D;
        }
        return clamp01(state.supplyByCargoType().getOrDefault(CargoType.normalize(cargoType), 0.0D));
    }

    private static double overallSupply(TradePointEconomySavedData.TradePointState state, TradePointDefinition definition) {
        if (definition.supplyCargoTypes().isEmpty()) {
            return 0.0D;
        }
        double total = 0.0D;
        for (String cargoType : definition.supplyCargoTypes().keySet()) {
            total += supplyFor(state, cargoType);
        }
        return clamp01(total / definition.supplyCargoTypes().size());
    }

    private static double supplyDailyDecay(TradePointDefinition definition, String cargoType) {
        TradePointDefinition.CargoSupply cargoSupply = definition.supplyCargoTypes().get(CargoType.normalize(cargoType));
        return cargoSupply == null ? TradePointDefinition.DEFAULT_SUPPLY_DAILY_DECAY : cargoSupply.supplyDailyDecay();
    }

    private static ProsperityProgress addProsperityExperience(TradePointDefinition definition, int level, double experience, double addedExperience) {
        int currentLevel = Math.max(0, Math.min(definition.maxProsperityLevel(), level));
        double currentExperience = Math.max(0.0D, experience) + Math.max(0.0D, addedExperience);
        while (currentLevel < definition.maxProsperityLevel()) {
            int required = definition.prosperityRequirementForNextLevel(currentLevel);
            if (required == Integer.MAX_VALUE || currentExperience < required) {
                break;
            }
            currentExperience -= required;
            currentLevel++;
        }
        if (currentLevel >= definition.maxProsperityLevel()) {
            currentExperience = 0.0D;
        }
        return new ProsperityProgress(currentLevel, currentExperience);
    }

    private static int[] normalizedRecentTradeCounts(int[] source, int windowDays) {
        int size = Math.max(1, windowDays);
        int[] out = new int[size];
        if (source == null || source.length == 0) {
            return out;
        }
        int copy = Math.min(source.length, out.length);
        System.arraycopy(source, source.length - copy, out, out.length - copy, copy);
        return out;
    }

    private static int[] appendDailyTradeCount(int[] source, int count) {
        int[] out = source == null || source.length == 0 ? new int[1] : source.clone();
        if (out.length > 1) {
            System.arraycopy(out, 1, out, 0, out.length - 1);
        }
        out[out.length - 1] = Math.max(0, count);
        return out;
    }

    private static double cargoSizeCoefficient(String cargoLevel) {
        return switch (CargoLevel.normalize(cargoLevel)) {
            case "S" -> 0.05D;
            case "M" -> 0.08D;
            case "L" -> 0.15D;
            case "X" -> 0.25D;
            case "XL" -> 0.4D;
            default -> 0.08D;
        };
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private static TradePointDefinition tradePointDefinition(ServerLevel level, String tradePointId) {
        String definitionId = "";
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null && isTradePointActive(level, tradePointId)) {
            definitionId = data.definitionIdFor(effectiveTradePointId(tradePointId));
        }
        return TradePointDefinitionReloadListener.INSTANCE.get(definitionId.isBlank() ? tradePointId : definitionId);
    }

    private static String cargoType(String cargoDefinitionId) {
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(safe(cargoDefinitionId));
        return definition == null ? CargoType.NONE.id() : CargoType.normalize(definition.cargoType());
    }

    private static String effectiveTradePointId(String tradePointId) {
        String safeTradePointId = safe(tradePointId);
        return safeTradePointId.isBlank() ? "cargoverse:default" : safeTradePointId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private record ProsperityProgress(int level, double experience) {
    }

    public record SupplyEntry(String cargoType, double supply) {
    }

    public record TradePointSnapshot(
        String displayName,
        int prosperityLevel,
        double prosperityExperience,
        int nextProsperityExperience,
        double activity,
        int recentTradeCount,
        long ticksToNextDay,
        int initialRestockTime,
        double restockTimeModifier,
        int initialListCount,
        int displayCount,
        double overallSupply,
        List<SupplyEntry> supplyEntries,
        List<String> highSensitivityCargoTypes,
        List<String> lowSensitivityCargoTypes
    ) {
        public static TradePointSnapshot empty(String displayName, int prosperityLevel, double activity) {
            return new TradePointSnapshot(
                displayName == null ? "" : displayName,
                Math.max(0, prosperityLevel),
                0.0D,
                Integer.MAX_VALUE,
                Math.max(0.0D, activity),
                0,
                0L,
                TradePointDefinition.DEFAULT_INITIAL_RESTOCK_TIME,
                1.0D,
                TradePointDefinition.DEFAULT_INITIAL_LIST_COUNT,
                TradePointDefinition.DEFAULT_INITIAL_LIST_COUNT,
                0.0D,
                List.of(),
                List.of(),
                List.of()
            );
        }
    }
}
