package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Maps recovered server domain state into the client network DTO. */
public final class TradePointSnapshotFactory {
    private TradePointSnapshotFactory() {}

    public static TradePointSnapshot create(ServerLevel level, String tradePointId) {
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(level, tradePointId);
        TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        int nextRequirement = definition.prosperityRequirementForNextLevel(state.prosperityLevel());
        int recentTradeCount = Arrays.stream(state.recentDailyTradeCounts()).sum();
        long ticksPerDay = Math.max(1L, definition.ticksPerDay());
        long dayProgress = Math.floorMod(level.getGameTime(), ticksPerDay);
        long ticksToNextDay = dayProgress == 0L ? ticksPerDay : ticksPerDay - dayProgress;
        List<TradePointSupplyEntry> inputs = new ArrayList<>();
        definition.consumedResources().forEach((type, resource) -> {
            if (resource.inventory().enabled()) inputs.add(new TradePointSupplyEntry(type,
                TradePointInventoryService.inputUnits(state, type), resource.inventory().max()));
        });
        List<TradePointSupplyEntry> outputs = new ArrayList<>();
        definition.outputResources().forEach((type, resource) -> outputs.add(new TradePointSupplyEntry(type,
            TradePointInventoryService.outputUnits(state, type), resource.stockMax())));
        int listCount = definition.listCountForLevel(state.prosperityLevel());
        return new TradePointSnapshot(definition.displayName(), state.prosperityLevel(),
            state.prosperityExperience(), nextRequirement, state.activity(), recentTradeCount,
            ticksToNextDay, ticksPerDay, listCount, listCount, inputs, outputs,
            List.copyOf(definition.outputResources().keySet()), List.copyOf(definition.consumedResources().keySet()));
    }
}
