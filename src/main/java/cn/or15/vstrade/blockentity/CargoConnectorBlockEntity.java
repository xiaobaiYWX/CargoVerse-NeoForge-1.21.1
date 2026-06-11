package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.block.AbstractConnectorBlock;
import cn.or15.vstrade.connector.CargoConnectorRegistry;
import cn.or15.vstrade.connector.ConnectorLevelRegistry;
import cn.or15.vstrade.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CargoConnectorBlockEntity extends BlockEntity {
    private boolean poweredState = false;
    private BlockPos linkedSource = null;
    private long linkedSourceShipId = -1L;

    public CargoConnectorBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CARGO_CONNECTOR.get(), pos, blockState);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null) {
            CargoConnectorRegistry.add(this.level.dimension(), this.worldPosition);
        }
        resetRuntimeStateFromBlockState();
    }

    public BlockPos getLinkedSource() {
        return this.linkedSource;
    }

    public long getLinkedSourceShipId() {
        return this.linkedSourceShipId;
    }

    public Direction getTargetFacing() {
        if (this.getBlockState().hasProperty(AbstractConnectorBlock.FACING)) {
            return this.getBlockState().getValue(AbstractConnectorBlock.FACING);
        }
        return Direction.NORTH;
    }

    public void handlePoweredState(boolean powered) {
        this.poweredState = powered;
        if (!powered) {
            syncUnlinked();
        } else {
            markUpdated();
        }
        if (this.level != null) {
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
    }

    public void syncLinkedSource(BlockPos sourcePos, long shipId) {
        BlockPos immutableSource = sourcePos == null ? null : sourcePos.immutable();
        boolean changed = !java.util.Objects.equals(this.linkedSource, immutableSource) || this.linkedSourceShipId != shipId;
        this.linkedSource = immutableSource;
        this.linkedSourceShipId = immutableSource == null ? -1L : shipId;
        if (changed) {
            markUpdated();
        }
    }

    public void syncUnlinked() {
        boolean changed = this.linkedSource != null || this.linkedSourceShipId != -1L;
        this.linkedSource = null;
        this.linkedSourceShipId = -1L;
        if (this.level instanceof ServerLevel) {
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
        if (changed) {
            markUpdated();
        }
    }

    public void serverTick() {
        boolean blockPowered = this.getBlockState().hasProperty(cn.or15.vstrade.block.CargoConnectorBlock.POWERED)
            && this.getBlockState().getValue(cn.or15.vstrade.block.CargoConnectorBlock.POWERED);
        if (blockPowered != this.poweredState) {
            handlePoweredState(blockPowered);
        }
    }

    private void resetRuntimeStateFromBlockState() {
        this.linkedSource = null;
        this.linkedSourceShipId = -1L;
        boolean blockPowered = this.getBlockState().hasProperty(cn.or15.vstrade.block.CargoConnectorBlock.POWERED)
            && this.getBlockState().getValue(cn.or15.vstrade.block.CargoConnectorBlock.POWERED);
        this.poweredState = blockPowered;
        if (this.level != null) {
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
        setChanged();
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.linkedSource = null;
        this.linkedSourceShipId = -1L;
        boolean blockPowered = this.getBlockState().hasProperty(cn.or15.vstrade.block.CargoConnectorBlock.POWERED)
            && this.getBlockState().getValue(cn.or15.vstrade.block.CargoConnectorBlock.POWERED);
        this.poweredState = blockPowered;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        load(tag);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setRemoved() {
        if (this.level != null) {
            CargoConnectorRegistry.remove(this.level.dimension(), this.worldPosition);
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
        super.setRemoved();
    }
}
