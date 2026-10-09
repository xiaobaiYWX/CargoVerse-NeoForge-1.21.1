package cn.or15.cargoverse.network.dto;

import java.util.List;

/** Immutable client-facing state of one trade point. */
public record TradePointSnapshot(
    String displayName, int prosperityLevel, double prosperityExperience, int nextProsperityExperience,
    double activity, double currentDayTradeValue, long ticksToNextDay, long ticksPerDay,
    List<TradePointSupplyEntry> outputCargoUnitsEntries, List<String> outputResources,
    List<String> acquisitionGoods
) {
    public TradePointSnapshot {
        displayName = displayName == null ? "" : displayName;
        outputCargoUnitsEntries = outputCargoUnitsEntries == null ? List.of() : List.copyOf(outputCargoUnitsEntries);
        outputResources = outputResources == null ? List.of() : List.copyOf(outputResources);
        acquisitionGoods = acquisitionGoods == null ? List.of() : List.copyOf(acquisitionGoods);
    }

    public static TradePointSnapshot empty(String displayName, int prosperityLevel, double activity) {
        return new TradePointSnapshot(displayName == null ? "" : displayName, Math.max(0, prosperityLevel),
            0.0D, Integer.MAX_VALUE, Math.max(0.0D, activity), 0, 0L, 24_000L,
            List.of(), List.of(), List.of());
    }
}
