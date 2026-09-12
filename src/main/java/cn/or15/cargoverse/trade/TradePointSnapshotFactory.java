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
        TradePointDefinition definition = TradePointDefinitionResolver
            .resolveBound(level, tradePointId).orElse(null);
        if (definition == null) return TradePointSnapshot.empty("", 0, 0.0D);
        TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        int nextRequirement = definition.prosperityRequirementForNextLevel(state.prosperityLevel());

        long ticksPerDay = Math.max(1L, definition.ticksPerDay());
        long dayProgress = Math.floorMod(level.getGameTime(), ticksPerDay);
        long ticksToNextDay = dayProgress == 0L ? ticksPerDay : ticksPerDay - dayProgress;
        List<TradePointSupplyEntry> inputs = new ArrayList<>();
        state.resourceCatalog().acquisitions().stream().filter(e -> e.createInventory())
            .forEach(e -> inputs.add(new TradePointSupplyEntry(e.cargoGood().toString(),
                state.inputsCargoUnits().getOrDefault(e.cargoGood().toString(), 0D), e.capacityPerGood())));
        List<TradePointSupplyEntry> outputs = new ArrayList<>();
        state.resourceCatalog().sales().stream().filter(e -> e.createInventory())
            .forEach(e -> outputs.add(new TradePointSupplyEntry(e.cargoGood().toString(),
                state.outputCargoUnits().getOrDefault(e.cargoGood().toString(), 0D), e.capacityPerGood())));
        return new TradePointSnapshot(definition.displayName(), state.prosperityLevel(),
            state.prosperityExperience(), nextRequirement, state.activity(), state.currentDayTradeValue(),
            ticksToNextDay, ticksPerDay, inputs, outputs,
            List.copyOf(state.resourceCatalog().saleGoods()), List.copyOf(state.resourceCatalog().acquisitionGoods()));
    }
}
