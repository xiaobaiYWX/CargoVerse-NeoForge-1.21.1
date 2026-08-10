package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;

import java.util.LinkedHashMap;
import java.util.Map;

final class TradePointStateSupport {
    private TradePointStateSupport() {
    }

    static String safe(String value) {
        String result = value == null ? "" : value.trim();
        return result.length() <= SavedDataLimits.MAX_STRING_LENGTH
            ? result : result.substring(0, SavedDataLimits.MAX_STRING_LENGTH);
    }

    static long dayIndex(long gameTime, long ticksPerDay) {
        return Math.max(0L, gameTime / Math.max(1L, ticksPerDay));
    }

    static Map<String, Double> immutableCargoUnits(Map<String, Double> source) {
        if (source == null || source.isEmpty()) return Map.of();
        Map<String, Double> result = new LinkedHashMap<>();
        source.forEach((type, units) -> result.put(CargoType.normalize(type),
            Math.max(0.0D, units == null ? 0.0D : units)));
        return Map.copyOf(result);
    }

    static Map<String, Double> initialInputs(TradePointDefinition definition) {
        if (definition == null) return Map.of();
        Map<String, Double> result = new LinkedHashMap<>();
        definition.consumedResources().forEach((type, resource) -> {
            if (resource.inventory().enabled()) {
                result.put(type, (double) Math.min(resource.inventory().initial(), resource.inventory().max()));
            }
        });
        return Map.copyOf(result);
    }

    static Map<String, Double> initialOutputs(TradePointDefinition definition) {
        if (definition == null) return Map.of();
        Map<String, Double> result = new LinkedHashMap<>();
        definition.outputResources().keySet().forEach(type -> result.put(type, 0.0D));
        return Map.copyOf(result);
    }
}
