package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Owns atomic reads and mutations of a trade point's shared cargo-unit inventory. */
public final class TradePointInventoryService {
    private TradePointInventoryService() {
    }

    public static double outputUnits(ServerLevel level, String tradePointId, String cargoGood) {
        return TradePointDayProcessor.recoveredState(level, tradePointId).outputCargoUnits()
            .getOrDefault(CargoGood.normalize(cargoGood), 0.0D);
    }

    public static double inputUnits(ServerLevel level, String tradePointId, String cargoGood) {
        return inputUnits(TradePointDayProcessor.recoveredState(level, tradePointId), cargoGood);
    }

    static double inputUnits(TradePointState state, String cargoGood) {
        if (state == null) return 0.0D;
        return Math.max(0.0D,
            state.inputsCargoUnits().getOrDefault(CargoGood.normalize(cargoGood), 0.0D));
    }

    static double outputUnits(TradePointState state, String cargoGood) {
        if (state == null) return 0.0D;
        return Math.max(0.0D,
            state.outputCargoUnits().getOrDefault(CargoGood.normalize(cargoGood), 0.0D));
    }

    public static boolean hasOutputUnits(ServerLevel level, String tradePointId, String cargoGood, int requiredUnits) {
        return requiredUnits <= 0 || outputUnits(level, tradePointId, cargoGood) >= requiredUnits;
    }

    public static boolean consumeOutputUnits(ServerLevel level, String tradePointId, String cargoGood, int requiredUnits) {
        return consumeOutputUnits(level, tradePointId,
            Map.of(CargoGood.normalize(cargoGood), Math.max(0L, requiredUnits)));
    }

    public static boolean consumeOutputUnits(ServerLevel level, String tradePointId,
                                      Map<String, Long> requiredUnitsByCargoGood) {
        if (requiredUnitsByCargoGood == null || requiredUnitsByCargoGood.isEmpty()) return true;
        if (!TradePointRegistrationService.isActive(level, tradePointId)) return false;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;

        TradePointState state =
            TradePointDayProcessor.recoveredState(level, tradePointId);
        Map<String, Long> requirements = normalizeRequirements(requiredUnitsByCargoGood);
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

    /** Compensating action for a transaction that consumed stock but failed before committing. */
    public static void restoreOutputUnits(ServerLevel level, String tradePointId, String cargoGood, int units) {
        if (level == null || units <= 0 || !TradePointRegistrationService.isActive(level, tradePointId)) return;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, tradePointId);
        String type = CargoGood.normalize(cargoGood);

        TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        if (!state.outputCargoUnits().containsKey(type)) return;
        double maximum = definition.outputCapacity(state.prosperityLevel());
        outputs.put(type, Math.min(maximum, outputs.getOrDefault(type, 0.0D) + units));
        data.put(copyStateWithInventories(state, state.inputsCargoUnits(), Map.copyOf(outputs)));
    }

    /** Production uses frozen bindings, never tags or freshly drawn recipes. */
    static Recovery recover(TradePointState state, TradePointDefinition definition, double productionScale,
                            cn.or15.cargoverse.cargo.data.CargoDataSet goods) {
        Map<String,Double> inputs = new LinkedHashMap<>(state.inputsCargoUnits());
        Map<String,Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        // Slot order is production priority. Drawn but unslotted lines stay disabled.
        for (var line : state.productionLayout().activeLines()) {
            if (goods.good(line.output().cargoGood()).isEmpty()
                || line.inputs().stream().anyMatch(input -> goods.good(input.cargoGood()).isEmpty())) continue;
            String output = line.output().cargoGood().toString();
            double current = outputs.getOrDefault(output,0D);
            double room = Math.max(0,definition.outputCapacity(state.prosperityLevel())-current);
            double scale = Math.min(Math.max(0,productionScale),room/line.output().amount());
            for (var entry : line.inputAmounts().entrySet())
                scale = Math.min(scale,inputs.getOrDefault(entry.getKey().toString(),0D)/entry.getValue());
            if (!(scale > 0)) continue;
            for (var entry : line.inputAmounts().entrySet()) {
                String id = entry.getKey().toString();
                inputs.put(id,Math.max(0,inputs.get(id)-entry.getValue()*scale));
            }
            outputs.put(output,Math.min(definition.outputCapacity(state.prosperityLevel()),current+line.output().amount()*scale));
        }
        return new Recovery(Map.copyOf(inputs),Map.copyOf(outputs));
    }
    static TradePointState copyStateWithInventories(TradePointState state,Map<String,Double> inputs,Map<String,Double> outputs) {
        return state.withInventories(inputs,outputs);
    }
    record Recovery(Map<String,Double> inputs,Map<String,Double> outputs) {}
    private static Map<String, Long> normalizeRequirements(Map<String, Long> source) {
        Map<String, Long> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : source.entrySet()) {
            long units = entry.getValue() == null ? 0L : Math.max(0L, entry.getValue());
            if (units == 0L) continue;
            String type = CargoGood.normalize(entry.getKey());
            try {
                normalized.put(type, Math.addExact(normalized.getOrDefault(type, 0L), units));
            } catch (ArithmeticException ignored) {
                return null;
            }
        }
        return normalized;
    }
}
