package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.block.CargoDockingPortBlock;
import cn.or15.vstrade.registry.ModBlockEntities;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.fixed.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.fixed.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.redstone_magnet.MagnetBehaviour;
import dev.simulated_team.simulated.content.blocks.redstone_magnet.MagnetMap;
import dev.simulated_team.simulated.content.blocks.redstone_magnet.SimMagnet;
import dev.simulated_team.simulated.util.SimMovementContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionfc;
import org.joml.Vector3d;

import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public class CargoDockingPortBlockEntity extends SmartBlockEntity implements SimMagnet, BlockEntitySubLevelActor {
    public static final MagnetMap<CargoDockingPortBlockEntity> MAGNET_CONTROLLER = new MagnetMap<>();

    private static final double LOCK_DISTANCE = 0.20D;
    private static final double MAGNET_PAIR_DISTANCE = 5.0D;
    private static final double FACING_DOT_TOLERANCE = -0.96D;
    private static final double MAGNETIC_STRENGTH = 8.0D;
    private static final Map<Level, Long> LAST_MAGNET_TICK = new WeakHashMap<>();
    private static final Map<Level, Long> LAST_MAGNET_SERVER_FORCE_TICK = new WeakHashMap<>();
    private static final Map<Level, PhysicsTickStamp> LAST_MAGNET_PHYSICS_TICK = new WeakHashMap<>();
    private static final Map<Level, Set<BlockPos>> KNOWN_PORTS = new WeakHashMap<>();

    public boolean powered;
    private BlockPos otherPortPos;
    private UUID otherPortSubLevelId;
    private FixedConstraintHandle constraintHandle;

    public CargoDockingPortBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CARGO_DOCKING_PORT.get(), pos, blockState);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CargoDockingPortBlockEntity port) {
        port.tick();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new MagnetBehaviour(this, MAGNET_CONTROLLER));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }

        this.updateSignal();
        registerPort(serverLevel, this.worldPosition);
        tickMagnetPairsOnce(serverLevel);

        if (!this.powered && !this.hasPoweredDockPeer()) {
            this.unDock();
            return;
        }

        if (this.hasOtherPort()) {
            if (!this.isDockStillValid()) {
                this.unDock();
            }
            return;
        }

        if (this.powered) {
            this.searchForPairs();
            if (!this.hasOtherPort()) {
                this.searchRegisteredPorts(serverLevel);
            }
            tickMagnetForcesOnce(serverLevel, 1.0D / 20.0D);
        }
    }

    @Override
    public void remove() {
        this.unDock();
        unregisterPort(this.level, this.worldPosition);
        super.remove();
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle rigidBodyHandle, double delta) {
        Level level = subLevel.getLevel();
        SubLevelPhysicsSystem physicsSystem = SubLevelPhysicsSystem.get(level);
        double partialTick = physicsSystem == null ? Double.NaN : physicsSystem.getPartialPhysicsTick();
        PhysicsTickStamp stamp = new PhysicsTickStamp(level.getGameTime(), partialTick);
        PhysicsTickStamp lastStamp = LAST_MAGNET_PHYSICS_TICK.get(level);
        if (stamp.equals(lastStamp)) {
            return;
        }

        LAST_MAGNET_PHYSICS_TICK.put(level, stamp);
        MAGNET_CONTROLLER.physicsTick(delta, level);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.otherPortPos != null) {
            tag.put("OtherPort", NbtUtils.writeBlockPos(this.otherPortPos));
        }
        if (this.otherPortSubLevelId != null) {
            tag.putUUID("OtherPortSubLevel", this.otherPortSubLevelId);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.otherPortPos = tag.contains("OtherPort") ? NbtUtils.readBlockPos(tag, "OtherPort").orElse(null) : null;
        this.otherPortSubLevelId = tag.hasUUID("OtherPortSubLevel") ? tag.getUUID("OtherPortSubLevel") : null;
        this.constraintHandle = null;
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

    public Direction getFacing() {
        return this.getBlockState().getValue(CargoDockingPortBlock.FACING);
    }

    public Vec3 getTipPosition() {
        return this.getDockingSurfacePosition();
    }

    public Vec3 getDockingSurfacePosition() {
        Direction facing = this.getFacing();
        return Vec3.atCenterOf(this.worldPosition).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5D));
    }

    public boolean canPairWith(CargoDockingPortBlockEntity other) {
        if (other == this || this.level == null || other.level != this.level) {
            return false;
        }
        if (!this.isMagnetPowered() && !other.isMagnetPowered()) {
            return false;
        }
        if (this.hasOtherPort() || other.hasOtherPort()) {
            return false;
        }
        SubLevel selfSubLevel = this.getLatestSubLevel();
        SubLevel otherSubLevel = other.getLatestSubLevel();
        if (selfSubLevel == null || otherSubLevel == null || selfSubLevel == otherSubLevel) {
            return false;
        }
        return this.getFacing().getOpposite() == other.getFacing();
    }

    public void setDock(CargoDockingPortBlockEntity other) {
        if (this.level == null || other == null || other.level != this.level) {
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
        SubLevel otherSubLevel = other.getLatestSubLevel();
        this.otherPortSubLevelId = otherSubLevel == null ? null : otherSubLevel.getUniqueId();

        other.constraintHandle = handle;
        other.otherPortPos = this.worldPosition;
        SubLevel selfSubLevel = this.getLatestSubLevel();
        other.otherPortSubLevelId = selfSubLevel == null ? null : selfSubLevel.getUniqueId();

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
        FixedConstraintHandle handle = this.constraintHandle;
        if (handle != null && handle.isValid()) {
            handle.remove();
        }
        this.constraintHandle = null;

        BlockPos targetPos = this.otherPortPos;
        this.otherPortPos = null;
        this.otherPortSubLevelId = null;

        CargoDockingPortBlockEntity other = this.level != null && targetPos != null
            ? this.level.getBlockEntity(targetPos) instanceof CargoDockingPortBlockEntity port ? port : null
            : null;
        if (other != null && other.otherPortPos != null && other.otherPortPos.equals(this.worldPosition)) {
            other.constraintHandle = null;
            other.otherPortPos = null;
            other.otherPortSubLevelId = null;
            other.notifyUpdate();
        }

        this.notifyUpdate();
    }

    private void searchForPairs() {
        if (this.level == null) {
            return;
        }

        SimMovementContext context = SimMovementContext.getMovementContext(this.level, Vec3.atCenterOf(this.worldPosition));
        for (SimMovementContext nearby : MAGNET_CONTROLLER.findNearby(context)) {
            BlockPos candidatePos = nearby.localBlockPos();
            if (candidatePos.equals(this.worldPosition)) {
                continue;
            }
            if (!(this.level.getBlockEntity(candidatePos) instanceof CargoDockingPortBlockEntity other)) {
                continue;
            }
            if (this.canPairWith(other)) {
                if (this.canLockWith(other)) {
                    this.setDock(other);
                    return;
                }
                if (this.canGuideWith(other, MAGNET_PAIR_DISTANCE)) {
                    MAGNET_CONTROLLER.tryAddPair(this.level, this.worldPosition, candidatePos, CargoDockingPortPair::new);
                }
            }
        }
    }

    private void searchRegisteredPorts(ServerLevel serverLevel) {
        Set<BlockPos> ports = KNOWN_PORTS.computeIfAbsent(serverLevel, ignored -> new HashSet<>());
        Iterator<BlockPos> iterator = ports.iterator();
        while (iterator.hasNext()) {
            BlockPos candidatePos = iterator.next();
            if (candidatePos.equals(this.worldPosition)) {
                continue;
            }

            BlockEntity blockEntity = serverLevel.getBlockEntity(candidatePos);
            if (!(blockEntity instanceof CargoDockingPortBlockEntity other)) {
                iterator.remove();
                continue;
            }

            other.updateSignal();
            if (!this.canPairWith(other)) {
                continue;
            }
            if (globalDirectionsOpposed(serverLevel, this, other) && globalTipsCloseEnough(serverLevel, this, other)) {
                this.setDock(other);
                return;
            }
            if (this.canGuideWith(other, MAGNET_PAIR_DISTANCE)) {
                CargoDockingPortPair.guideTogether(serverLevel, this, other);
            }
        }
    }

    private FixedConstraintHandle createDockConstraint(CargoDockingPortBlockEntity other) {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return null;
        }

        SubLevel selfSubLevel = this.getLatestSubLevel();
        SubLevel otherSubLevel = other.getLatestSubLevel();
        if (!(selfSubLevel instanceof ServerSubLevel selfServerSubLevel)
            || !(otherSubLevel instanceof ServerSubLevel otherServerSubLevel)
            || selfServerSubLevel == otherServerSubLevel) {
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

    private boolean isDockStillValid() {
        CargoDockingPortBlockEntity other = this.getOtherPort();
        return other != null
            && this.constraintHandle != null
            && this.constraintHandle.isValid()
            && this.getFacing().getOpposite() == other.getFacing()
            && (this.powered || other.powered);
    }

    private boolean hasPoweredDockPeer() {
        CargoDockingPortBlockEntity other = this.getOtherPort();
        return other != null && other.isPoweredByState();
    }

    private void updateSignal() {
        boolean poweredBySignal = this.level != null && this.level.hasNeighborSignal(this.worldPosition);
        BlockState state = this.getBlockState();
        boolean poweredByState = state.getValue(CargoDockingPortBlock.POWERED);
        this.powered = poweredBySignal || poweredByState;
        if (poweredBySignal && !poweredByState && this.level != null && !this.level.isClientSide) {
            this.level.setBlock(this.worldPosition, state.setValue(CargoDockingPortBlock.POWERED, true), Block.UPDATE_CLIENTS);
        }
    }

    private static void tickMagnetPairsOnce(ServerLevel level) {
        long gameTime = level.getGameTime();
        Long lastTick = LAST_MAGNET_TICK.get(level);
        if (lastTick != null && lastTick == gameTime) {
            return;
        }
        LAST_MAGNET_TICK.put(level, gameTime);
        MAGNET_CONTROLLER.tick(level);
    }

    private static void tickMagnetForcesOnce(ServerLevel level, double delta) {
        long gameTime = level.getGameTime();
        Long lastTick = LAST_MAGNET_SERVER_FORCE_TICK.get(level);
        if (lastTick != null && lastTick == gameTime) {
            return;
        }
        LAST_MAGNET_SERVER_FORCE_TICK.put(level, gameTime);
        MAGNET_CONTROLLER.physicsTick(delta, level);
    }

    public static boolean tipsCloseEnough(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        Vector3d relativeTip = CargoDockingPortPair.relativeTipPosition(first, second, new Vector3d());
        return relativeTip.length() <= LOCK_DISTANCE;
    }

    public static boolean directionsOpposed(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        Vector3d firstDirection = worldDirection(first);
        Vector3d secondDirection = worldDirection(second);
        return firstDirection.dot(secondDirection) <= FACING_DOT_TOLERANCE;
    }

    public boolean canGuideWith(CargoDockingPortBlockEntity other, double maxDistance) {
        if (!this.canPairWith(other) || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return globalDirectionsOpposed(serverLevel, this, other)
            && globalTipsWithin(serverLevel, this, other, maxDistance);
    }

    private boolean isPoweredByState() {
        return this.getBlockState().getValue(CargoDockingPortBlock.POWERED);
    }

    private boolean isMagnetPowered() {
        return this.powered || this.isPoweredByState();
    }

    private static void registerPort(Level level, BlockPos pos) {
        if (level != null && pos != null) {
            KNOWN_PORTS.computeIfAbsent(level, ignored -> new HashSet<>()).add(pos.immutable());
        }
    }

    private static void unregisterPort(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return;
        }
        Set<BlockPos> ports = KNOWN_PORTS.get(level);
        if (ports != null) {
            ports.remove(pos);
        }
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

    private static Vector3d worldDirection(CargoDockingPortBlockEntity port) {
        Vec3 local = Vec3.atLowerCornerOf(port.getFacing().getNormal());
        SubLevel subLevel = port.getLatestSubLevel();
        if (subLevel == null) {
            return new Vector3d(local.x, local.y, local.z).normalize();
        }
        return subLevel.logicalPose()
            .transformNormal(new Vector3d(local.x, local.y, local.z), new Vector3d())
            .normalize();
    }

    private static Vector3d toVector(Vec3 vec) {
        return new Vector3d(vec.x, vec.y, vec.z);
    }

    @Override
    public Quaternionfc getOrientation() {
        return this.getFacing().getRotation();
    }

    @Override
    public SubLevel getLatestSubLevel() {
        if (this.level == null) {
            return null;
        }
        return Sable.HELPER.getContaining(this.level, this.worldPosition);
    }

    @Override
    public Vec3 getMagnetPosition() {
        return this.getDockingSurfacePosition();
    }

    @Override
    public Vector3d setMagneticMoment(Vector3d moment) {
        Vec3 normal = Vec3.atLowerCornerOf(this.getFacing().getNormal());
        return moment.set(normal.x, normal.y, normal.z).normalize(MAGNETIC_STRENGTH);
    }

    @Override
    public boolean magnetActive() {
        return !this.hasOtherPort();
    }

    private record PhysicsTickStamp(long gameTime, double partialTick) {
    }
}
