package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.UUID;

/** Narrow state port owned by the level runtime and used by connection lifecycle logic. */
interface CargoRailConnectionContext {
    Map<BlockPos, RailConnection> connectionsForPath(UUID pathId);
    RailConnection connectionAt(BlockPos interfacePos);
    CargoRailBlockEntity interfaceAt(BlockPos pos);
    RailGroup groupForPath(UUID pathId);
    boolean isGroupPowered(RailGroup group);
    void unindexConnection(RailConnection connection);
    void restoreRailCenterOfMass(RailConnection connection);
    void removeRestore(BlockPos interfacePos);
    void enqueueRestore(BlockPos interfacePos, CargoRailAttachmentSavedData.Attachment attachment, long tick);
    void addCaptureCooldown(BlockPos interfacePos, RailGroupId groupId, long gameTime);
}
