package cn.or15.cargoverse.network.dto;

import java.util.List;

/** Immutable client-facing state of one trade point. */
public record TradePointSnapshot(
    String displayName, int prosperityLevel, double prosperityExperience, int nextProsperityExperience,
    double activity, int recentTradeCount, long ticksToNextDay, long ticksPerDay,
    int initialListCount, int displayCount, List<TradePointSupplyEntry> supplyEntries,
    List<TradePointSupplyEntry> outputCargoUnitsEntries, List<String> outputResources,
    List<String> consumedResources
) {
    public TradePointSnapshot {
        displayName = displayName == null ? "" : displayName;
        supplyEntries = supplyEntries == null ? List.of() : List.copyOf(supplyEntries);
        outputCargoUnitsEntries = outputCargoUnitsEntries == null ? List.of() : List.copyOf(outputCargoUnitsEntries);
        outputResources = outputResources == null ? List.of() : List.copyOf(outputResources);
        consumedResources = consumedResources == null ? List.of() : List.copyOf(consumedResources);
    }

    public static TradePointSnapshot empty(String displayName, int prosperityLevel, double activity) {
        return new TradePointSnapshot(displayName == null ? "" : displayName, Math.max(0, prosperityLevel),
            0.0D, Integer.MAX_VALUE, Math.max(0.0D, activity), 0, 0L, 24_000L,
            5, 5, List.of(), List.of(), List.of(), List.of());
    }
}
