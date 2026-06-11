package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.block.ShipConnectorBlock;
import cn.or15.vstrade.connector.ConnectorLevelRegistry;
import cn.or15.vstrade.connector.ShipConnectorRegistry;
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

public class ShipConnectorBlockEntity extends BlockEntity {
    private static final long SEARCH_WINDOW_TICKS = 40L;

    private boolean poweredState = false;
    private BlockPos linkedTarget = null;
    private long linkedTargetShipId = -1L;
    private String statusText = "未激活";
    private long searchUntilGameTime = -1L;

    public ShipConnectorBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHIP_CONNECTOR.get(), pos, blockState);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null) {
            ShipConnectorRegistry.add(this.level.dimension(), this.worldPosition);
        }
        resetRuntimeStateFromBlockState();
    }

    public boolean hasLinkedTarget() {
        return linkedTarget != null;
    }

    public BlockPos getLinkedTarget() {
        return linkedTarget;
    }

    public long getLinkedTargetShipId() {
        return linkedTargetShipId;
    }

    public boolean shouldAttemptSearch(long gameTime) {
        return this.poweredState && this.linkedTarget == null && gameTime <= this.searchUntilGameTime;
    }

    public Direction getSourceFacing() {
        if (this.getBlockState().hasProperty(ShipConnectorBlock.FACING)) {
            return this.getBlockState().getValue(ShipConnectorBlock.FACING);
        }
        return Direction.NORTH;
    }

    public void handlePoweredState(boolean powered) {
        this.poweredState = powered;
        if (!powered) {
            syncUnlinked();
            this.searchUntilGameTime = -1L;
            this.statusText = "未激活";
        } else {
            long gameTime = this.level == null ? 0L : this.level.getGameTime();
            this.searchUntilGameTime = gameTime + SEARCH_WINDOW_TICKS;
            if (this.linkedTarget == null) {
                this.statusText = "正在搜索";
            }
        }
        if (this.level != null) {
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
        markUpdated();
    }

    public void serverTick() {
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        boolean blockPowered = this.getBlockState().hasProperty(ShipConnectorBlock.POWERED)
            && this.getBlockState().getValue(ShipConnectorBlock.POWERED);
        if (blockPowered != this.poweredState) {
            handlePoweredState(blockPowered);
            return;
        }
        if (this.poweredState && this.linkedTarget == null && this.level.getGameTime() > this.searchUntilGameTime && !"等待重新激活".equals(this.statusText)) {
            this.statusText = "等待重新激活";
            markUpdated();
        }
    }

    public void syncMatchedTarget(BlockPos targetPos, long targetShipId) {
        BlockPos immutableTarget = targetPos == null ? null : targetPos.immutable();
        boolean changed = !java.util.Objects.equals(this.linkedTarget, immutableTarget)
            || this.linkedTargetShipId != targetShipId
            || !"已锁定".equals(this.statusText);
        this.linkedTarget = immutableTarget;
        this.linkedTargetShipId = targetShipId;
        if (immutableTarget != null) {
            this.searchUntilGameTime = -1L;
        }
        this.statusText = immutableTarget == null ? (this.poweredState ? "正在搜索" : "未激活") : "已锁定";
        if (changed) {
            markUpdated();
        }
    }

    public void syncUnlinked() {
        boolean changed = this.linkedTarget != null || this.linkedTargetShipId != -1L || (!this.poweredState && !"未激活".equals(this.statusText));
        this.linkedTarget = null;
        this.linkedTargetShipId = -1L;
        boolean searching = this.level != null && shouldAttemptSearch(this.level.getGameTime());
        this.statusText = this.poweredState ? (searching ? "正在搜索" : "等待重新激活") : "未激活";
        if (this.level instanceof ServerLevel) {
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
        if (changed) {
            markUpdated();
        }
    }

    private void resetRuntimeStateFromBlockState() {
        this.linkedTarget = null;
        this.linkedTargetShipId = -1L;
        boolean blockPowered = this.getBlockState().hasProperty(ShipConnectorBlock.POWERED)
            && this.getBlockState().getValue(ShipConnectorBlock.POWERED);
        this.poweredState = blockPowered;
        this.searchUntilGameTime = blockPowered && this.level != null ? this.level.getGameTime() + SEARCH_WINDOW_TICKS : -1L;
        this.statusText = blockPowered ? "正在搜索" : "未激活";
        if (this.level instanceof ServerLevel) {
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.linkedTarget = null;
        this.linkedTargetShipId = -1L;
        boolean blockPowered = this.getBlockState().hasProperty(ShipConnectorBlock.POWERED)
            && this.getBlockState().getValue(ShipConnectorBlock.POWERED);
        this.poweredState = blockPowered;
        this.searchUntilGameTime = -1L;
        this.statusText = blockPowered ? "正在搜索" : "未激活";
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
        if (this.level instanceof ServerLevel) {
            ConnectorLevelRegistry.markDirty(this.level.dimension());
        }
        if (this.level != null) {
            ShipConnectorRegistry.remove(this.level.dimension(), this.worldPosition);
        }
        super.setRemoved();
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
}
