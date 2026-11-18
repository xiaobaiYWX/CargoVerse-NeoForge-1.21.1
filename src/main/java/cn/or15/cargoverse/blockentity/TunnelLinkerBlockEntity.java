package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.TunnelLinkerBlock;
import cn.or15.cargoverse.item.TunnelLinkerItem.Target;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only address metadata is persisted; ordinary loot deliberately drops an unconfigured linker. */
public final class TunnelLinkerBlockEntity extends BlockEntity {
    private Target target;
    private boolean refreshPending = true;

    public TunnelLinkerBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.TUNNEL_LINKER.get(), pos, state); }
    public BlockPos supportPosition() { return worldPosition.relative(getBlockState().getValue(TunnelLinkerBlock.FACING).getOpposite()); }
    public boolean targets(BlockPos pos, java.util.UUID id) {
        return target != null && target.pos().equals(pos) && target.id().equals(id)
            && level != null && target.dimension().equals(level.dimension().location().toString());
    }
    public boolean configured() { return target != null && level != null && target.dimension().equals(level.dimension().location().toString()); }
    public LogisticsTunnelEntranceBlockEntity entrance() {
        if (!(level instanceof ServerLevel server) || !PlayerTradeLogisticsEndpoints.loaded(server, supportPosition())) return null;
        return level.getBlockEntity(supportPosition()) instanceof LogisticsTunnelEntranceBlockEntity entrance ? entrance : null;
    }
    public void configure(Target target) { this.target = target; register(); refreshPending = true; setChanged(); }
    private void register() {
        if (level instanceof ServerLevel server) {
            var index = TunnelStorageLinks.get(server);
            if (configured()) index.put(worldPosition, target.pos(), target.id()); else index.remove(worldPosition);
        }
    }
    @Override public void onLoad() { super.onLoad(); register(); refreshPending = true; }
    public void refreshEntrance() {
        // Deferred to the ordinary server tick: chunk load callbacks must never query neighbours.
        if (!refreshPending) return;
        refreshPending = false;
        var entrance = entrance();
        if (entrance != null) entrance.refreshConnection();
    }
    public void unlink() { if (level instanceof ServerLevel server) TunnelStorageLinks.get(server).remove(worldPosition); }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (target != null) {
            var data = new CompoundTag(); data.putString("Dimension", target.dimension()); data.putLong("Pos", target.pos().asLong()); data.putUUID("Id", target.id());
            tag.put("Target", data);
        }
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var data = tag.getCompound("Target");
        target = data.hasUUID("Id") && !data.getString("Dimension").isBlank()
            ? new Target(data.getString("Dimension"), BlockPos.of(data.getLong("Pos")), data.getUUID("Id")) : null;
        refreshPending = true;
    }
}
