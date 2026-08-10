package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.UUID;

/** Narrow topology and connection port consumed by the group controller. */
interface CargoRailGroupContext {
    CargoRailTopologyRuntime.Update pollTopology(ServerLevel level);
    void pruneInvalidRails();
    boolean hasRail(BlockPos pos);
    CargoRailBlockEntity railAt(BlockPos pos);
    Map<BlockPos, RailConnection> connectionMapSnapshot();
    Map<BlockPos, RailConnection> connectionsForPath(UUID pathId);
    RailGroup findHoldingGroup(ServerLevel level, RailConnection connection);
    void release(ServerLevel level, BlockPos interfacePos, long gameTime,
                 RailGroupId groupId, boolean removePersistent);
}
