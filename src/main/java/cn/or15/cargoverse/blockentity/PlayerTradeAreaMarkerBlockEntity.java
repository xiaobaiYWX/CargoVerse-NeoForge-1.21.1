package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlockEntities;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Passive corner of a terminal-owned area; never a logistics endpoint or independent area controller. */
public final class PlayerTradeAreaMarkerBlockEntity extends BlockEntity {
    private UUID areaId;
    private BlockPos terminalPosition;

    public PlayerTradeAreaMarkerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_AREA_MARKER.get(), pos, state);
    }
    public PlayerTradeAreaType areaType() {
        return getBlockState().getBlock() instanceof PlayerTradeAreaMarkerBlock block ? block.areaType() : PlayerTradeAreaType.LOADING;
    }
    public UUID areaId() { return areaId; }
    public BlockPos terminalPosition() { return terminalPosition; }
    public boolean isFormed() { return areaId != null && terminalPosition != null; }
    public PlayerCargoTerminalBlockEntity terminal() {
        if (!isFormed() || level == null || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)
            || level instanceof ServerLevel server && !PlayerTradeLogisticsEndpoints.loaded(server, terminalPosition)) return null;
        return level.getBlockEntity(terminalPosition) instanceof PlayerCargoTerminalBlockEntity terminal
            && areaId.equals(terminal.areaId()) ? terminal : null;
    }
    /** Derived from the main terminal, including the saved core index while that terminal's chunk is unloaded. */
    public UUID tradePointId() {
        var terminal = terminal();
        if (terminal != null) return terminal.tradePointId();
        if (!(level instanceof ServerLevel server)) return null;
        var entry = PlayerTradeAreaSavedData.get(server).entry(areaId);
        return entry == null ? null : entry.coreId();
    }
    public UUID ownerId() {
        if (!(level instanceof ServerLevel server)) return null;
        return PlayerTradePointSavedData.get(server).ownerOf(tradePointId());
    }
    public void form(UUID id, BlockPos terminal) {
        areaId = id; terminalPosition = terminal.immutable(); markUpdated();
    }
    public void clearArea(UUID expected) {
        if (expected != null && !expected.equals(areaId)) return;
        areaId = null; terminalPosition = null; markUpdated();
    }
    public void dissolve() {
        if (level instanceof ServerLevel server && areaId != null) PlayerTradeAreaFormationService.dissolve(server, areaId);
    }
    @Override public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel server) || !isFormed()) return;
        var entry = PlayerTradeAreaSavedData.get(server).entry(areaId);
        if (entry == null || !entry.terminal().equals(terminalPosition)
            || java.util.Arrays.stream(entry.corners()).noneMatch(worldPosition::equals)) { clearArea(areaId); return; }
        // A loaded chunk can still be adding its block entities. The main
        // terminal reconciles live members after loading, not from this callback.
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (isFormed()) { tag.putUUID("AreaId", areaId); tag.putLong("Terminal", terminalPosition.asLong()); }
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        areaId = tag.hasUUID("AreaId") && tag.contains("Terminal") ? tag.getUUID("AreaId") : null;
        terminalPosition = areaId == null ? null : BlockPos.of(tag.getLong("Terminal"));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
}
