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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Lifecycle facade for the docking state, pairing, constraints, inventory, and persistence modules. */
public class CargoDockingPortBlockEntity extends SmartBlockEntity {
    private final CargoDockingConstraintController constraintController;
    private final CargoDockingPairingService pairingService;
    private final CargoDockingStateMachine stateMachine;
    private final CargoDockingGroupInventory groupInventory;
    private final CargoDockingRestorer restorer;

    public CargoDockingPortBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CARGO_DOCKING_PORT.get(), pos, blockState);
        this.constraintController = new CargoDockingConstraintController(this);
        this.pairingService = new CargoDockingPairingService(this, this.constraintController);
        this.stateMachine = new CargoDockingStateMachine(this, this.pairingService);
        this.groupInventory = new CargoDockingGroupInventory(this);
        this.restorer = new CargoDockingRestorer(this, this.pairingService);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  CargoDockingPortBlockEntity port) {
        port.tick();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level instanceof ServerLevel serverLevel) {
            if (this.restorer.process(serverLevel)) return;
            this.stateMachine.tick(serverLevel);
        }
    }

    @Override
    public void remove() {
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

    void resetSearchTimerLocal() {
        this.stateMachine.resetSearchTimerLocal();
    }

    void markConnectedLocal() {
        this.stateMachine.markConnectedLocal();
    }

    void clearPhysicalDockLocal() {
        this.pairingService.reset();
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

    public Vec3 getDockingSurfacePosition() {
        return Vec3.atCenterOf(this.worldPosition)
            .add(Vec3.atLowerCornerOf(this.getFacing().getNormal()).scale(0.5D));
    }

    String getDockingGroupIdentity() {
        return this.groupInventory.identity();
    }

    public ItemStack getDockingGroupItem(boolean first) {
        return this.groupInventory.get(first);
    }

    public void setDockingGroupItem(boolean first, ItemStack stack) {
        if (!this.isActiveConnector() || !this.groupInventory.set(first, stack)) return;
        this.onDockingGroupChanged();
    }

    public void clearDockingGroupItems() {
        if (!this.groupInventory.clear()) return;
        this.onDockingGroupChanged();
    }

    public int getDockingGroupSlot(Vec3 hitLocation) {
        return this.isActiveConnector() ? this.groupInventory.slotAt(hitLocation) : -1;
    }

    public Vec3 groupSlotWorldPosition(boolean first) {
        return this.groupInventory.worldPosition(first);
    }

    public Vec3 groupSlotLocalPosition(boolean first) {
        return this.groupInventory.localPosition(first);
    }

    boolean isActiveConnectorForGroup() {
        return this.isActiveConnector();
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
        CargoDockingPortPersistence.write(tag, registries, this.isActiveConnector(),
            this.stateMachine, this.groupInventory,
            this.restorer.pendingIdentity() != null ? this.restorer.pendingIdentity()
                : this.pairingService.restoreIdentity());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        CargoDockingPortPersistence.read(tag, registries, this.isActiveConnector(),
            this.stateMachine, this.groupInventory, this.restorer);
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
