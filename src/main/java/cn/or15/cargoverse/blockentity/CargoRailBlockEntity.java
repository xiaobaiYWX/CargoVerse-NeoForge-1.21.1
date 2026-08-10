package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Loaded endpoint used by the server-side rail group index. */
public final class CargoRailBlockEntity extends BlockEntity {
    /** Standard nodes are two-ended. Branching is reserved for a future switch node. */
    public static final int MAX_ADJACENT_PATHS = 2;
    private final Map<UUID, CargoRailPathSavedData.Path> paths = new LinkedHashMap<>();

    public CargoRailBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.CARGO_RAIL.get(), pos, state); }
    public static void serverTick(Level level, BlockPos pos, BlockState state, CargoRailBlockEntity be) {
        if (level instanceof ServerLevel serverLevel) CargoRailManager.tick(serverLevel, be);
    }
    @Override public void onLoad() { super.onLoad(); if (level instanceof ServerLevel sl) CargoRailManager.register(sl, this); }

    public void setPath(CargoRailPathSavedData.Path path) {
        if (path == null) return;
        if (!path.startNode().equals(worldPosition) && !path.endNode().equals(worldPosition)) return;
        if (!paths.containsKey(path.id()) && paths.size() >= MAX_ADJACENT_PATHS) return;
        if (path.equals(paths.get(path.id()))) return;
        paths.put(path.id(), path);
        setChanged();
        if (level instanceof ServerLevel sl) CargoRailManager.pathChanged(sl, worldPosition);
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void removePath(UUID pathId) {
        if (pathId == null || paths.remove(pathId) == null) return;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public boolean hasPath() { return !paths.isEmpty(); }
    public boolean canAcceptPath() { return paths.size() < MAX_ADJACENT_PATHS; }
    public List<CargoRailPathSavedData.Path> paths() { return List.copyOf(paths.values()); }
    public void clearPaths() {
        if (level instanceof ServerLevel serverLevel) {
            CargoRailManager.clearNodePaths(serverLevel, worldPosition);
        }
    }

    void synchronizePaths(List<CargoRailPathSavedData.Path> authoritativePaths) {
        Map<UUID, CargoRailPathSavedData.Path> replacement = new LinkedHashMap<>();
        for (CargoRailPathSavedData.Path path : authoritativePaths) {
            if (replacement.size() >= MAX_ADJACENT_PATHS) break;
            if (path.startNode().equals(worldPosition) || path.endNode().equals(worldPosition)) {
                replacement.put(path.id(), path);
            }
        }
        if (paths.equals(replacement)) return;
        paths.clear();
        paths.putAll(replacement);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }


    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (CargoRailPathSavedData.Path path : paths.values()) {
            if (list.size() >= MAX_ADJACENT_PATHS) break;
            list.add(path.toTag());
        }
        tag.put("RailPaths", list);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        paths.clear();
        ListTag list = tag.getList("RailPaths", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), MAX_ADJACENT_PATHS); i++) {
            CargoRailPathSavedData.Path path = CargoRailPathSavedData.Path.fromTag(list.getCompound(i));
            if (path != null && (path.startNode().equals(worldPosition) || path.endNode().equals(worldPosition))) {
                paths.put(path.id(), path);
            }
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    public static void permanentlyRemove(Level level, BlockPos pos, boolean rail) { if (level instanceof ServerLevel sl) CargoRailManager.permanentlyRemove(sl,pos,rail); }
    @Override public void setRemoved() { if (level instanceof ServerLevel sl) CargoRailManager.unregister(sl,this); super.setRemoved(); }
}
