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

        long ticksPerDay = Math.max(1L, definition.ticksPerDay());
        long dayProgress = Math.floorMod(level.getGameTime(), ticksPerDay);
        long ticksToNextDay = dayProgress == 0L ? ticksPerDay : ticksPerDay - dayProgress;
        List<TradePointSupplyEntry> inputs = new ArrayList<>();
        state.inputsCargoUnits().forEach((type, stock) -> inputs.add(new TradePointSupplyEntry(type,
            stock, definition.inputCapacity(state.prosperityLevel()))));
        List<TradePointSupplyEntry> outputs = new ArrayList<>();
        state.outputCargoUnits().forEach((type, stock) -> outputs.add(new TradePointSupplyEntry(type,
            stock, definition.outputCapacity(state.prosperityLevel()))));
        return new TradePointSnapshot(definition.displayName(), state.prosperityLevel(),
            state.prosperityExperience(), nextRequirement, state.activity(), state.currentDayTradeValue(),
            ticksToNextDay, ticksPerDay, inputs, outputs,
            List.copyOf(state.outputCargoUnits().keySet()), List.copyOf(state.inputsCargoUnits().keySet()));
    }
}
