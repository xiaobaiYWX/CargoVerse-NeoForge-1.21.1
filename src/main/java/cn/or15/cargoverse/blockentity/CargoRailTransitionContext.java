package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.UUID;

/** Narrow group/index port used when a cargo crosses between rail paths. */
interface CargoRailTransitionContext {
    List<RailGroup> groupsAt(BlockPos node);
    void reindexConnectionPath(RailConnection connection, UUID previousPath);
    void persistConnection(ServerLevel level, RailGroup group, RailConnection connection, Double projectionT);
}
