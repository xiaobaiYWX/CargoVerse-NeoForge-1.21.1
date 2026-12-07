package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingPortBlock;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Lifecycle facade for standard docking state, pairing, constraints, frequency and persistence. */
public class CargoDockingPortBlockEntity extends SmartBlockEntity {
    private static final String TEAR_OFF_TICK = "TearOffTick";
    private final CargoDockingConstraintController constraintController;
    private final CargoDockingPairingService pairingService;
    private final CargoDockingStateMachine stateMachine;
    private int frequency;
    private final CargoDockingRestorer restorer;
    private final CargoDockingClientAnimation clientAnimation = new CargoDockingClientAnimation();
    private boolean endpointIndexed;
    private long tearOffTick = Long.MIN_VALUE;

    public CargoDockingPortBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CARGO_DOCKING_PORT.get(), pos, blockState);
        this.constraintController = new CargoDockingConstraintController(this);
        this.pairingService = new CargoDockingPairingService(this, this.constraintController);
        this.stateMachine = new CargoDockingStateMachine(this, this.pairingService);
        this.restorer = new CargoDockingRestorer(this, this.pairingService);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  CargoDockingPortBlockEntity port) {
        if (level instanceof ServerLevel server && !port.endpointIndexed)
            port.endpointIndexed = CargoDockingPortIndex.register(server, port);
        port.tick();
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state,
                                  CargoDockingPortBlockEntity port) {
        port.tick();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel level) {
            this.endpointIndexed = CargoDockingPortIndex.register(level, this);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level instanceof ServerLevel serverLevel) {
            // Sable can still be constructing the plot during block entity registration.
            if (this.restorer.process(serverLevel)) return;
            this.stateMachine.tick(serverLevel);
        } else if (this.level != null && this.level.isClientSide && this.isActiveConnector()
            && this.clientAnimation.tick(this.connectorState())) {
            CargoDockingEffects.lockStarted(this);
        }
    }

    @Override
    public void remove() {
        if (this.level instanceof ServerLevel level) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(this.worldPosition.getX()),
                SectionPos.blockToSectionCoord(this.worldPosition.getZ()));
            // Read the registered instance without creating a block entity during plot loading.
            if (chunk != null
                && chunk.getBlockEntities().get(this.worldPosition) instanceof CargoDockingPortBlockEntity replacement
                && replacement != this && replacement.getBlockState().is(this.getBlockState().getBlock())) {
                this.clearLocalPairingState();
                super.remove();
                return;
            }
        }
        CargoDockingGroupKey removedGroup = CargoDockingConnectorGroupManager.removed(this);
        this.unDock();
        if (this.level != null) CargoDockingPortIndex.unregister(this.level, this.worldPosition);
        if (this.level instanceof ServerLevel serverLevel) {
            CargoDockingConnectorGroupManager.removeIfEmpty(serverLevel, removedGroup);
        }
        super.remove();
    }

    public void handleRedstoneSignal(boolean powered) {
        this.stateMachine.handleRedstoneSignal(powered);
    }

    public boolean hasOtherPort() {
        return this.pairingService.hasOtherPort();
    }

    public CargoDockingPortBlockEntity getOtherPort() {
        return this.pairingService.otherPort();
    }

    public boolean canPairWith(CargoDockingPortBlockEntity other) {
        return this.pairingService.canPairWith(other);
    }

    public void setDock(CargoDockingPortBlockEntity other) {
        this.pairingService.setDock(other);
    }

    public boolean canLockWith(CargoDockingPortBlockEntity other) {
        return this.pairingService.canLockWith(other);
    }

    public boolean canGuideWith(CargoDockingPortBlockEntity other, double maxDistance) {
        return this.pairingService.canGuideWith(other, maxDistance);
    }

    public void unDock() {
        this.pairingService.reset();
    }

    boolean clearLocalPairingState() {
        return this.pairingService.clearLocal();
    }

    void beginSearchLocal() {
        this.stateMachine.beginSearchLocal();
    }

    void disableConnectorLocal() {
        this.stateMachine.disableConnectorLocal();
    }

    void markConnectedLocal() {
        this.stateMachine.markConnectedLocal();
    }

    void clearPhysicalDockLocal() {
        this.pairingService.reset();
    }

    void syncTearOff(long tick) {
        this.tearOffTick = tick;
        this.notifyUpdate();
    }

    void suspendPairingForRestore() {
        CargoDockingEndpointIdentity endpoint = this.pairingService.suspendForRestore();
        if (endpoint != null) this.restorer.begin(endpoint);
    }

    void clearSearchTimer() {
        this.stateMachine.clearSearchTimer();
    }

    boolean isMagnetPowered() {
        return this.stateMachine.isMagnetPowered();
    }

    CargoDockingConstraintController constraintController() {
        return this.constraintController;
    }

    CargoDockingPairingService pairingService() {
        return this.pairingService;
    }

    CargoDockingEndpointIdentity pendingRestoreIdentity() {
        return this.restorer.pendingIdentity();
    }

    public Direction getFacing() {
        BlockState state = this.getBlockState();
        return state.hasProperty(CargoDockingConnectorBlock.FACING)
            ? state.getValue(CargoDockingConnectorBlock.FACING)
            : state.getValue(CargoDockingPortBlock.FACING);
    }

    public float renderedLockAngle(float partialTick) {
        return this.level != null && this.level.isClientSide
            ? this.clientAnimation.angle(partialTick)
            : (float) CargoDockingClientAnimation.targetAngle(this.connectorState());
    }

    public Vec3 getDockingSurfacePosition() {
        return Vec3.atCenterOf(this.worldPosition);
    }

    public int getDockingFrequency() { return this.frequency; }

    public void setDockingFrequency(int frequency) {
        if (this.level == null || this.level.isClientSide || !this.isActiveConnector()
            || !CargoDockingFrequency.isValid(frequency) || this.frequency == frequency) return;
        this.frequency = frequency;
        this.restorer.load(null);
        this.onDockingGroupChanged();
    }

    boolean isActiveConnector() {
        return this.getBlockState().getBlock() instanceof CargoDockingConnectorBlock;
    }

    boolean isPassivePort() {
        return this.getBlockState().getBlock() instanceof CargoDockingPortBlock;
    }

    CargoDockingConnectorBlock.ConnectorState connectorState() {
        BlockState state = this.getBlockState();
        return state.hasProperty(CargoDockingConnectorBlock.CONNECTOR_STATE)
            ? state.getValue(CargoDockingConnectorBlock.CONNECTOR_STATE)
            : CargoDockingConnectorBlock.ConnectorState.OFF;
    }

    void setConnectorState(CargoDockingConnectorBlock.ConnectorState connectorState) {
        if (this.level == null || !this.isActiveConnector()) return;
        BlockState state = this.getBlockState();
        if (state.getValue(CargoDockingConnectorBlock.CONNECTOR_STATE) != connectorState) {
            this.level.setBlock(this.worldPosition,
                state.setValue(CargoDockingConnectorBlock.CONNECTOR_STATE, connectorState),
                Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        CargoDockingPortPersistence.write(tag, this.isActiveConnector(),
            this.stateMachine, this.frequency,
            this.restorer.pendingIdentity() != null ? this.restorer.pendingIdentity()
                : this.pairingService.restoreIdentity());
        if (clientPacket && this.level != null && this.tearOffTick >= this.level.getGameTime() - 4) {
            tag.putLong(TEAR_OFF_TICK, this.tearOffTick);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.frequency = CargoDockingPortPersistence.read(tag, this.isActiveConnector(),
            this.stateMachine, this.restorer);
        if (clientPacket && this.level != null && this.level.isClientSide && tag.contains(TEAR_OFF_TICK)) {
            long tick = tag.getLong(TEAR_OFF_TICK);
            if (tick > this.tearOffTick) {
                this.tearOffTick = tick;
                this.clientAnimation.snapOpen();
                CargoDockingEffects.tornOff(this);
            }
        }
    }

    public SubLevel getLatestSubLevel() {
        return this.level == null ? null : Sable.HELPER.getContaining(this.level, this.worldPosition);
    }

    private void onDockingGroupChanged() {
        CargoDockingConnectorGroupManager.groupChanged(this);
        this.stateMachine.resetRedstonePowered();
        this.setChanged();
        this.notifyUpdate();
    }
}
