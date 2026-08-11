package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.RotaryDockingConnectorBlock;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Create kinetic facade for the finite-stroke rotary docking subsystem. */
public final class RotaryDockingConnectorBlockEntity extends KineticBlockEntity
    implements DockingEndpoint {
    private static final String ENGAGEMENT_PROGRESS = "EngagementProgress";
    private final RotaryDockingConstraintController constraints;
    private final RotaryDockingPairingService pairing;
    private final RotaryDockingStateMachine stateMachine;

    public RotaryDockingConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HEAVY_DOCKING_INTERFACE.get(), pos, state);
        this.constraints = new RotaryDockingConstraintController(this);
        this.pairing = new RotaryDockingPairingService(this, this.constraints);
        this.stateMachine = new RotaryDockingStateMachine(this, this.pairing);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level instanceof ServerLevel serverLevel) {
            this.stateMachine.tick(serverLevel, this.getSignedActuationSpeed());
        }
    }

    @Override
    public void remove() {
        if (this.level instanceof ServerLevel serverLevel) this.stateMachine.forceDisconnect(serverLevel);
        super.remove();
    }

    public RotaryDockingState dockingState() {
        return this.stateMachine.state();
    }

    public double engagementProgress() {
        return this.stateMachine.progress();
    }

    public boolean hasPhysicalConnection() {
        return this.pairing.isConnected();
    }

    public void prepareForWrenchRotation() {
        if (this.level instanceof ServerLevel serverLevel) this.pairing.cancelCandidate(serverLevel);
    }

    void onDockingStateChanged(RotaryDockingState state) {
        if (this.level == null) return;
        BlockState blockState = this.getBlockState();
        if (blockState.hasProperty(RotaryDockingConnectorBlock.DOCKING_STATE)) {
            var visual = RotaryDockingConnectorBlock.VisualState.from(state);
            if (blockState.getValue(RotaryDockingConnectorBlock.DOCKING_STATE) != visual) {
                this.level.setBlock(this.worldPosition,
                    blockState.setValue(RotaryDockingConnectorBlock.DOCKING_STATE, visual),
                    Block.UPDATE_CLIENTS);
            }
        }
        this.setChanged();
        this.notifyUpdate();
    }

    void onPassivePortLost(BlockPos passive) {
        if (this.level instanceof ServerLevel serverLevel && this.pairing.isConnectedTo(passive)) {
            this.stateMachine.forceDisconnect(serverLevel);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble(ENGAGEMENT_PROGRESS, this.stateMachine.progress());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.stateMachine.load(tag.getDouble(ENGAGEMENT_PROGRESS));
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
        return RotaryDockingGeometry.bearingPosition(this.interfacePartPos(), this.dockingFacing());
    }

    @Override
    public SubLevel dockingSubLevel() {
        return this.level == null ? null : Sable.HELPER.getContaining(this.level, this.interfacePartPos());
    }

    private float getSignedActuationSpeed() {
        return convertToDirection(this.getSpeed(), this.dockingFacing().getOpposite());
    }

    private BlockPos interfacePartPos() {
        return this.worldPosition.relative(this.dockingFacing());
    }

}
