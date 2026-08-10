package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.FreightElectromagnetBlock;
import cn.or15.cargoverse.block.MagneticBoardBlock;
import cn.or15.cargoverse.block.SixWayFacingBlock;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class FreightMagnetBlockEntity extends SmartBlockEntity {
    private static final double SEARCH_RANGE = 5.0D;
    private static final double LOCK_DISTANCE = 0.20D;
    private static final double MAGNET_LOCK_CLEARANCE = 1.5D / 16.0D;
    private static final double FACING_DOT_TOLERANCE = -0.96D;
    private static final int SEARCH_TICKS = 100;
    private static final long SEARCH_INTERVAL = 5L;
    private static final double MIN_GUIDE_VELOCITY = 0.12D;
    private static final double MAX_GUIDE_VELOCITY = 0.56D;

    private BlockPos targetPos;
    private BlockPos otherPos;
    private FixedConstraintHandle constraint;
    private int searchTicksRemaining;
    private boolean redstonePowered;

    public FreightMagnetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FREIGHT_MAGNET.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FreightMagnetBlockEntity magnet) {
        magnet.tick();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        FreightMagnetIndex.register(serverLevel, this.worldPosition);

        if (this.isBoard()) {
            if (this.otherPos != null && (this.constraint == null || !this.constraint.isValid() || this.getOther() == null)) {
                this.clearDock();
            }
            return;
        }
        if (!this.isElectromagnet()) return;

        this.synchronizeAdjacentGroup();

        FreightElectromagnetBlock.MagnetState state = this.getMagnetState();
        if (state == FreightElectromagnetBlock.MagnetState.OFF) {
            if (this.otherPos != null || this.constraint != null) this.clearDock();
            this.setTargetPos(null);
            return;
        }
        if (state == FreightElectromagnetBlock.MagnetState.CONNECTED) {
            if (!this.hasPhysicalConnection() && !this.groupHasPhysicalConnection()) {
                this.clearDock();
                this.setGroupMagnetState(FreightElectromagnetBlock.MagnetState.OFF);
            }
            return;
        }

        FreightMagnetBlockEntity target = this.getTarget();
        if (target != null && this.canPair(target)) {
            this.searchTicksRemaining = SEARCH_TICKS;
            if (globalTipDistance(serverLevel, this, target) <= LOCK_DISTANCE) {
                this.lockTo(target);
                return;
            }
            guideTogether(serverLevel, this, target);
        } else {
            this.setTargetPos(null);
            if (Math.floorMod(serverLevel.getGameTime() + this.worldPosition.asLong(), SEARCH_INTERVAL) == 0L) {
                this.findNearestBoard(serverLevel);
            }
            if (this.targetPos == null) {
                --this.searchTicksRemaining;
            }
            if (this.groupSearchExpired()) {
                this.setGroupMagnetState(FreightElectromagnetBlock.MagnetState.OFF);
            }
        }
    }

    public void handleRedstoneSignalChange() {
        if (!this.isElectromagnet() || this.level == null) return;
        List<FreightMagnetBlockEntity> group = this.getAdjacentMagnetGroup();
        boolean groupPowered = group.stream().anyMatch(magnet -> this.level.hasNeighborSignal(magnet.worldPosition));
        boolean wasPowered = group.stream().anyMatch(magnet -> magnet.redstonePowered);
        for (FreightMagnetBlockEntity magnet : group) {
            magnet.redstonePowered = groupPowered;
            magnet.setChanged();
        }
        if (!groupPowered || wasPowered) {
            return;
        }
        if (group.stream().anyMatch(FreightMagnetBlockEntity::hasPhysicalConnection)
            || group.stream().anyMatch(magnet -> magnet.getMagnetState() == FreightElectromagnetBlock.MagnetState.CONNECTED)) {
            this.clearGroupDock(group);
            this.setGroupMagnetState(group, FreightElectromagnetBlock.MagnetState.OFF);
        } else {
            this.clearGroupDock(group);
            for (FreightMagnetBlockEntity magnet : group) {
                magnet.searchTicksRemaining = SEARCH_TICKS;
            }
            this.setGroupMagnetState(group, FreightElectromagnetBlock.MagnetState.SEARCHING);
        }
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
        for (FreightMagnetBlockEntity candidate : FreightMagnetIndex.nearby(level, this, SEARCH_RANGE)) {
            if (!candidate.isBoard() || !this.canPair(candidate)) continue;
            double distance = globalTipDistance(level, this, candidate);
            if (distance <= SEARCH_RANGE && distance < nearestDistance) {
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
        if (first == null || second == null || sameSubLevel(first, second)) return false;
        if (!(this.level instanceof ServerLevel serverLevel)) return false;
        if (FreightMagnetIndex.hasDockBetween(serverLevel, this, other)) return false;
        return globalDirection(serverLevel, this).dot(globalDirection(serverLevel, other)) <= FACING_DOT_TOLERANCE;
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
            new FixedConstraintConfiguration(toVector(this.getSurfacePosition()), toVector(other.getSurfacePosition()), relativeOrientation)
        );
        if (handle == null) return;
        this.constraint = handle;
        this.otherPos = other.worldPosition;
        this.setTargetPos(null);
        other.constraint = handle;
        other.otherPos = this.worldPosition;
        FreightMagnetIndex.recordPair(serverLevel, this, other);
        CargoFixedConstraintIndex.register(serverLevel, handle, first, second);
        this.setGroupMagnetState(FreightElectromagnetBlock.MagnetState.CONNECTED);
        this.notifyUpdate();
        other.notifyUpdate();
    }

    void clearReferenceTo(BlockPos pos) {
        if ((this.otherPos != null && this.otherPos.equals(pos)) || (this.targetPos != null && this.targetPos.equals(pos))) {
            this.clearDock();
            if (this.isElectromagnet()) this.setMagnetState(FreightElectromagnetBlock.MagnetState.OFF);
        }
    }

    private void clearDock() {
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

    private boolean isElectromagnet() {
        return this.getBlockState().getBlock() instanceof FreightElectromagnetBlock;
    }

    private boolean isBoard() {
        return this.getBlockState().getBlock() instanceof MagneticBoardBlock;
    }

    private Direction getFacing() {
        return this.getBlockState().getValue(SixWayFacingBlock.FACING);
    }

    private FreightElectromagnetBlock.MagnetState getMagnetState() {
        return this.getBlockState().getValue(FreightElectromagnetBlock.MAGNET_STATE);
    }

    private void setMagnetState(FreightElectromagnetBlock.MagnetState state) {
        if (this.level == null || !this.isElectromagnet()) return;
        BlockState current = this.getBlockState();
        if (current.getValue(FreightElectromagnetBlock.MAGNET_STATE) != state) {
            this.level.setBlock(this.worldPosition, current.setValue(FreightElectromagnetBlock.MAGNET_STATE, state), 3);
        }
    }

    private void setGroupMagnetState(FreightElectromagnetBlock.MagnetState state) {
        this.setGroupMagnetState(this.getAdjacentMagnetGroup(), state);
    }

    private void setGroupMagnetState(List<FreightMagnetBlockEntity> group,
                                     FreightElectromagnetBlock.MagnetState state) {
        for (FreightMagnetBlockEntity magnet : group) {
            magnet.setMagnetState(state);
            if (state != FreightElectromagnetBlock.MagnetState.SEARCHING) {
                magnet.setTargetPos(null);
                magnet.searchTicksRemaining = 0;
            }
        }
    }

    private void clearGroupDock(List<FreightMagnetBlockEntity> group) {
        for (FreightMagnetBlockEntity magnet : group) {
            magnet.clearDock();
        }
    }

    private boolean groupHasPhysicalConnection() {
        return this.getAdjacentMagnetGroup().stream().anyMatch(FreightMagnetBlockEntity::hasPhysicalConnection);
    }

    private boolean groupSearchExpired() {
        for (FreightMagnetBlockEntity magnet : this.getAdjacentMagnetGroup()) {
            if (magnet.targetPos != null || magnet.searchTicksRemaining > 0) return false;
        }
        return true;
    }

    private void synchronizeAdjacentGroup() {
        List<FreightMagnetBlockEntity> group = this.getAdjacentMagnetGroup();
        if (group.size() <= 1) return;
        if (group.stream().anyMatch(FreightMagnetBlockEntity::hasPhysicalConnection)) {
            this.setGroupMagnetState(group, FreightElectromagnetBlock.MagnetState.CONNECTED);
            return;
        }

        int sharedSearchTicks = group.stream()
            .filter(magnet -> magnet.getMagnetState() == FreightElectromagnetBlock.MagnetState.SEARCHING)
            .mapToInt(magnet -> magnet.searchTicksRemaining)
            .max()
            .orElse(0);
        if (sharedSearchTicks > 0) {
            for (FreightMagnetBlockEntity magnet : group) {
                if (magnet.getMagnetState() != FreightElectromagnetBlock.MagnetState.SEARCHING) {
                    magnet.searchTicksRemaining = sharedSearchTicks;
                    magnet.setMagnetState(FreightElectromagnetBlock.MagnetState.SEARCHING);
                }
            }
            return;
        }

        if (group.stream().anyMatch(magnet -> magnet.getMagnetState() == FreightElectromagnetBlock.MagnetState.CONNECTED)) {
            this.setGroupMagnetState(group, FreightElectromagnetBlock.MagnetState.OFF);
        }
    }

    private List<FreightMagnetBlockEntity> getAdjacentMagnetGroup() {
        if (this.level == null || !this.isElectromagnet()) return List.of(this);
        List<FreightMagnetBlockEntity> result = new ArrayList<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        open.add(this.worldPosition);
        visited.add(this.worldPosition);
        while (!open.isEmpty()) {
            BlockPos pos = open.removeFirst();
            BlockEntity blockEntity = this.level.getBlockEntity(pos);
            if (!(blockEntity instanceof FreightMagnetBlockEntity magnet) || !magnet.isElectromagnet()) continue;
            result.add(magnet);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (visited.add(next)) open.addLast(next);
            }
        }
        return result;
    }

    private Vec3 getSurfacePosition() {
        if (this.isBoard() && this.level != null) {
            AABB bounds = this.getBlockState()
                .getCollisionShape(this.level, this.worldPosition)
                .bounds();
            return new Vec3(
                this.worldPosition.getX() + (bounds.minX + bounds.maxX) * 0.5D,
                this.worldPosition.getY() + (bounds.minY + bounds.maxY) * 0.5D,
                this.worldPosition.getZ() + (bounds.minZ + bounds.maxZ) * 0.5D
            );
        }
        return Vec3.atCenterOf(this.worldPosition)
            .add(Vec3.atLowerCornerOf(this.getFacing().getNormal()).scale(0.5D + MAGNET_LOCK_CLEARANCE));
    }

    private Vec3 getFacingReferencePosition() {
        return Vec3.atCenterOf(this.worldPosition)
            .add(Vec3.atLowerCornerOf(this.getFacing().getNormal()).scale(0.5D));
    }

    SubLevel getSubLevel() {
        return this.level == null ? null : Sable.HELPER.getContaining(this.level, this.worldPosition);
    }

    static boolean sameSubLevel(SubLevel first, SubLevel second) {
        if (first == null || second == null) return false;
        if (first == second) return true;
        UUID firstId = first.getUniqueId();
        UUID secondId = second.getUniqueId();
        return firstId != null && firstId.equals(secondId);
    }

    private static double globalTipDistance(ServerLevel level, FreightMagnetBlockEntity first, FreightMagnetBlockEntity second) {
        return Sable.HELPER.projectOutOfSubLevel(level, first.getSurfacePosition())
            .distanceTo(Sable.HELPER.projectOutOfSubLevel(level, second.getSurfacePosition()));
    }

    private static Vector3d globalDirection(ServerLevel level, FreightMagnetBlockEntity magnet) {
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(magnet.worldPosition));
        Vec3 tip = Sable.HELPER.projectOutOfSubLevel(level, magnet.getFacingReferencePosition());
        Vec3 direction = tip.subtract(center);
        return new Vector3d(direction.x, direction.y, direction.z).normalize();
    }

    private static boolean guideTogether(ServerLevel level, FreightMagnetBlockEntity first, FreightMagnetBlockEntity second) {
        if (!(first.getSubLevel() instanceof ServerSubLevel firstLevel)
            || !(second.getSubLevel() instanceof ServerSubLevel secondLevel)) return false;
        Vec3 firstTip = Sable.HELPER.projectOutOfSubLevel(level, first.getSurfacePosition());
        Vec3 secondTip = Sable.HELPER.projectOutOfSubLevel(level, second.getSurfacePosition());
        Vec3 delta = secondTip.subtract(firstTip);
        double distance = delta.length();
        if (distance < 1.0E-4D || distance > SEARCH_RANGE) return false;
        Vec3 direction = delta.scale(1.0D / distance);
        double proximity = 1.0D - Math.min(1.0D, distance / SEARCH_RANGE);
        double strength = MIN_GUIDE_VELOCITY + (MAX_GUIDE_VELOCITY - MIN_GUIDE_VELOCITY) * proximity;
        Vector3d velocity = new Vector3d(direction.x, direction.y, direction.z).mul(strength);
        Vector3d zero = new Vector3d();
        RigidBodyHandle.of(firstLevel).addLinearAndAngularVelocity(velocity, zero);
        RigidBodyHandle.of(secondLevel).addLinearAndAngularVelocity(new Vector3d(velocity).negate(), zero);
        return true;
    }

    private static Vector3d toVector(Vec3 vec) {
        return new Vector3d(vec.x, vec.y, vec.z);
    }

}
