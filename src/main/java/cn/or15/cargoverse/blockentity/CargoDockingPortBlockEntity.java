package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingPortBlock;
import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingConnectorTransform;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Quaterniond;

import java.util.List;
import java.util.UUID;

public class CargoDockingPortBlockEntity extends SmartBlockEntity {
    private static final double LOCK_DISTANCE = 0.20D;
    private static final double MAGNET_PAIR_DISTANCE = 5.0D;
    private static final double FACING_DOT_TOLERANCE = -0.96D;
    private static final long PORT_SEARCH_INTERVAL_TICKS = 5L;
    private static final int ALIGNMENT_TICKS = 12;
    private static final int SEARCH_DURATION_TICKS = 100;

    private BlockPos otherPortPos;
    private FixedConstraintHandle constraintHandle;
    private BlockPos magnetTargetPos;
    private boolean magnetPoweredLastTick;
    private DockConstraintSmoother constraintSmoother;
    private int searchTicksRemaining;
    private boolean redstonePowered;
    private ItemStack dockingGroupItemFirst = ItemStack.EMPTY;
    private ItemStack dockingGroupItemSecond = ItemStack.EMPTY;

    public CargoDockingPortBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CARGO_DOCKING_PORT.get(), pos, blockState);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CargoDockingPortBlockEntity port) {
        port.tick();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }

        registerPort(serverLevel, this.worldPosition);

        if (this.isActiveConnector()) {
            CargoDockingConnectorBlock.ConnectorState connectorState = this.getConnectorState();
            CargoDockingConnectorGroupManager.synchronizeLoadedState(this, connectorState);
            connectorState = this.getConnectorState();
            if (connectorState == CargoDockingConnectorBlock.ConnectorState.OFF) {
                if (this.hasOtherPort() || this.magnetTargetPos != null) {
                    this.resetPairingState();
                }
                return;
            }
            if (connectorState == CargoDockingConnectorBlock.ConnectorState.SEARCHING && this.hasOtherPort()) {
                this.setConnectorState(CargoDockingConnectorBlock.ConnectorState.CONNECTED);
            }
            if (connectorState == CargoDockingConnectorBlock.ConnectorState.CONNECTED
                && !CargoDockingConnectorGroupManager.isPhysicalMain(this)) {
                return;
            }
        }

        boolean magnetPowered = this.isMagnetPowered();
        if (magnetPowered != this.magnetPoweredLastTick) {
            this.resetPairingState();
            this.magnetPoweredLastTick = magnetPowered;
        }

        if (!this.isActiveConnector() && !this.hasOtherPort()) {
            return;
        }

        if (!this.isMagnetPowered() && !this.hasPoweredDockPeer()) {
            if (this.otherPortPos != null || this.constraintHandle != null) {
                this.unDock();
            } else {
                this.magnetTargetPos = null;
            }
            return;
        }

        if (this.hasOtherPort()) {
            if (!this.isDockStillValid()) {
                CargoDockingConnectorGroupManager.physicalDockLost(this);
            } else {
                this.smoothDockConstraint(serverLevel);
            }
            this.finishSearchTick();
            return;
        }

        if (this.isMagnetPowered()) {
            if (this.guideCurrentTarget(serverLevel)) {
                this.finishSearchTick();
                return;
            }
            if (Math.floorMod(serverLevel.getGameTime() + this.worldPosition.asLong(), PORT_SEARCH_INTERVAL_TICKS) == 0L) {
                this.searchRegisteredPorts(serverLevel);
                this.guideCurrentTarget(serverLevel);
            }
        }
        this.finishSearchTick();
    }

    void beginSearchLocal() {
        if (!this.isActiveConnector() || this.level == null) {
            return;
        }
        this.searchTicksRemaining = SEARCH_DURATION_TICKS;
        this.setConnectorState(CargoDockingConnectorBlock.ConnectorState.SEARCHING);
        this.setChanged();
    }

    public void handleRedstoneSignal(boolean powered) {
        if (!this.isActiveConnector() || powered == this.redstonePowered) {
            return;
        }
        this.redstonePowered = powered;
        CargoDockingConnectorGroupManager.reportRedstone(this, powered);
        this.setChanged();
    }

    void disableConnectorLocal() {
        this.searchTicksRemaining = 0;
        this.resetPairingState();
        this.setConnectorState(CargoDockingConnectorBlock.ConnectorState.OFF);
        this.setChanged();
    }

    void resetSearchTimerLocal() {
        this.searchTicksRemaining = SEARCH_DURATION_TICKS;
        this.setChanged();
    }

    void markConnectedLocal() {
        this.searchTicksRemaining = 0;
        this.setConnectorState(CargoDockingConnectorBlock.ConnectorState.CONNECTED);
        this.setChanged();
    }

    void clearPhysicalDockLocal() {
        this.resetPairingState();
    }

    @Override
    public void remove() {
        CargoDockingConnectorGroupManager.removed(this);
        this.unDock();
        unregisterPort(this.level, this.worldPosition);
        super.remove();
    }

    public boolean hasOtherPort() {
        return this.otherPortPos != null && this.constraintHandle != null && this.constraintHandle.isValid();
    }

    public CargoDockingPortBlockEntity getOtherPort() {
        if (this.level == null || this.otherPortPos == null) {
            return null;
        }
        BlockEntity blockEntity = this.level.getBlockEntity(this.otherPortPos);
        return blockEntity instanceof CargoDockingPortBlockEntity port ? port : null;
    }

    BlockPos getOtherPortPos() {
        return this.otherPortPos;
    }

    public Direction getFacing() {
        BlockState state = this.getBlockState();
        if (state.hasProperty(CargoDockingConnectorBlock.FACING)) {
            return state.getValue(CargoDockingConnectorBlock.FACING);
        }
        return state.getValue(CargoDockingPortBlock.FACING);
    }

    public Vec3 getDockingSurfacePosition() {
        Direction facing = this.getFacing();
        return Vec3.atCenterOf(this.worldPosition).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5D));
    }

    public boolean canPairWith(CargoDockingPortBlockEntity other) {
        if (other == this || this.level == null || other.level != this.level) {
            return false;
        }
        if (!this.isActiveConnector() || !other.isPassivePort()) {
            return false;
        }
        if (!CargoDockingConnectorGroupManager.canPair(this, other)) {
            return false;
        }
        if (!this.isMagnetPowered()) {
            return false;
        }
        if (this.hasOtherPort() || other.hasOtherPort()) {
            return false;
        }
        SubLevel selfSubLevel = this.getLatestSubLevel();
        SubLevel otherSubLevel = other.getLatestSubLevel();
        if (selfSubLevel == null || otherSubLevel == null || sameSubLevel(selfSubLevel, otherSubLevel)) {
            return false;
        }
        return this.getFacing().getOpposite() == other.getFacing();
    }

    public void setDock(CargoDockingPortBlockEntity other) {
        if (!(this.level instanceof ServerLevel serverLevel) || other == null || other.level != this.level) {
            return;
        }
        if (this.hasOtherPort()) {
            return;
        }

        FixedConstraintHandle handle = this.createDockConstraint(other);
        if (handle == null) {
            return;
        }

        this.constraintHandle = handle;
        this.otherPortPos = other.worldPosition;
        this.constraintSmoother = DockConstraintSmoother.create(serverLevel, this, other);

        other.constraintHandle = handle;
        other.otherPortPos = this.worldPosition;
        other.constraintSmoother = null;

        if (this.getLatestSubLevel() instanceof ServerSubLevel first
            && other.getLatestSubLevel() instanceof ServerSubLevel second) {
            CargoFixedConstraintIndex.register(serverLevel, handle, first, second);
        }

        this.searchTicksRemaining = 0;
        CargoDockingConnectorGroupManager.onPhysicalDock(this, other);

        this.notifyUpdate();
        other.notifyUpdate();
    }

    public boolean canLockWith(CargoDockingPortBlockEntity other) {
        if (!this.canPairWith(other) || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return globalDirectionsOpposed(serverLevel, this, other) && globalTipsCloseEnough(serverLevel, this, other);
    }

    public void unDock() {
        this.resetPairingState();
    }

    private void resetPairingState() {
        boolean changed = this.clearLocalPairingState();
        if (this.level instanceof ServerLevel serverLevel) {
            CargoDockingPortIndex.clearReferencesTo(serverLevel, this);
        }
        if (changed) {
            this.notifyUpdate();
        }
    }

    boolean referencesPort(BlockPos pos) {
        return pos != null && this.otherPortPos != null && this.otherPortPos.equals(pos);
    }

    boolean clearLocalPairingState() {
        boolean changed = this.constraintHandle != null
            || this.otherPortPos != null
            || this.magnetTargetPos != null;
        FixedConstraintHandle handle = this.constraintHandle;
        if (handle != null && this.level instanceof ServerLevel serverLevel) {
            CargoFixedConstraintIndex.unregister(serverLevel, handle);
        }
        if (handle != null && handle.isValid()) {
            handle.remove();
        }
        this.constraintHandle = null;
        this.otherPortPos = null;
        this.magnetTargetPos = null;
        this.constraintSmoother = null;
        return changed;
    }

    private void searchRegisteredPorts(ServerLevel serverLevel) {
        CargoDockingPortBlockEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (CargoDockingPortBlockEntity other : CargoDockingPortIndex.nearby(serverLevel, this, MAGNET_PAIR_DISTANCE)) {
            if (!this.canPairWith(other)) {
                continue;
            }
            if (CargoDockingPortIndex.hasDockBetween(serverLevel, this, other)) {
                continue;
            }
            if (globalDirectionsOpposed(serverLevel, this, other) && globalTipsCloseEnough(serverLevel, this, other)) {
                this.setDock(other);
                return;
            }
            if (this.canGuideWith(other, MAGNET_PAIR_DISTANCE)) {
                double distance = globalTipDistance(serverLevel, this, other);
                if (distance < nearestDistance) {
                    nearest = other;
                    nearestDistance = distance;
                }
            }
        }
        this.magnetTargetPos = nearest == null ? null : nearest.worldPosition;
    }

    private boolean guideCurrentTarget(ServerLevel serverLevel) {
        if (this.magnetTargetPos == null) {
            return false;
        }
        BlockEntity blockEntity = serverLevel.getBlockEntity(this.magnetTargetPos);
        if (!(blockEntity instanceof CargoDockingPortBlockEntity other) || !this.canPairWith(other)) {
            this.magnetTargetPos = null;
            return false;
        }
        if (CargoDockingPortIndex.hasDockBetween(serverLevel, this, other)) {
            this.magnetTargetPos = null;
            return false;
        }
        if (globalDirectionsOpposed(serverLevel, this, other) && globalTipsCloseEnough(serverLevel, this, other)) {
            this.setDock(other);
            this.magnetTargetPos = null;
            return true;
        }
        if (!this.canGuideWith(other, MAGNET_PAIR_DISTANCE)) {
            this.magnetTargetPos = null;
            return false;
        }
        CargoDockingPortPair.guideTogether(serverLevel, this, other);
        return true;
    }

    private FixedConstraintHandle createDockConstraint(CargoDockingPortBlockEntity other) {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return null;
        }

        SubLevel selfSubLevel = this.getLatestSubLevel();
        SubLevel otherSubLevel = other.getLatestSubLevel();
        if (!(selfSubLevel instanceof ServerSubLevel selfServerSubLevel)
            || !(otherSubLevel instanceof ServerSubLevel otherServerSubLevel)
            || sameSubLevel(selfServerSubLevel, otherServerSubLevel)) {
            return null;
        }

        Vector3d selfTip = toVector(this.getDockingSurfacePosition());
        Vector3d otherTip = toVector(other.getDockingSurfacePosition());
        Quaterniond relativeOrientation = new Quaterniond(selfServerSubLevel.logicalPose().orientation()).invert()
            .mul(otherServerSubLevel.logicalPose().orientation());

        PhysicsPipeline pipeline = SubLevelContainer.getContainer(serverLevel).physicsSystem().getPipeline();
        return pipeline.addConstraint(
            selfServerSubLevel,
            otherServerSubLevel,
            new FixedConstraintConfiguration(selfTip, otherTip, relativeOrientation)
        );
    }

    private void smoothDockConstraint(ServerLevel serverLevel) {
        if (!this.isActiveConnector() || this.constraintSmoother == null) {
            return;
        }
        CargoDockingPortBlockEntity other = this.getOtherPort();
        if (other == null) {
            this.constraintSmoother = null;
            return;
        }
        FixedConstraintHandle handle = this.constraintSmoother.step(serverLevel, this, other);
        if (handle == null) {
            this.constraintSmoother = null;
            return;
        }
        FixedConstraintHandle previousHandle = this.constraintHandle;
        if (previousHandle != null) {
            CargoFixedConstraintIndex.unregister(serverLevel, previousHandle);
        }
        if (previousHandle != null && previousHandle.isValid()) {
            previousHandle.remove();
        }
        this.constraintHandle = handle;
        other.constraintHandle = handle;
        if (this.getLatestSubLevel() instanceof ServerSubLevel first
            && other.getLatestSubLevel() instanceof ServerSubLevel second) {
            CargoFixedConstraintIndex.register(serverLevel, handle, first, second);
        }
        if (this.constraintSmoother.isDone()) {
            this.constraintSmoother = null;
            this.notifyUpdate();
            other.notifyUpdate();
        }
    }

    private boolean isDockStillValid() {
        CargoDockingPortBlockEntity other = this.getOtherPort();
        return other != null
            && this.constraintHandle != null
            && this.constraintHandle.isValid()
            && this.getFacing().getOpposite() == other.getFacing()
            && this.hasPoweredConnectorInDock(other);
    }

    private boolean hasPoweredDockPeer() {
        CargoDockingPortBlockEntity other = this.getOtherPort();
        return other != null && other.isMagnetPowered();
    }

    public boolean canGuideWith(CargoDockingPortBlockEntity other, double maxDistance) {
        if (!this.canPairWith(other) || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return globalDirectionsOpposed(serverLevel, this, other)
            && globalTipsWithin(serverLevel, this, other, maxDistance);
    }

    private boolean isMagnetPowered() {
        return this.isActiveConnector() && this.getConnectorState() != CargoDockingConnectorBlock.ConnectorState.OFF;
    }

    private CargoDockingConnectorBlock.ConnectorState getConnectorState() {
        BlockState state = this.getBlockState();
        return state.hasProperty(CargoDockingConnectorBlock.CONNECTOR_STATE)
            ? state.getValue(CargoDockingConnectorBlock.CONNECTOR_STATE)
            : CargoDockingConnectorBlock.ConnectorState.OFF;
    }

    private void setConnectorState(CargoDockingConnectorBlock.ConnectorState connectorState) {
        if (this.level == null || !this.isActiveConnector()) {
            return;
        }
        BlockState state = this.getBlockState();
        if (state.getValue(CargoDockingConnectorBlock.CONNECTOR_STATE) != connectorState) {
            this.level.setBlock(this.worldPosition, state.setValue(CargoDockingConnectorBlock.CONNECTOR_STATE, connectorState), Block.UPDATE_CLIENTS);
        }
    }

    private void finishSearchTick() {
        if (!this.isActiveConnector()
            || this.getConnectorState() != CargoDockingConnectorBlock.ConnectorState.SEARCHING) {
            return;
        }
        if (this.hasOtherPort()) {
            this.searchTicksRemaining = 0;
            this.setConnectorState(CargoDockingConnectorBlock.ConnectorState.CONNECTED);
            return;
        }
        if (this.magnetTargetPos != null) {
            CargoDockingConnectorGroupManager.refreshSearch(this);
        } else if (this.searchTicksRemaining > 0) {
            this.searchTicksRemaining--;
        }
        if (this.searchTicksRemaining <= 0) {
            CargoDockingConnectorGroupManager.searchTimedOut(this);
        }
    }

    String getDockingGroupIdentity() {
        if (this.level == null) return "items:empty:empty";
        return "items:" + this.dockingGroupItemFirst.saveOptional(this.level.registryAccess())
            + ":" + this.dockingGroupItemSecond.saveOptional(this.level.registryAccess());
    }

    public ItemStack getDockingGroupItem(boolean first) {
        return first ? this.dockingGroupItemFirst : this.dockingGroupItemSecond;
    }

    public void setDockingGroupItem(boolean first, ItemStack stack) {
        if (!this.isActiveConnector()) return;
        ItemStack normalized = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        ItemStack current = this.getDockingGroupItem(first);
        if (ItemStack.isSameItemSameComponents(current, normalized)) return;
        CargoDockingConnectorGroupManager.groupChanged(this);
        if (first) this.dockingGroupItemFirst = normalized;
        else this.dockingGroupItemSecond = normalized;
        this.redstonePowered = false;
        this.setChanged();
        this.notifyUpdate();
    }

    public void clearDockingGroupItems() {
        if (this.dockingGroupItemFirst.isEmpty() && this.dockingGroupItemSecond.isEmpty()) return;
        CargoDockingConnectorGroupManager.groupChanged(this);
        this.dockingGroupItemFirst = ItemStack.EMPTY;
        this.dockingGroupItemSecond = ItemStack.EMPTY;
        this.redstonePowered = false;
        this.setChanged();
        this.notifyUpdate();
    }

    public int getDockingGroupSlot(Vec3 hitLocation) {
        if (!this.isActiveConnector() || hitLocation == null) return -1;
        Vec3 upper = this.groupSlotWorldPosition(true);
        Vec3 lower = this.groupSlotWorldPosition(false);
        double upperDistance = hitLocation.distanceToSqr(upper);
        double lowerDistance = hitLocation.distanceToSqr(lower);
        double hitRadiusSquared = 0.145D * 0.145D;
        if (upperDistance <= hitRadiusSquared && upperDistance <= lowerDistance) return 0;
        if (lowerDistance <= hitRadiusSquared) return 1;
        return -1;
    }

    public Vec3 groupSlotWorldPosition(boolean first) {
        return Vec3.atLowerCornerOf(this.worldPosition).add(this.groupSlotLocalPosition(first));
    }

    public Vec3 groupSlotLocalPosition(boolean first) {
        return CargoDockingConnectorTransform.transformPosition(
            this.getFacing(),
            CargoDockingConnectorTransform.canonicalSlotPosition(first)
        );
    }

    boolean isActiveConnectorForGroup() {
        return this.isActiveConnector();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.searchTicksRemaining > 0) {
            tag.putInt("SearchTicksRemaining", this.searchTicksRemaining);
        }
        tag.putBoolean("RedstonePowered", this.redstonePowered);
        if (this.isActiveConnector() && !this.dockingGroupItemFirst.isEmpty())
            tag.put("DockingGroupItemFirst", this.dockingGroupItemFirst.save(registries));
        if (this.isActiveConnector() && !this.dockingGroupItemSecond.isEmpty())
            tag.put("DockingGroupItemSecond", this.dockingGroupItemSecond.save(registries));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.searchTicksRemaining = Math.max(0, Math.min(SEARCH_DURATION_TICKS, tag.getInt("SearchTicksRemaining")));
        this.redstonePowered = tag.getBoolean("RedstonePowered");
        this.dockingGroupItemFirst = this.isActiveConnector()
            ? ItemStack.parseOptional(registries, tag.getCompound("DockingGroupItemFirst")) : ItemStack.EMPTY;
        this.dockingGroupItemSecond = this.isActiveConnector()
            ? ItemStack.parseOptional(registries, tag.getCompound("DockingGroupItemSecond")) : ItemStack.EMPTY;
        if (this.isActiveConnector() && this.dockingGroupItemFirst.isEmpty() && tag.contains("DockingGroupItem")) {
            this.dockingGroupItemFirst = ItemStack.parseOptional(registries, tag.getCompound("DockingGroupItem"));
        }
    }

    private boolean isActiveConnector() {
        return this.getBlockState().getBlock() instanceof CargoDockingConnectorBlock;
    }

    private boolean isPassivePort() {
        return this.getBlockState().getBlock() instanceof CargoDockingPortBlock;
    }

    private boolean hasPoweredConnectorInDock(CargoDockingPortBlockEntity other) {
        return (this.isActiveConnector() && this.isMagnetPowered())
            || (other.isActiveConnector() && other.isMagnetPowered());
    }

    private static void registerPort(Level level, BlockPos pos) {
        CargoDockingPortIndex.register(level, pos);
    }

    private static void unregisterPort(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return;
        }
        CargoDockingPortIndex.unregister(level, pos);
    }

    private static boolean globalTipsCloseEnough(ServerLevel level, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        return globalTipsWithin(level, first, second, LOCK_DISTANCE);
    }

    private static boolean globalTipsWithin(ServerLevel level, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second, double distance) {
        return globalTipDistance(level, first, second) <= distance;
    }

    private static double globalTipDistance(ServerLevel level, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        Vec3 firstTip = Sable.HELPER.projectOutOfSubLevel(level, first.getDockingSurfacePosition());
        Vec3 secondTip = Sable.HELPER.projectOutOfSubLevel(level, second.getDockingSurfacePosition());
        return firstTip.distanceTo(secondTip);
    }

    private static boolean globalDirectionsOpposed(ServerLevel level, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        Vector3d firstDirection = globalDirection(level, first);
        Vector3d secondDirection = globalDirection(level, second);
        return firstDirection.dot(secondDirection) <= FACING_DOT_TOLERANCE;
    }

    private static Vector3d globalDirection(ServerLevel level, CargoDockingPortBlockEntity port) {
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(port.worldPosition));
        Vec3 tip = Sable.HELPER.projectOutOfSubLevel(level, port.getDockingSurfacePosition());
        Vec3 direction = tip.subtract(center);
        if (direction.lengthSqr() < 1.0E-6D) {
            direction = Vec3.atLowerCornerOf(port.getFacing().getNormal());
        }
        return new Vector3d(direction.x, direction.y, direction.z).normalize();
    }

    private static Vector3d globalUp(ServerLevel level, CargoDockingPortBlockEntity port) {
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(port.worldPosition));
        Vec3 up = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(port.worldPosition).add(localUp(port.getFacing())));
        Vec3 direction = up.subtract(center);
        if (direction.lengthSqr() < 1.0E-6D) {
            direction = localUp(port.getFacing());
        }
        return new Vector3d(direction.x, direction.y, direction.z).normalize();
    }

    private static Vec3 localUp(Direction facing) {
        Direction up = facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        return Vec3.atLowerCornerOf(up.getNormal());
    }

    private static Vector3d projectedOntoPlane(Vector3d vector, Vector3d normal) {
        return vector.sub(new Vector3d(normal).mul(vector.dot(normal)));
    }

    private static Quaterniond targetRelativeOrientation(ServerLevel level,
                                                         CargoDockingPortBlockEntity first,
                                                         CargoDockingPortBlockEntity second,
                                                         ServerSubLevel firstServerSubLevel,
                                                         ServerSubLevel secondServerSubLevel) {
        Vector3d firstNormal = globalDirection(level, first);
        Vector3d secondNormal = globalDirection(level, second);
        Vector3d targetNormal = new Vector3d(firstNormal).negate();

        Quaterniond normalDelta = new Quaterniond().rotationTo(secondNormal, targetNormal);
        Vector3d targetUp = projectedOntoPlane(globalUp(level, first), targetNormal);
        Vector3d rotatedSecondUp = normalDelta.transform(globalUp(level, second), new Vector3d());
        rotatedSecondUp = projectedOntoPlane(rotatedSecondUp, targetNormal);
        if (targetUp.lengthSquared() > 1.0E-6D && rotatedSecondUp.lengthSquared() > 1.0E-6D) {
            targetUp.normalize();
            rotatedSecondUp.normalize();
            double angle = Math.acos(Math.max(-1.0D, Math.min(1.0D, rotatedSecondUp.dot(targetUp))));
            Vector3d cross = new Vector3d(rotatedSecondUp).cross(targetUp);
            if (cross.dot(targetNormal) < 0.0D) {
                angle = -angle;
            }
            // The connector is visually equivalent at quarter-turn intervals.
            // Preserve the nearest current roll instead of forcing every dock to
            // the single canonical up-to-up orientation.
            double quarterTurn = Math.PI / 2.0D;
            angle -= Math.rint(angle / quarterTurn) * quarterTurn;
            Quaterniond twist = new Quaterniond().rotateAxis(angle, targetNormal.x, targetNormal.y, targetNormal.z);
            normalDelta = new Quaterniond(twist).mul(normalDelta);
        }

        return new Quaterniond(firstServerSubLevel.logicalPose().orientation()).invert()
            .mul(normalDelta)
            .mul(secondServerSubLevel.logicalPose().orientation());
    }

    private static Vector3d toVector(Vec3 vec) {
        return new Vector3d(vec.x, vec.y, vec.z);
    }

    public SubLevel getLatestSubLevel() {
        if (this.level == null) {
            return null;
        }
        return Sable.HELPER.getContaining(this.level, this.worldPosition);
    }

    static boolean sameSubLevel(SubLevel first, SubLevel second) {
        if (first == second) {
            return true;
        }
        if (first == null || second == null) {
            return false;
        }
        UUID firstId = first.getUniqueId();
        UUID secondId = second.getUniqueId();
        return firstId != null && firstId.equals(secondId);
    }

    private static final class DockConstraintSmoother {
        private final Vector3d initialRelativePosition;
        private final Quaterniond initialRelativeOrientation;
        private final Quaterniond targetRelativeOrientation;
        private int ticksRemaining = ALIGNMENT_TICKS;

        private DockConstraintSmoother(Vector3d initialRelativePosition,
                                       Quaterniond initialRelativeOrientation,
                                       Quaterniond targetRelativeOrientation) {
            this.initialRelativePosition = initialRelativePosition;
            this.initialRelativeOrientation = initialRelativeOrientation;
            this.targetRelativeOrientation = targetRelativeOrientation;
        }

        static DockConstraintSmoother create(ServerLevel level,
                                             CargoDockingPortBlockEntity first,
                                             CargoDockingPortBlockEntity second) {
            SubLevel firstSubLevel = first.getLatestSubLevel();
            SubLevel secondSubLevel = second.getLatestSubLevel();
            if (!(firstSubLevel instanceof ServerSubLevel firstServerSubLevel)
                || !(secondSubLevel instanceof ServerSubLevel secondServerSubLevel)
                || sameSubLevel(firstServerSubLevel, secondServerSubLevel)) {
                return null;
            }

            Vec3 firstTip = Sable.HELPER.projectOutOfSubLevel(level, first.getDockingSurfacePosition());
            Vec3 secondTip = Sable.HELPER.projectOutOfSubLevel(level, second.getDockingSurfacePosition());
            Vector3d initialRelativePosition = new Vector3d(
                firstTip.x - secondTip.x,
                firstTip.y - secondTip.y,
                firstTip.z - secondTip.z
            );
            Quaterniond initialRelativeOrientation = new Quaterniond(firstServerSubLevel.logicalPose().orientation()).invert()
                .mul(secondServerSubLevel.logicalPose().orientation());
            Quaterniond targetRelativeOrientation = targetRelativeOrientation(
                level,
                first,
                second,
                firstServerSubLevel,
                secondServerSubLevel
            );
            return new DockConstraintSmoother(initialRelativePosition, initialRelativeOrientation, targetRelativeOrientation);
        }

        FixedConstraintHandle step(ServerLevel level,
                                   CargoDockingPortBlockEntity first,
                                   CargoDockingPortBlockEntity second) {
            SubLevel firstSubLevel = first.getLatestSubLevel();
            SubLevel secondSubLevel = second.getLatestSubLevel();
            if (!(firstSubLevel instanceof ServerSubLevel firstServerSubLevel)
                || !(secondSubLevel instanceof ServerSubLevel secondServerSubLevel)
                || sameSubLevel(firstServerSubLevel, secondServerSubLevel)) {
                return null;
            }

            double progress = 1.0D - (this.ticksRemaining - 1.0D) / ALIGNMENT_TICKS;
            double rotationProgress = Math.max(0.0D, Math.min(1.0D, progress * 2.0D));
            Vector3d firstTip = toVector(first.getDockingSurfacePosition());
            Vector3d secondTip = toVector(second.getDockingSurfacePosition());
            Vector3d secondAnchor = new Vector3d(secondTip).fma(1.0D - progress, this.initialRelativePosition);
            Quaterniond relativeOrientation = new Quaterniond(this.initialRelativeOrientation)
                .slerp(this.targetRelativeOrientation, rotationProgress);

            PhysicsPipeline pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
            FixedConstraintHandle handle = pipeline.addConstraint(
                firstServerSubLevel,
                secondServerSubLevel,
                new FixedConstraintConfiguration(firstTip, secondAnchor, relativeOrientation)
            );
            this.ticksRemaining--;
            return handle;
        }

        boolean isDone() {
            return this.ticksRemaining <= 0;
        }
    }
}
