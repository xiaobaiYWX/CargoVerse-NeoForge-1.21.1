package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Owns atomic reads and mutations of a trade point's shared cargo-unit inventory. */
final class TradePointInventoryService {
    private TradePointInventoryService() {
    }

    static double outputUnits(ServerLevel level, String tradePointId, String cargoType) {
        return TradePointEconomyHelper.recoveredState(level, tradePointId).outputCargoUnits()
            .getOrDefault(CargoType.normalize(cargoType), 0.0D);
    }

    static boolean hasOutputUnits(ServerLevel level, String tradePointId, String cargoType, int requiredUnits) {
        return requiredUnits <= 0 || outputUnits(level, tradePointId, cargoType) >= requiredUnits;
    }

    static boolean consumeOutputUnits(ServerLevel level, String tradePointId, String cargoType, int requiredUnits) {
        return consumeOutputUnits(level, tradePointId,
            Map.of(CargoType.normalize(cargoType), Math.max(0L, requiredUnits)));
    }

    static boolean consumeOutputUnits(ServerLevel level, String tradePointId,
                                      Map<String, Long> requiredUnitsByCargoType) {
        if (requiredUnitsByCargoType == null || requiredUnitsByCargoType.isEmpty()) return true;
        if (!TradePointEconomyHelper.isTradePointActive(level, tradePointId)) return false;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;

        TradePointEconomySavedData.TradePointState state =
            TradePointEconomyHelper.recoveredState(level, tradePointId);
        Map<String, Long> requirements = normalizeRequirements(requiredUnitsByCargoType);
        if (requirements == null) return false;
        if (requirements.isEmpty()) return true;
        for (Map.Entry<String, Long> entry : requirements.entrySet()) {
            if (state.outputCargoUnits().getOrDefault(entry.getKey(), 0.0D) < entry.getValue()) return false;
        }

        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        requirements.forEach((type, units) -> outputs.compute(type, (ignored, current) ->
            Math.max(0.0D, (current == null ? 0.0D : current) - units)));
        data.put(TradePointEconomyHelper.copyStateWithInventories(
            state, state.inputsCargoUnits(), Map.copyOf(outputs)));
        return true;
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
