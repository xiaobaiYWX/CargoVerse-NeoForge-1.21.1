package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Owns atomic reads and mutations of a trade point's shared cargo-unit inventory. */
public final class TradePointInventoryService {
    private TradePointInventoryService() {
    }

    public static double outputUnits(ServerLevel level, String tradePointId, String cargoType) {
        return TradePointDayProcessor.recoveredState(level, tradePointId).outputCargoUnits()
            .getOrDefault(CargoType.normalize(cargoType), 0.0D);
    }

    static double inputUnits(TradePointEconomySavedData.TradePointState state, String cargoType) {
        if (state == null) return 0.0D;
        return Math.max(0.0D,
            state.inputsCargoUnits().getOrDefault(CargoType.normalize(cargoType), 0.0D));
    }

    static double outputUnits(TradePointEconomySavedData.TradePointState state, String cargoType) {
        if (state == null) return 0.0D;
        return Math.max(0.0D,
            state.outputCargoUnits().getOrDefault(CargoType.normalize(cargoType), 0.0D));
    }

    public static boolean hasOutputUnits(ServerLevel level, String tradePointId, String cargoType, int requiredUnits) {
        return requiredUnits <= 0 || outputUnits(level, tradePointId, cargoType) >= requiredUnits;
    }

    public static boolean consumeOutputUnits(ServerLevel level, String tradePointId, String cargoType, int requiredUnits) {
        return consumeOutputUnits(level, tradePointId,
            Map.of(CargoType.normalize(cargoType), Math.max(0L, requiredUnits)));
    }

    public static boolean consumeOutputUnits(ServerLevel level, String tradePointId,
                                      Map<String, Long> requiredUnitsByCargoType) {
        if (requiredUnitsByCargoType == null || requiredUnitsByCargoType.isEmpty()) return true;
        if (!TradePointEconomyHelper.isTradePointActive(level, tradePointId)) return false;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;

        TradePointEconomySavedData.TradePointState state =
            TradePointDayProcessor.recoveredState(level, tradePointId);
        Map<String, Long> requirements = normalizeRequirements(requiredUnitsByCargoType);
        if (requirements == null) return false;
        if (requirements.isEmpty()) return true;
        for (Map.Entry<String, Long> entry : requirements.entrySet()) {
            if (state.outputCargoUnits().getOrDefault(entry.getKey(), 0.0D) < entry.getValue()) return false;
        }

        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        requirements.forEach((type, units) -> outputs.compute(type, (ignored, current) ->
            Math.max(0.0D, (current == null ? 0.0D : current) - units)));
        data.put(copyStateWithInventories(
            state, state.inputsCargoUnits(), Map.copyOf(outputs)));
        return true;
    }

    /**
     * Recovers all elapsed inventory in one bounded pass. Output types are processed in
     * definition order, so competing recipes consume shared inputs deterministically.
     * Natural production is capped before recipe production and arithmetic is saturated.
     */
    static Recovery recover(Map<String, Double> currentInputs,
                            Map<String, Double> currentOutputs,
                            TradePointDefinition definition,
                            long elapsedDays,
                            double activity,
                            int prosperityLevel) {
        Map<String, Double> inputs = new LinkedHashMap<>(currentInputs);
        Map<String, Double> outputs = new LinkedHashMap<>(currentOutputs);
        definition.outputResources().keySet().forEach(type -> outputs.putIfAbsent(type, 0.0D));
        if (elapsedDays <= 0L) return new Recovery(Map.copyOf(inputs), Map.copyOf(outputs));

        double multiplier = definition.restockQuantityMin()
            + (definition.restockQuantityMax() - definition.restockQuantityMin()) * clamp01(activity);
        for (Map.Entry<String, TradePointDefinition.ResourceDefinition> entry : definition.outputResources().entrySet()) {
            String outputType = entry.getKey();
            TradePointDefinition.ResourceDefinition resource = entry.getValue();
            if (prosperityLevel < resource.requiredProsperity()) continue;

            double stockMax = Math.max(0.0D, resource.stockMax());
            double current = Math.min(stockMax, Math.max(0.0D, outputs.getOrDefault(outputType, 0.0D)));
            long naturalPerDay = positiveFloor(resource.naturalCargoUnitsIncrease() * multiplier);
            current = Math.min(stockMax, current + Math.min(stockMax - current,
                saturatedMultiplyAsDouble(naturalPerDay, elapsedDays)));

            TradePointDefinition.Production production = resource.production();
            long producedPerBatch = positiveFloor(production.outputCargoUnits() * multiplier);
            if (production.enabled() && producedPerBatch > 0L && current < stockMax) {
                // A recipe may run at most once per elapsed trade day.  Input
                // inventory and output capacity can only reduce that budget;
                // they must never turn a long offline period into unbounded
                // production in a single recovery pass.
                long batches = elapsedDays;
                for (Map.Entry<String, Integer> input : production.inputs().entrySet()) {
                    TradePointDefinition.ResourceDefinition consumed = definition.inputResource(input.getKey());
                    if (consumed == null || !consumed.inventory().enabled()) {
                        batches = 0L;
                        break;
                    }
                    long required = Math.max(1, input.getValue());
                    batches = Math.min(batches,
                        positiveFloor(inputs.getOrDefault(input.getKey(), 0.0D) / required));
                }
                long usefulBatches = ceilDiv(stockMax - current, producedPerBatch);
                batches = Math.min(batches, usefulBatches);
                if (batches > 0L) {
                    for (Map.Entry<String, Integer> input : production.inputs().entrySet()) {
                        double used = saturatedMultiplyAsDouble(batches, Math.max(1, input.getValue()));
                        inputs.put(input.getKey(), Math.max(0.0D,
                            inputs.getOrDefault(input.getKey(), 0.0D) - used));
                    }
                    current = Math.min(stockMax, current + saturatedMultiplyAsDouble(batches, producedPerBatch));
                }
            }
            outputs.put(outputType, current);
        }
        return new Recovery(Map.copyOf(inputs), Map.copyOf(outputs));
    }

    static TradePointEconomySavedData.TradePointState copyStateWithInventories(
        TradePointEconomySavedData.TradePointState state,
        Map<String, Double> inputs,
        Map<String, Double> outputs
    ) {
        return new TradePointEconomySavedData.TradePointState(
            state.tradePointId(), state.prosperityLevel(), state.prosperityExperience(), state.activity(),
            state.totalTradeValue(), state.totalCargoBought(), state.totalCargoSold(), state.lastTradeGameTime(),
            state.inactiveDays(), state.pendingTradeValue(), state.pendingTradeCount(), state.pendingCargoBought(),
            state.pendingCargoSold(), state.lastProcessedDay(), state.recentDailyTradeCounts(), inputs, outputs,
            state.cargoTypeEconomy()
        );
    }

    private static long positiveFloor(double value) {
        if (!(value > 0.0D)) return 0L;
        return value >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) Math.floor(value);
    }

    private static long ceilDiv(double value, long divisor) {
        if (!(value > 0.0D) || divisor <= 0L) return 0L;
        double result = Math.ceil(value / divisor);
        return result >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) result;
    }

    private static double saturatedMultiplyAsDouble(long left, long right) {
        if (left <= 0L || right <= 0L) return 0.0D;
        if (left > Long.MAX_VALUE / right) return Long.MAX_VALUE;
        return (double) (left * right);
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    record Recovery(Map<String, Double> inputs, Map<String, Double> outputs) {
    }

    private static Map<String, Long> normalizeRequirements(Map<String, Long> source) {
        Map<String, Long> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : source.entrySet()) {
            long units = entry.getValue() == null ? 0L : Math.max(0L, entry.getValue());
            if (units == 0L) continue;
            String type = CargoType.normalize(entry.getKey());
            try {
                normalized.put(type, Math.addExact(normalized.getOrDefault(type, 0L), units));
            } catch (ArithmeticException ignored) {
                return null;
            }
        }
        return normalized;
    }
}
