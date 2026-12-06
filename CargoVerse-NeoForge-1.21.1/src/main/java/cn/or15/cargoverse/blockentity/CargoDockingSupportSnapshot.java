package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/** Immutable one-to-one visual support assignment for a connected docking group. */
record CargoDockingSupportSnapshot(BlockPos mainConnector, BlockPos mainPassive,
                                   Map<BlockPos, BlockPos> secondaryMatches) {
    CargoDockingSupportSnapshot {
        secondaryMatches = secondaryMatches == null ? Map.of() : Map.copyOf(secondaryMatches);
    }

    static CargoDockingSupportSnapshot mainOnly(BlockPos mainConnector, BlockPos mainPassive) {
        return new CargoDockingSupportSnapshot(mainConnector, mainPassive, Map.of());
    }

    int validConnectorCount() {
        return mainConnector == null || mainPassive == null ? 0 : 1 + this.secondaryMatches.size();
    }

    boolean connectorValid(BlockPos connectorPos) {
        return connectorPos != null && (connectorPos.equals(this.mainConnector)
            || this.secondaryMatches.containsKey(connectorPos));
    }

    Set<BlockPos> secondaryPassivePorts() {
        return Set.copyOf(this.secondaryMatches.values());
    }

    Set<BlockPos> allPassivePorts() {
        Set<BlockPos> ports = new HashSet<>(this.secondaryMatches.values());
        if (this.mainPassive != null) ports.add(this.mainPassive);
        return Set.copyOf(ports);
    }
}
