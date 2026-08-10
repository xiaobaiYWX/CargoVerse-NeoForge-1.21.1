package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** Narrow connection view consumed by rail motion correction. */
interface CargoRailMotionContext {
    List<RailConnection> connectionSnapshot();
    RailGroup findHoldingGroup(ServerLevel level, RailConnection connection);
    CargoRailBlockEntity interfaceAt(BlockPos pos);
}
