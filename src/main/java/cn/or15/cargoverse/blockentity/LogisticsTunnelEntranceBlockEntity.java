package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Freestanding storage adapter; adjacent independent linkers supply terminal addresses. */
public final class LogisticsTunnelEntranceBlockEntity extends BlockEntity {
    private boolean refreshPending = true;
    public LogisticsTunnelEntranceBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.LOGISTICS_TUNNEL_ENTRANCE.get(), pos, state); }
    public BlockPos storagePosition() { return worldPosition.relative(getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING).getOpposite()); }
    @Override public void onLoad() { super.onLoad(); refreshPending = true; }
    public void tick() { if (refreshPending) { refreshPending = false; refreshConnection(); } }
    public void refreshConnection() {
        if (!(level instanceof ServerLevel server)) return;
        boolean connected = false;
        for (var direction : Direction.values()) {
            var pos = worldPosition.relative(direction);
            if (PlayerTradeLogisticsEndpoints.loaded(server, pos)
                && level.getBlockEntity(pos) instanceof TunnelLinkerBlockEntity linker
                && linker.supportPosition().equals(worldPosition) && linker.configured()) { connected = true; break; }
        }
        var state = getBlockState();
        if (state.getValue(LogisticsTunnelEntranceBlock.BOUND) != connected)
            server.setBlock(worldPosition, state.setValue(LogisticsTunnelEntranceBlock.BOUND, connected), Block.UPDATE_CLIENTS);
    }
    public void removed() {
        if (level instanceof ServerLevel server) PlayerTradeLogisticsNetwork.get(server).changed(server, worldPosition);
    }
}
