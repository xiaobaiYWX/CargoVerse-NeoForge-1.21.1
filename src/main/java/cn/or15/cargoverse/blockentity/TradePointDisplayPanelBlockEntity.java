package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.TradePointDisplayPanelBlock;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointScreenSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class TradePointDisplayPanelBlockEntity extends BlockEntity implements TradePointInstanceBindingTarget {
    private TradePointScreenSize size;
    private String instanceId = "";
    private String pendingStructureInstanceId = "";

    public TradePointDisplayPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public TradePointScreenSize size() { return size; }

    public void stageGeneratedBinding(String id) {
        pendingStructureInstanceId = TradePointIds.normalize(id);
    }

    public String generatedInstanceId() {
        return pendingStructureInstanceId;
    }

    public void finishAssembly(TradePointScreenSize size, String generatedInstanceId) {
        if (this.size == size && pendingStructureInstanceId.isBlank() && generatedInstanceId.isBlank()) return;
        this.size = size;
        pendingStructureInstanceId = "";
        if (!generatedInstanceId.isBlank()) instanceId = generatedInstanceId;
        changed();
    }

    @Override public void bindTradePointInstance(String id) {
        String normalized = TradePointIds.normalize(id);
        if (instanceId.equals(normalized)) return;
        instanceId = normalized;
        changed();
    }

    @Override public String boundTradePointInstanceId() {
        return instanceId;
    }

    public void detachManualBinding(ServerLevel level) {
        if (instanceId.isBlank()) return;
        var registration = TradePointEconomySavedData.get(level).registrationFor(instanceId);
        if (registration != null && level.dimension().location().toString().equals(registration.dimensionId())
            && level.isLoaded(registration.pos())
            && level.getBlockEntity(registration.pos()) instanceof TradePointInformationCabinetBlockEntity cabinet) {
            cabinet.removeManuallyBoundTerminal(worldPosition);
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!getBlockState().getValue(TradePointDisplayPanelBlock.CONTROLLER) && level instanceof ServerLevel server) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TradePointDisplayPanelBlockEntity panel) {
        if (!(level instanceof ServerLevel server) || Math.floorMod(level.getGameTime() + pos.asLong(), 20) != 0) return;
        var block = (TradePointDisplayPanelBlock) state.getBlock();
        var facing = state.getValue(TradePointDisplayPanelBlock.FACING);
        if (panel.size != null && !panel.size.isLoaded(level, pos, facing)) return;
        if (panel.size == null || !panel.size.isIntact(server, pos, facing, block)) {
            TradePointDisplayPanelBlock.dismantle(server, pos, state);
            server.scheduleTick(pos, block, 1);
            return;
        }
        if (panel.refreshDisplay(server)) panel.sendUpdate(server);
    }

    protected boolean refreshDisplay(ServerLevel level) {
        return false;
    }

    private void changed() {
        setChanged();
        if (level instanceof ServerLevel server) {
            refreshDisplay(server);
            sendUpdate(server);
        }
    }

    private void sendUpdate(ServerLevel level) {
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeSize(tag);
        if (!instanceId.isBlank()) tag.putString("TradePointInstance", instanceId);
        if (!pendingStructureInstanceId.isBlank()) tag.putString("PendingStructureInstance", pendingStructureInstanceId);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var block = (TradePointDisplayPanelBlock) getBlockState().getBlock();
        size = block.sizeOf(tag.getInt("Width"), tag.getInt("Height"));
        instanceId = TradePointIds.normalize(tag.getString("TradePointInstance"));
        pendingStructureInstanceId = TradePointIds.normalize(tag.getString("PendingStructureInstance"));
    }

    private void writeSize(CompoundTag tag) {
        if (size == null) return;
        tag.putInt("Width", size.width());
        tag.putInt("Height", size.height());
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeSize(tag);
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
