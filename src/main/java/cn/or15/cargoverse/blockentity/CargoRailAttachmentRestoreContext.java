package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Narrow runtime port required by persistent rail attachment restoration. */
interface CargoRailAttachmentRestoreContext {
    RailConnection connectionAt(BlockPos interfacePos);
    RailConnection connectionForCargo(UUID cargoId);
    RailGroup groupForPath(UUID pathId);
    CargoRailBlockEntity interfaceAt(BlockPos pos);
    boolean isGroupPowered(RailGroup group);
    void indexRestoredConnection(RailConnection connection);
    void persist(ServerLevel level, RailGroup group, RailConnection connection, Double projectionT);
}
