package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.FreightElectromagnetBlock;
import cn.or15.cargoverse.block.MagneticBoardBlock;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaterniond;

import java.util.List;

public final class FreightMagnetBlockEntity extends SmartBlockEntity {
    private static final double LOCK_DISTANCE = 0.20D;
    private static final double FACING_DOT_TOLERANCE = -0.96D;
    private static final int SEARCH_TICKS = 100;
    private static final long SEARCH_INTERVAL = 5L;

    private BlockPos targetPos;
    private BlockPos otherPos;
    private FixedConstraintHandle constraint;
    private int searchTicksRemaining;
    private boolean redstonePowered;
    private boolean spatialIndexed;

    public FreightMagnetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FREIGHT_MAGNET.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FreightMagnetBlockEntity magnet) {
        if (level instanceof ServerLevel serverLevel && !magnet.spatialIndexed)
            magnet.spatialIndexed = FreightMagnetIndex.register(serverLevel, magnet);
        magnet.tick();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel)
            this.spatialIndexed = FreightMagnetIndex.register(serverLevel, this);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level instanceof ServerLevel serverLevel)) return;

        if (this.isBoard()) {
            if (this.otherPos != null && (this.constraint == null || !this.constraint.isValid() || this.getOther() == null)) {
                this.clearDock();
            }
            return;
        }
        if (!this.isElectromagnet()) return;

        FreightMagnetGroupController.synchronize(this);

        FreightElectromagnetBlock.MagnetState state = this.getMagnetState();
        if (state == FreightElectromagnetBlock.MagnetState.OFF) {
            if (this.otherPos != null || this.constraint != null) this.clearDock();
            this.setTargetPos(null);
            return;
        }
        if (state == FreightElectromagnetBlock.MagnetState.CONNECTED) {
            if (!this.hasPhysicalConnection() && !FreightMagnetGroupController.hasPhysicalConnection(this)) {
                this.clearDock();
                FreightMagnetGroupController.setState(this, FreightElectromagnetBlock.MagnetState.OFF);
            }
            return;
        }

        FreightMagnetBlockEntity target = this.getTarget();
        if (target != null && this.canPair(target)) {
            this.searchTicksRemaining = SEARCH_TICKS;
            if (FreightMagnetGeometry.globalTipDistance(serverLevel, this, target) <= LOCK_DISTANCE) {
                this.lockTo(target);
                return;
            }
            FreightMagnetGeometry.guideTogether(serverLevel, this, target);
        } else {
            this.setTargetPos(null);
            if (Math.floorMod(serverLevel.getGameTime() + this.worldPosition.asLong(), SEARCH_INTERVAL) == 0L) {
                this.findNearestBoard(serverLevel);
            }
            if (this.targetPos == null) {
                --this.searchTicksRemaining;
            }
            if (FreightMagnetGroupController.searchExpired(this)) {
                FreightMagnetGroupController.setState(this, FreightElectromagnetBlock.MagnetState.OFF);
            }
        }
    }

    public void handleRedstoneSignalChange() {
        FreightMagnetGroupController.handleRedstoneSignalChange(this);
    }

    @Override
    public void remove() {
        if (this.level instanceof ServerLevel serverLevel) {
            FreightMagnetIndex.clearReferencesTo(serverLevel, this.worldPosition);
        }
        this.clearDock();
        FreightMagnetIndex.unregister(this.level, this.worldPosition);
        super.remove();
    }

    private void findNearestBoard(ServerLevel level) {
        FreightMagnetBlockEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (FreightMagnetBlockEntity candidate : FreightMagnetIndex.nearby(level, this, FreightMagnetGeometry.SEARCH_RANGE)) {
            if (!candidate.isBoard() || !this.canPair(candidate)) continue;
            double distance = FreightMagnetGeometry.globalTipDistance(level, this, candidate);
            if (distance <= FreightMagnetGeometry.SEARCH_RANGE && distance < nearestDistance) {
                nearest = candidate;
                nearestDistance = distance;
            }
        }
        this.setTargetPos(nearest == null ? null : nearest.worldPosition);
    }

    private boolean canPair(FreightMagnetBlockEntity other) {
        if (other == null || other == this || !other.isBoard() || other.otherPos != null || this.level != other.level) return false;
        SubLevel first = this.getSubLevel();
        SubLevel second = other.getSubLevel();
        if (first == null || second == null || FreightMagnetGeometry.sameSubLevel(first, second)) return false;
        if (!(this.level instanceof ServerLevel serverLevel)) return false;
        if (FreightMagnetIndex.hasDockBetween(serverLevel, this, other)) return false;
        return FreightMagnetGeometry.globalDirection(serverLevel, this)
            .dot(FreightMagnetGeometry.globalDirection(serverLevel, other)) <= FACING_DOT_TOLERANCE;
    }

    private void lockTo(FreightMagnetBlockEntity other) {
        if (!(this.level instanceof ServerLevel serverLevel)
            || !(this.getSubLevel() instanceof ServerSubLevel first)
            || !(other.getSubLevel() instanceof ServerSubLevel second)) return;
        if (FreightMagnetIndex.hasDockBetween(serverLevel, this, other)) return;

        Quaterniond relativeOrientation = new Quaterniond(first.logicalPose().orientation()).invert()
            .mul(second.logicalPose().orientation());
        PhysicsPipeline pipeline = SubLevelContainer.getContainer(serverLevel).physicsSystem().getPipeline();
        FixedConstraintHandle handle = pipeline.addConstraint(
            first,
            second,
            new FixedConstraintConfiguration(FreightMagnetGeometry.toVector(FreightMagnetGeometry.surfacePosition(this)),
                FreightMagnetGeometry.toVector(FreightMagnetGeometry.surfacePosition(other)), relativeOrientation)
        );
        if (handle == null) return;
        this.constraint = handle;
        this.otherPos = other.worldPosition;
        this.setTargetPos(null);
        other.constraint = handle;
        other.otherPos = this.worldPosition;
        FreightMagnetIndex.recordPair(serverLevel, this, other);
        CargoFixedConstraintIndex.register(serverLevel, handle, first, second);
        FreightMagnetGroupController.setState(this, FreightElectromagnetBlock.MagnetState.CONNECTED);
        this.notifyUpdate();
        other.notifyUpdate();
    }

    void clearReferenceTo(BlockPos pos) {
        if ((this.otherPos != null && this.otherPos.equals(pos)) || (this.targetPos != null && this.targetPos.equals(pos))) {
            this.clearDock();
            if (this.isElectromagnet()) this.setMagnetState(FreightElectromagnetBlock.MagnetState.OFF);
        }
    }

    void clearDock() {
        FixedConstraintHandle old = this.constraint;
        if (old != null && this.level instanceof ServerLevel serverLevel) {
            CargoFixedConstraintIndex.unregister(serverLevel, old);
        }
        if (this.level instanceof ServerLevel serverLevel) {
            FreightMagnetIndex.clearPair(serverLevel, this.worldPosition);
        }
        if (old != null && old.isValid()) old.remove();
        this.constraint = null;
        this.otherPos = null;
        this.setTargetPos(null);
        this.notifyUpdate();
    }

    private void setTargetPos(BlockPos target) {
        this.targetPos = target == null ? null : target.immutable();
        if (this.level instanceof ServerLevel serverLevel) {
            FreightMagnetIndex.setTarget(serverLevel, this.worldPosition, this.targetPos);
        }
    }

    private FreightMagnetBlockEntity getTarget() {
        return this.getAt(this.targetPos);
    }

    private FreightMagnetBlockEntity getOther() {
        return this.getAt(this.otherPos);
    }

    FreightMagnetBlockEntity getConnectedOther() {
        return this.getOther();
    }

    boolean hasPhysicalConnection() {
        return this.otherPos != null && this.constraint != null && this.constraint.isValid();
    }

    private FreightMagnetBlockEntity getAt(BlockPos pos) {
        if (pos == null || this.level == null) return null;
        BlockEntity blockEntity = this.level.getBlockEntity(pos);
        return blockEntity instanceof FreightMagnetBlockEntity magnet ? magnet : null;
    }

    boolean isElectromagnet() {
        return this.getBlockState().getBlock() instanceof FreightElectromagnetBlock;
    }

    boolean isBoard() {
        return this.getBlockState().getBlock() instanceof MagneticBoardBlock;
    }

    FreightElectromagnetBlock.MagnetState getMagnetState() {
        return this.getBlockState().getValue(FreightElectromagnetBlock.MAGNET_STATE);
    }

    void setMagnetState(FreightElectromagnetBlock.MagnetState state) {
        if (this.level == null || !this.isElectromagnet()) return;
        BlockState current = this.getBlockState();
        if (current.getValue(FreightElectromagnetBlock.MAGNET_STATE) != state) {
            this.level.setBlock(this.worldPosition, current.setValue(FreightElectromagnetBlock.MAGNET_STATE, state), 3);
        }
    }

    SubLevel getSubLevel() {
        return this.level == null ? null : Sable.HELPER.getContaining(this.level, this.worldPosition);
    }

    boolean redstonePowered() {
        return this.redstonePowered;
    }

    void setRedstonePowered(boolean powered) {
        this.redstonePowered = powered;
        this.setChanged();
    }

    int searchTicksRemaining() {
        return this.searchTicksRemaining;
    }

    void setSearchTicksRemaining(int ticks) {
        this.searchTicksRemaining = Math.max(0, ticks);
    }

    void resetSearchTicks() {
        this.searchTicksRemaining = SEARCH_TICKS;
    }

    boolean hasTarget() {
        return this.targetPos != null;
    }

    void stopSearching() {
        this.setTargetPos(null);
        this.searchTicksRemaining = 0;
    }
}
