package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.TradePointTerminalBlockEntity;
import cn.or15.vstrade.cargo.CargoLevel;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Collection;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.HashSet;

public final class TradePointEconomyHelper {

    private static final List<String> SALE_LEVEL_ORDER = List.of("S", "M", "L", "X", "XL", "SP");

    private TradePointEconomyHelper() {
    }

    public static List<TradePointEconomySavedData.SaleSlot> saleSlots(ServerLevel level, String tradePointId) {
        return dynamicState(level, tradePointId).saleSlots();
    }

    public static int maximumListCount(ServerLevel level, String tradePointId) {
        return dynamicState(level, tradePointId).maximumListCount();
    }

    public static TradePointEconomySavedData.TradePointDynamicState dynamicState(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return new TradePointEconomySavedData.TradePointDynamicState(tradePointId, 0, 0, 1.0D, List.of());
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        TradePointEconomySavedData.TradePointState active = recoveredState(level, tradePointId);
        int signature = dynamicDefinitionSignature(definition);
        TradePointEconomySavedData.TradePointDynamicState current = data.dynamicState(tradePointId);
        if (current == null || current.definitionSignature() != signature) {
            reconcileInventoryTypes(data, active, definition);
            current = rebuildDynamicState(tradePointId, definition, signature, active.activity());
            data.putDynamicState(current);
        } else {
            double multiplier = outputMultiplier(definition, active.activity());
            if (Double.compare(multiplier, current.outputMultiplier()) != 0) {
                current = new TradePointEconomySavedData.TradePointDynamicState(current.tradePointId(),
                    current.definitionSignature(), current.maximumListCount(), multiplier, current.saleSlots());
                data.putDynamicState(current);
            }
        }
        return current;
    }

    private static int dynamicDefinitionSignature(TradePointDefinition definition) {
        int hash = definition.id().hashCode();
        hash = 31 * hash + definition.saleCargo().hashCode();
        hash = 31 * hash + definition.outputResources().hashCode();
        hash = 31 * hash + definition.consumedResources().hashCode();
        hash = 31 * hash + definition.maximumListCount();
        hash = 31 * hash + Double.hashCode(definition.restockQuantityMin());
        hash = 31 * hash + Double.hashCode(definition.restockQuantityMax());
        for (CargoSaleDefinition.CargoEntry entry : definition.saleCargo()) {
            CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
            hash = 31 * hash + (cargo == null ? 0 : cargo.hashCode());
        }
        return hash;
    }

    private static void reconcileInventoryTypes(TradePointEconomySavedData data,
                                                TradePointEconomySavedData.TradePointState state,
                                                TradePointDefinition definition) {
        Map<String, Double> inputs = new LinkedHashMap<>();
        definition.consumedResources().forEach((type, resource) -> {
            if (!resource.inventory().enabled()) return;
            double value = state.inputsCargoUnits().containsKey(type)
                ? state.inputsCargoUnits().get(type) : resource.inventory().initial();
            inputs.put(type, Math.min(resource.inventory().max(), Math.max(0.0D, value)));
        });
        Map<String, Double> outputs = new LinkedHashMap<>();
        definition.outputResources().forEach((type, resource) ->
            outputs.put(type, Math.min(resource.stockMax(), Math.max(0.0D, state.outputCargoUnits().getOrDefault(type, 0.0D)))));
        if (!inputs.equals(state.inputsCargoUnits()) || !outputs.equals(state.outputCargoUnits())) {
            data.put(copyStateWithInventories(state, inputs, outputs));
        }
    }

    private static TradePointEconomySavedData.TradePointDynamicState rebuildDynamicState(
        String tradePointId, TradePointDefinition definition, int signature, double activity) {
        int target = definition.maximumListCount();
        List<TradePointEconomySavedData.SaleSlot> slots = new ArrayList<>();
        Set<String> exact = new HashSet<>();
        Set<String> levelTypes = new HashSet<>();
        Random random = new Random(31L * tradePointId.hashCode() + signature);

        for (CargoSaleDefinition.CargoEntry entry : definition.saleCargo()) {
            if (!entry.alwaysAvailable()) continue;
            addAnySupportedSlot(entry, definition, slots, exact, random);
        }
        for (String levelName : SALE_LEVEL_ORDER) {
            for (Map.Entry<String, TradePointDefinition.CargoTypeSensitivity> output : definition.outputResources().entrySet()) {
                if (slots.stream().filter(slot -> !slot.alwaysAvailable()).count() >= target) break;
                String levelType = levelName + "|" + output.getKey();
                if (levelTypes.contains(levelType)) continue;
                List<CargoSaleDefinition.CargoEntry> candidates = definition.saleCargo().stream()
                    .filter(entry -> !entry.alwaysAvailable())
                    .filter(entry -> {
                        CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
                        return cargo != null && levelName.equals(cargo.cargoLevel()) && cargo.cargoTypes().containsKey(output.getKey());
                    })
                    .filter(entry -> !exact.contains(entry.cargoDefinitionId() + "|" + output.getKey()))
                    .toList();
                if (candidates.isEmpty()) continue;
                CargoSaleDefinition.CargoEntry picked = weightedSalePick(candidates, random);
                slots.add(new TradePointEconomySavedData.SaleSlot(picked.cargoDefinitionId(), output.getKey(),
                    Math.max(picked.requiredProsperity(), output.getValue().requiredProsperity()), false));
                exact.add(picked.cargoDefinitionId() + "|" + output.getKey());
                levelTypes.add(levelType);
            }
        }
        double outputMultiplier = outputMultiplier(definition, activity);
        return new TradePointEconomySavedData.TradePointDynamicState(tradePointId, signature, target, outputMultiplier, slots);
    }

    private static double outputMultiplier(TradePointDefinition definition, double activity) {
        return definition.restockQuantityMin()
            + (definition.restockQuantityMax() - definition.restockQuantityMin()) * Math.max(0.0D, Math.min(1.0D, activity));
    }

    private static void addAnySupportedSlot(CargoSaleDefinition.CargoEntry entry, TradePointDefinition definition,
                                            List<TradePointEconomySavedData.SaleSlot> slots, Set<String> exact, Random random) {
        CargoDefinition cargo = CargoDefinitionReloadListener.INSTANCE.get(entry.cargoDefinitionId());
        if (cargo == null) return;
        List<String> types = cargo.cargoTypes().keySet().stream().filter(definition.outputResources()::containsKey).toList();
        if (types.isEmpty()) return;
        int total = types.stream().mapToInt(type -> Math.max(0, cargo.cargoTypes().get(type).weight())).sum();
        int roll = random.nextInt(Math.max(1, total));
        String type = types.get(types.size() - 1);
        for (String candidate : types) {
            roll -= Math.max(0, cargo.cargoTypes().get(candidate).weight());
            if (roll < 0) { type = candidate; break; }
        }
        if (!exact.add(entry.cargoDefinitionId() + "|" + type)) return;
        slots.add(new TradePointEconomySavedData.SaleSlot(entry.cargoDefinitionId(), type,
            Math.max(entry.requiredProsperity(), definition.outputResources().get(type).requiredProsperity()), true));
    }

    private static CargoSaleDefinition.CargoEntry weightedSalePick(List<CargoSaleDefinition.CargoEntry> entries, Random random) {
        long total = entries.stream().mapToLong(CargoSaleDefinition.CargoEntry::weight).sum();
        long roll = random.nextLong(Math.max(1L, total));
        for (CargoSaleDefinition.CargoEntry entry : entries) {
            roll -= entry.weight();
            if (roll < 0L) return entry;
        }
        return entries.get(entries.size() - 1);
    }

    public static double currentBuyModifier(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoType);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.buyModifier(), definition) * definition.sensitivityFor(stats.cargoType()).sellPriceModifier();
    }

    public static double yesterdayBuyModifier(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoType);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.previousBuyModifier(), definition) * definition.sensitivityFor(stats.cargoType()).sellPriceModifier();
    }

    public static double currentSellModifier(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoType);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.sellModifier(), definition) * definition.sensitivityFor(stats.cargoType()).buyPriceModifier();
    }

    public static double yesterdaySellModifier(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType) {
        TradePointEconomySavedData.CargoDefinitionStats stats = recoveredStats(level, tradePointId, cargoType);
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return clamp(stats.previousSellModifier(), definition) * definition.sensitivityFor(stats.cargoType()).buyPriceModifier();
    }

    public static double shopPriceModifier(ServerLevel level, String tradePointId, String cargoType) {
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        TradePointDefinition.CargoTypeSensitivity sensitivity = definition.sensitivityFor(cargoType);
        return sensitivity.sellPriceModifier();
    }

    public static int displayCountBonus(ServerLevel level, String tradePointId, Collection<String> cargoTypes) {
        return 0;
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

    public static int initialListCount(ServerLevel level, String tradePointId) {
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return definition.listCountForLevel(recoveredState(level, tradePointId).prosperityLevel());
    }

    public static double outputCargoUnits(ServerLevel level, String tradePointId, String cargoType) {
        return recoveredState(level, tradePointId).outputCargoUnits()
            .getOrDefault(CargoType.normalize(cargoType), 0.0D);
    }

    public static boolean hasOutputCargoUnits(ServerLevel level, String tradePointId, String cargoType, int requiredUnits) {
        return requiredUnits <= 0 || outputCargoUnits(level, tradePointId, cargoType) >= requiredUnits;
    }

    public static boolean consumeOutputCargoUnits(ServerLevel level, String tradePointId, String cargoType, int requiredUnits) {
        Map<String, Long> requirement = new LinkedHashMap<>();
        requirement.put(CargoType.normalize(cargoType), Math.max(0L, requiredUnits));
        return consumeOutputCargoUnits(level, tradePointId, requirement);
    }

    public static boolean consumeOutputCargoUnits(ServerLevel level, String tradePointId, Map<String, Long> requiredUnitsByCargoType) {
        if (requiredUnitsByCargoType == null || requiredUnitsByCargoType.isEmpty()) return true;
        if (!isTradePointActive(level, tradePointId)) return false;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        Map<String, Long> normalizedRequirements = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : requiredUnitsByCargoType.entrySet()) {
            long units = entry.getValue() == null ? 0L : Math.max(0L, entry.getValue());
            if (units <= 0L) continue;
            String type = CargoType.normalize(entry.getKey());
            try {
                normalizedRequirements.put(type, Math.addExact(normalizedRequirements.getOrDefault(type, 0L), units));
            } catch (ArithmeticException ignored) {
                return false;
            }
        }
        if (normalizedRequirements.isEmpty()) return true;
        for (Map.Entry<String, Long> entry : normalizedRequirements.entrySet()) {
            double current = state.outputCargoUnits().getOrDefault(entry.getKey(), 0.0D);
            if (current < entry.getValue()) return false;
        }
        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        for (Map.Entry<String, Long> entry : normalizedRequirements.entrySet()) {
            double current = outputs.getOrDefault(entry.getKey(), 0.0D);
            outputs.put(entry.getKey(), current - entry.getValue());
        }
        data.put(copyStateWithInventories(state, state.inputsCargoUnits(), Map.copyOf(outputs)));
        return true;
    }

    public static TradePointDefinition definition(ServerLevel level, String tradePointId) {
        return tradePointDefinition(level, tradePointId);
    }

    public static boolean advanceTradeDays(ServerLevel level, String tradePointId, int days) {
        int safeDays = Math.max(1, Math.min(10_000, days));
        if (!isTradePointActive(level, tradePointId)) {
            return false;
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return false;
        }
        String effectiveId = effectiveTradePointId(tradePointId);
        TradePointDefinition definition = tradePointDefinition(level, effectiveId);
        long gameTime = level.getGameTime();
        TradePointEconomySavedData.TradePointState current = recover(
            data.getOrCreate(effectiveId, gameTime, definition),
            gameTime,
            definition
        );
        long advancedDay = current.lastProcessedDay() > Long.MAX_VALUE - safeDays
            ? Long.MAX_VALUE
            : current.lastProcessedDay() + safeDays;
        long period = Math.max(1L, definition.ticksPerDay());
        long syntheticGameTime = advancedDay > Long.MAX_VALUE / period
            ? Long.MAX_VALUE
            : advancedDay * period;
        TradePointEconomySavedData.TradePointState advanced = recover(current, syntheticGameTime, definition);
        long currentDay = TradePointEconomySavedData.dayIndex(gameTime, period);
        data.put(copyStateWithLastProcessedDay(advanced, currentDay));
        return true;
    }

    public static TradePointSnapshot snapshot(ServerLevel level, String tradePointId) {
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        int nextRequirement = definition.prosperityRequirementForNextLevel(state.prosperityLevel());
        int recentTradeCount = Arrays.stream(state.recentDailyTradeCounts()).sum();
        long ticksPerDay = Math.max(1L, definition.ticksPerDay());
        long dayProgress = Math.floorMod(level.getGameTime(), ticksPerDay);
        long ticksToNextDay = dayProgress == 0L ? ticksPerDay : ticksPerDay - dayProgress;

        List<SupplyEntry> inputInventories = new ArrayList<>();
        for (Map.Entry<String, TradePointDefinition.CargoTypeSensitivity> entry : definition.consumedResources().entrySet()) {
            if (!entry.getValue().inventory().enabled()) continue;
            String cargoType = entry.getKey();
            inputInventories.add(new SupplyEntry(cargoType, inputCargoUnitsFor(state, cargoType), entry.getValue().inventory().max()));
        }
        List<SupplyEntry> outputInventories = new ArrayList<>();
        for (Map.Entry<String, TradePointDefinition.CargoTypeSensitivity> entry : definition.outputResources().entrySet()) {
            String cargoType = entry.getKey();
            outputInventories.add(new SupplyEntry(
                cargoType,
                outputCargoUnitsFor(state, cargoType),
                entry.getValue().stockMax()
            ));
        }

        return new TradePointSnapshot(
            definition.displayName(),
            state.prosperityLevel(),
            state.prosperityExperience(),
            nextRequirement,
            state.activity(),
            recentTradeCount,
            ticksToNextDay,
            ticksPerDay,
            definition.listCountForLevel(state.prosperityLevel()),
            definition.listCountForLevel(state.prosperityLevel()),
            List.copyOf(inputInventories),
            List.copyOf(outputInventories),
            List.copyOf(definition.outputResources().keySet()),
            List.copyOf(definition.consumedResources().keySet())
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
            data.unregisterTradePoint(
                effectiveTradePointId(tradePointId),
                level.dimension().location().toString(),
                pos
            );
        }
    }

    public static String registeredDefinitionId(ServerLevel level, String tradePointId) {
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

    public static void recordPurchase(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType, int tradeValue) {
        recordTrade(level, tradePointId, cargoDefinitionId, cargoType, Math.max(0, tradeValue), true);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType, int tradeValue) {
        recordSale(level, tradePointId, cargoDefinitionId, cargoType, tradeValue, 0, 0);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType, int tradeValue, int tradePointExperience) {
        recordSale(level, tradePointId, cargoDefinitionId, cargoType, tradeValue, tradePointExperience, 0);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoType, int tradeValue, int tradePointExperience, int cargoUnits) {
        recordTrade(level, tradePointId, cargoDefinitionId, cargoType, Math.max(0, tradeValue), false, Math.max(0, tradePointExperience), Math.max(0, cargoUnits));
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
        long gameTime = level.getGameTime();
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
            state.pendingCargoBought(),
            state.pendingCargoSold(),
            state.lastProcessedDay(),
            state.recentDailyTradeCounts(),
            state.inputsCargoUnits(),
            state.outputCargoUnits(),
            Map.copyOf(cargoTypes),
            state.cargoDefinitionStats()
        ));
    }

    private static void recordTrade(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoTypeOverride, int tradeValue, boolean tradePointSoldCargo) {
        recordTrade(level, tradePointId, cargoDefinitionId, cargoTypeOverride, tradeValue, tradePointSoldCargo, 0, 0);
    }

    private static void recordTrade(ServerLevel level, String tradePointId, String cargoDefinitionId, String cargoTypeOverride, int tradeValue, boolean tradePointSoldCargo, int tradePointExperience, int cargoUnits) {
        if (!isTradePointActive(level, tradePointId)) {
            return;
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return;
        }
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        long gameTime = level.getGameTime();
        TradePointEconomySavedData.TradePointState state = recover(
            data.getOrCreate(effectiveTradePointId(tradePointId), gameTime, definition),
            gameTime,
            definition
        );
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        String cargoType = CargoType.normalize(cargoTypeOverride);
        TradePointDefinition.CargoTypeSensitivity sensitivity = definition.sensitivityFor(cargoType);
        double prosperityExperience = tradePointSoldCargo ? 0.0D : tradePointExperience * sensitivity.prosperityExperienceModifier();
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
        TradePointEconomySavedData.CargoDefinitionStats stats = cargoDefinitions.getOrDefault(cargoType, TradePointEconomySavedData.CargoDefinitionStats.empty(cargoType, cargoType));
        cargoDefinitions.put(cargoType, new TradePointEconomySavedData.CargoDefinitionStats(
            cargoType,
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

        Map<String, Double> inputsCargoUnits = new LinkedHashMap<>(state.inputsCargoUnits());
        TradePointDefinition.CargoTypeSensitivity consumedResource = definition.consumedResources().get(cargoType);
        if (!tradePointSoldCargo && consumedResource != null && consumedResource.inventory().enabled()) {
            double currentSupply = inputsCargoUnits.getOrDefault(cargoType, 0.0D);
            inputsCargoUnits.put(cargoType, Math.min(consumedResource.inventory().max(), currentSupply + cargoUnits));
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
            state.pendingCargoBought() + (tradePointSoldCargo ? 0 : 1),
            state.pendingCargoSold() + (tradePointSoldCargo ? 1 : 0),
            state.lastProcessedDay(),
            state.recentDailyTradeCounts(),
            Map.copyOf(inputsCargoUnits),
            state.outputCargoUnits(),
            Map.copyOf(cargoTypes),
            Map.copyOf(cargoDefinitions)
        ));
    }

    private static TradePointEconomySavedData.CargoDefinitionStats recoveredStats(ServerLevel level, String tradePointId, String cargoDefinitionId) {
        TradePointEconomySavedData.TradePointState state = recoveredState(level, tradePointId);
        String type = CargoType.normalize(cargoDefinitionId);
        return state.cargoDefinitionStats().getOrDefault(type, TradePointEconomySavedData.CargoDefinitionStats.empty(type, type));
    }

    private static TradePointEconomySavedData.TradePointState recoveredState(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            return TradePointEconomySavedData.TradePointState.initial(effectiveTradePointId(tradePointId), 0L, tradePointDefinition(level, tradePointId));
        }
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        long gameTime = level.getGameTime();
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
        if (currentDay < state.lastProcessedDay()) {
            return copyStateWithLastProcessedDay(state, currentDay);
        }
        long elapsedDays = currentDay - state.lastProcessedDay();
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
        Map<String, Double> inputsCargoUnits = new LinkedHashMap<>(state.inputsCargoUnits());
        Map<String, Double> outputCargoUnits = new LinkedHashMap<>(state.outputCargoUnits());
        Map<String, TradePointEconomySavedData.CargoDefinitionStats> cargoDefinitions = new LinkedHashMap<>(state.cargoDefinitionStats());

        ActivityRecovery activityRecovery = recoverActivity(
            activity,
            recentDailyTradeCounts,
            elapsedDays,
            pendingTradeCount,
            definition
        );
        activity = activityRecovery.activity();
        recentDailyTradeCounts = activityRecovery.recentDailyTradeCounts();
        InventoryRecovery inventoryRecovery = recoverInventories(
            inputsCargoUnits,
            outputCargoUnits,
            definition,
            elapsedDays,
            activity,
            prosperityLevel
        );
        inputsCargoUnits = inventoryRecovery.inputs();
        outputCargoUnits = inventoryRecovery.outputs();

        boolean hadTrade = pendingCargoBought > 0 || pendingCargoSold > 0 || pendingTradeValue > 0L || pendingTradeCount > 0;
        inactiveDays = hadTrade ? clampIntAdd(0, elapsedDays - 1L) : clampIntAdd(inactiveDays, elapsedDays);
        cargoDefinitions = recoverPrices(cargoDefinitions, definition, elapsedDays, activityRecovery.firstDayActivity());
        pendingTradeValue = 0L;
        pendingTradeCount = 0;
        pendingCargoBought = 0;
        pendingCargoSold = 0;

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
            pendingCargoBought,
            pendingCargoSold,
            currentDay,
            recentDailyTradeCounts,
            Map.copyOf(inputsCargoUnits),
            Map.copyOf(outputCargoUnits),
            state.cargoTypeStats(),
            Map.copyOf(cargoDefinitions)
        );
    }


    private static ActivityRecovery recoverActivity(double activity,
                                                    int[] recentDailyTradeCounts,
                                                    long elapsedDays,
                                                    int pendingTradeCount,
                                                    TradePointDefinition definition) {
        int[] recoveredCounts = appendDailyTradeCounts(recentDailyTradeCounts, elapsedDays, pendingTradeCount);
        int windowDays = Math.max(1, recoveredCounts.length);
        int capacity = Math.max(1, definition.expectedDailyTrades() * windowDays);
        long firstDayTradeCount = Math.max(0, pendingTradeCount);
        for (int i = 1; i < recentDailyTradeCounts.length; i++) {
            firstDayTradeCount += Math.max(0, recentDailyTradeCounts[i]);
        }
        double firstDayActual = clamp01(firstDayTradeCount / (double) capacity);
        double firstDayActivity = stepActivity(activity, firstDayActual, definition.activityStep());
        double recoveredActivity = activityAfterDays(
            activity,
            recentDailyTradeCounts,
            elapsedDays,
            firstDayTradeCount,
            capacity,
            definition.activityStep()
        );
        return new ActivityRecovery(recoveredActivity, firstDayActivity, recoveredCounts);
    }

    private static double activityAfterDays(double activity,
                                            int[] recentDailyTradeCounts,
                                            long elapsedDays,
                                            long firstDayTradeCount,
                                            int capacity,
                                            double step) {
        if (elapsedDays <= 0L) {
            return clamp01(activity);
        }
        double safeStep = clamp01(step);
        double retain = 1.0D - safeStep;
        double recovered = Math.pow(retain, elapsedDays) * clamp01(activity);
        int windowDays = Math.max(1, recentDailyTradeCounts.length);
        int activeWindowDays = (int) Math.min(elapsedDays, windowDays);
        long rollingTradeCount = Math.max(0L, firstDayTradeCount);

        // Only the fixed activity window contributes non-zero targets. All later
        // inactive days are folded into the retain^elapsedDays term above.
        for (int windowDay = 1; windowDay <= activeWindowDays; windowDay++) {
            double actual = clamp01(rollingTradeCount / (double) Math.max(1, capacity));
            recovered += safeStep * Math.pow(retain, elapsedDays - windowDay) * actual;
            if (windowDay < windowDays) {
                rollingTradeCount -= Math.max(0, recentDailyTradeCounts[windowDay]);
            }
        }
        return clamp01(recovered);
    }

    private static int[] appendDailyTradeCounts(int[] source, long days, int firstDayCount) {
        int[] out = source == null || source.length == 0 ? new int[1] : source.clone();
        long safeDays = Math.max(0L, days);
        if (safeDays <= 0L) {
            return out;
        }
        int shift = (int) Math.min(safeDays, out.length);
        if (shift >= out.length) {
            Arrays.fill(out, 0);
        } else {
            System.arraycopy(out, shift, out, 0, out.length - shift);
            Arrays.fill(out, out.length - shift, out.length, 0);
        }
        long firstDayIndex = safeDays - 1L;
        if (firstDayIndex < out.length) {
            out[out.length - 1 - (int) firstDayIndex] = Math.max(0, firstDayCount);
        }
        return out;
    }

    private static double stepActivity(double activity, double actual, double step) {
        double safeStep = clamp01(step);
        return clamp01(activity + safeStep * (clamp01(actual) - activity));
    }

    private static int clampIntAdd(int value, long added) {
        if (added <= 0L) {
            return Math.max(0, value);
        }
        long result = Math.max(0L, value) + added;
        return result >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) result;
    }

    private static InventoryRecovery recoverInventories(Map<String, Double> currentInputs,
                                                         Map<String, Double> currentOutputs,
                                                         TradePointDefinition definition,
                                                         long elapsedDays,
                                                         double activity,
                                                         int prosperityLevel) {
        Map<String, Double> inputs = new LinkedHashMap<>(currentInputs);
        Map<String, Double> outputs = new LinkedHashMap<>(currentOutputs);
        definition.outputResources().keySet().forEach(type -> outputs.putIfAbsent(type, 0.0D));
        double multiplier = definition.restockQuantityMin()
            + (definition.restockQuantityMax() - definition.restockQuantityMin()) * clamp01(activity);

        for (long day = 0L; day < elapsedDays; day++) {
            boolean changed = false;
            for (Map.Entry<String, TradePointDefinition.CargoTypeSensitivity> outputEntry : definition.outputResources().entrySet()) {
                String outputType = outputEntry.getKey();
                TradePointDefinition.CargoTypeSensitivity resource = outputEntry.getValue();
                if (prosperityLevel < resource.requiredProsperity()) continue;

                TradePointDefinition.Production production = resource.production();
                double stockMax = resource.stockMax();
                double current = Math.min(stockMax, outputs.getOrDefault(outputType, 0.0D));
                double naturalIncrease = Math.floor(resource.naturalCargoUnitsIncrease() * multiplier);
                double afterNatural = Math.min(stockMax, current + Math.max(0.0D, naturalIncrease));
                if (afterNatural != current) changed = true;
                current = afterNatural;

                int producedPerBatch = (int) Math.floor(production.outputCargoUnits() * multiplier);
                if (production.enabled() && producedPerBatch > 0 && current < stockMax) {
                    long batches = production.inputs().isEmpty() ? 1L : Long.MAX_VALUE;
                    for (Map.Entry<String, Integer> input : production.inputs().entrySet()) {
                        TradePointDefinition.CargoTypeSensitivity consumed = definition.consumedResources().get(input.getKey());
                        if (consumed == null || !consumed.inventory().enabled()) {
                            batches = 0L;
                            break;
                        }
                        int required = Math.max(1, input.getValue());
                        batches = Math.min(batches, (long) Math.floor(inputs.getOrDefault(input.getKey(), 0.0D) / required));
                    }
                    long usefulBatches = (long) Math.ceil((stockMax - current) / producedPerBatch);
                    batches = Math.min(batches, usefulBatches);
                    if (batches > 0L && batches != Long.MAX_VALUE) {
                        for (Map.Entry<String, Integer> input : production.inputs().entrySet()) {
                            double used = (double) batches * Math.max(1, input.getValue());
                            inputs.put(input.getKey(), Math.max(0.0D, inputs.getOrDefault(input.getKey(), 0.0D) - used));
                        }
                        current = Math.min(stockMax, current + batches * producedPerBatch);
                        changed = true;
                    }
                }
                outputs.put(outputType, current);
            }
            if (!changed) break;
        }
        return new InventoryRecovery(new LinkedHashMap<>(inputs), new LinkedHashMap<>(outputs));
    }

    private static TradePointEconomySavedData.TradePointState copyStateWithInventories(
        TradePointEconomySavedData.TradePointState state,
        Map<String, Double> inputs,
        Map<String, Double> outputs
    ) {
        return new TradePointEconomySavedData.TradePointState(
            state.tradePointId(), state.prosperityLevel(), state.prosperityExperience(), state.activity(),
            state.totalTradeValue(), state.totalCargoBought(), state.totalCargoSold(), state.lastTradeGameTime(),
            state.inactiveDays(), state.pendingTradeValue(), state.pendingTradeCount(), state.pendingCargoBought(),
            state.pendingCargoSold(), state.lastProcessedDay(), state.recentDailyTradeCounts(), inputs, outputs,
            state.cargoTypeStats(), state.cargoDefinitionStats()
        );
    }

    private static TradePointEconomySavedData.TradePointState copyStateWithLastProcessedDay(
        TradePointEconomySavedData.TradePointState state,
        long lastProcessedDay
    ) {
        return new TradePointEconomySavedData.TradePointState(
            state.tradePointId(), state.prosperityLevel(), state.prosperityExperience(), state.activity(),
            state.totalTradeValue(), state.totalCargoBought(), state.totalCargoSold(), state.lastTradeGameTime(),
            state.inactiveDays(), state.pendingTradeValue(), state.pendingTradeCount(), state.pendingCargoBought(),
            state.pendingCargoSold(), Math.max(0L, lastProcessedDay), state.recentDailyTradeCounts(),
            state.inputsCargoUnits(), state.outputCargoUnits(), state.cargoTypeStats(), state.cargoDefinitionStats()
        );
    }

    private static Map<String, TradePointEconomySavedData.CargoDefinitionStats> recoverPrices(
        Map<String, TradePointEconomySavedData.CargoDefinitionStats> cargoDefinitions,
        TradePointDefinition definition,
        long days,
        double firstDayActivity
    ) {
        if (days <= 0L || cargoDefinitions.isEmpty()) {
            return cargoDefinitions;
        }
        Map<String, TradePointEconomySavedData.CargoDefinitionStats> updated = new LinkedHashMap<>();
        for (Map.Entry<String, TradePointEconomySavedData.CargoDefinitionStats> entry : cargoDefinitions.entrySet()) {
            TradePointEconomySavedData.CargoDefinitionStats stats = entry.getValue();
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
            updated.put(entry.getKey(), new TradePointEconomySavedData.CargoDefinitionStats(
                stats.cargoDefinitionId(),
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

    private record ActivityRecovery(double activity, double firstDayActivity, int[] recentDailyTradeCounts) {
    }

    private record InventoryRecovery(Map<String, Double> inputs, Map<String, Double> outputs) {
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
        return 1.0D;
    }

    private static double inputCargoUnitsFor(TradePointEconomySavedData.TradePointState state, String cargoType) {
        if (state == null) {
            return 0.0D;
        }
        return Math.max(0.0D, state.inputsCargoUnits().getOrDefault(CargoType.normalize(cargoType), 0.0D));
    }

    private static double outputCargoUnitsFor(TradePointEconomySavedData.TradePointState state, String cargoType) {
        if (state == null) {
            return 0.0D;
        }
        return Math.max(0.0D, state.outputCargoUnits().getOrDefault(CargoType.normalize(cargoType), 0.0D));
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

    private static String effectiveTradePointId(String tradePointId) {
        return TradePointIds.effective(tradePointId);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private record ProsperityProgress(int level, double experience) {
    }

    public record SupplyEntry(String cargoType, double supply, double maxSupply) {
    }

    public record TradePointSnapshot(
        String displayName,
        int prosperityLevel,
        double prosperityExperience,
        int nextProsperityExperience,
        double activity,
        int recentTradeCount,
        long ticksToNextDay,
        long ticksPerDay,
        int initialListCount,
        int displayCount,
        List<SupplyEntry> supplyEntries,
        List<SupplyEntry> outputCargoUnitsEntries,
        List<String> outputResources,
        List<String> consumedResources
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
                TradePointDefinition.DEFAULT_TICKS_PER_DAY,
                TradePointDefinition.DEFAULT_INITIAL_LIST_COUNT,
                TradePointDefinition.DEFAULT_INITIAL_LIST_COUNT,
                List.of(),
                List.of(),
                List.of(),
                List.of()
            );
        }
    }
}
