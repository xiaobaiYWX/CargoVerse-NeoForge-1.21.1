package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.RotaryDockingConnectorBlock;
import cn.or15.cargoverse.block.HeavyDockingOrientation;
import cn.or15.cargoverse.block.HeavyDockingAssembly;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
/** Create kinetic facade for the finite-stroke rotary docking subsystem. */
public final class RotaryDockingConnectorBlockEntity extends KineticBlockEntity
    implements DockingEndpoint {
    private static final String ENGAGEMENT_PROGRESS = "EngagementProgress";
    private static final String RESTORE_RECORD = "RestoreRecord";
    private final RotaryDockingConstraintController constraints;
    private final RotaryDockingPairingService pairing;
    private final RotaryDockingStateMachine stateMachine;
    private final RotaryDockingRestorer restorer;
    private final RotaryDockingClientAnimation clientAnimation = new RotaryDockingClientAnimation();

    public RotaryDockingConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HEAVY_DOCKING_INTERFACE.get(), pos, state);
        this.constraints = new RotaryDockingConstraintController(this);
        this.pairing = new RotaryDockingPairingService(this, this.constraints);
        this.stateMachine = new RotaryDockingStateMachine(this, this.pairing);
        this.restorer = new RotaryDockingRestorer(this, this.pairing, this.stateMachine);
    }
    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }
    @Override
    public void tick() {
        if (isRemoved()) return;
        if (this.level instanceof ServerLevel serverLevel && !hasController()) {
            // Bulk editors can bypass Block.onRemove and leave the old entity and constraints alive.
            if (serverLevel.getBlockEntity(this.worldPosition) == this) {
                serverLevel.removeBlockEntity(this.worldPosition);
            } else if (!isRemoved()) {
                this.setRemoved();
            }
            return;
        }
        super.tick();
        if (this.level instanceof ServerLevel serverLevel) {
            if (this.restorer.process(serverLevel)) return;
            this.stateMachine.tick(serverLevel, this.getSignedActuationSpeed());
        } else if (this.level != null && this.level.isClientSide) {
            this.clientAnimation.tick(this.getSignedActuationSpeed());
        }
    }
    @Override
    public void remove() {
        this.restorer.load(null);
        if (this.level instanceof ServerLevel serverLevel) this.stateMachine.forceDisconnect(serverLevel);
        super.remove();
    }

    public RotaryDockingState dockingState() {
        return this.stateMachine.state();
    }

    public double engagementProgress() {
        return this.stateMachine.progress();
    }
    public float renderedEngagementProgress(float partialTick) {
        return this.level != null && this.level.isClientSide
            ? this.clientAnimation.value(partialTick)
            : (float) this.stateMachine.progress();
    }
    public boolean hasPhysicalConnection() {
        return hasController() && this.pairing.isConnected();
    }

    public boolean hasController() {
        return this.level != null && !isRemoved()
            && HeavyDockingAssembly.hasController(this.level, this.worldPosition, getBlockState())
            && this.level.getBlockEntity(this.worldPosition) == this;
    }
    boolean hasTemporaryAlignment() {
        return this.level instanceof ServerLevel serverLevel
            && this.constraints.hasTemporary(serverLevel);
    }
    boolean alignmentComplete() {
        return this.level instanceof ServerLevel serverLevel
            && this.constraints.alignmentComplete(serverLevel);
    }

    public void prepareForWrenchRotation() {
        if (this.level instanceof ServerLevel serverLevel) this.pairing.cancelCandidate(serverLevel);
    }

    void onDockingStateChanged(RotaryDockingState state) {
        if (!hasController()) return;
        BlockState blockState = this.getBlockState();
        if (blockState.hasProperty(RotaryDockingConnectorBlock.DOCKING_STATE)) {
            var visual = RotaryDockingConnectorBlock.VisualState.from(state);
            if (blockState.getValue(RotaryDockingConnectorBlock.DOCKING_STATE) != visual) {
                this.level.setBlock(this.worldPosition,
                    blockState.setValue(RotaryDockingConnectorBlock.DOCKING_STATE, visual),
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
        this.setChanged();
        this.notifyUpdate();
    }

    void onPassivePortUnavailable(RotaryDockingEndpointIdentity passive, boolean retryable) {
        if (!(this.level instanceof ServerLevel serverLevel)
            || !this.pairing.isConnectedTo(passive)) return;
        if (!retryable) {
            this.stateMachine.forceDisconnect(serverLevel);
            return;
        }
        RotaryDockingRestoreRecord record = this.pairing.suspendForRestore(serverLevel);
        if (record != null) this.restorer.begin(record);
    }

    void suspendPairingForRestore(ServerLevel level) {
        RotaryDockingRestoreRecord record = this.pairing.suspendForRestore(level);
        if (record != null) this.restorer.begin(record);
    }

    void onPairingIdentityChanged() {
        this.setChanged();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble(ENGAGEMENT_PROGRESS, this.stateMachine.progress());
        RotaryDockingRestoreRecord record = this.restorer.pendingRecord();
        if (record == null) record = this.pairing.restoreRecord();
        if (record != null) tag.put(RESTORE_RECORD, record.toTag());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        RotaryDockingRestoreRecord record = tag.contains(RESTORE_RECORD, Tag.TAG_COMPOUND)
            ? RotaryDockingRestoreRecord.fromTag(tag.getCompound(RESTORE_RECORD)) : null;
        this.restorer.load(record);
        this.stateMachine.load(tag.getDouble(ENGAGEMENT_PROGRESS),
            record == null ? null : record.phase());
        if (clientPacket || this.level != null && this.level.isClientSide) {
            this.clientAnimation.snapTo(this.stateMachine.progress());
        }
    }

    @Override
    public BlockPos dockingBlockPos() {
        return this.interfacePartPos();
    }

    @Override
    public Direction dockingFacing() {
        return this.getBlockState().getValue(RotaryDockingConnectorBlock.FACING);
    }

    @Override
    public Direction bearingAxis() {
        return this.dockingFacing();
    }

    @Override
    public Vec3 dockingSurfacePosition() {
        Direction facing = this.dockingFacing();
        return RotaryDockingGeometry.bearingPosition(
            this.interfacePartPos(), facing, HeavyDockingOrientation.resolvedUp(facing,
                this.getBlockState().getValue(RotaryDockingConnectorBlock.MOUNT_FACE)));
    }

    @Override
    public SubLevel dockingSubLevel() {
        return this.level == null ? null : Sable.HELPER.getContaining(this.level, this.interfacePartPos());
    }

    private float getSignedActuationSpeed() {
        return convertToDirection(this.getSpeed(),
            RotaryDockingConnectorBlock.modelRight(this.getBlockState()).getOpposite());
    }

    private BlockPos interfacePartPos() {
        return this.worldPosition.relative(
            RotaryDockingConnectorBlock.modelRight(this.getBlockState()));
    }

}
