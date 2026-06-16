package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.block.CargoDockingPortBlock;
import cn.or15.vstrade.registry.ModBlockEntities;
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
import org.joml.Vector3d;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class CargoDockingPortBlockEntity extends BlockEntity {
    private static final int SEARCH_RANGE = 8;

    private BlockPos otherPortPos;
    private Object constraintHandle;

    public CargoDockingPortBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CARGO_DOCKING_PORT.get(), pos, blockState);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CargoDockingPortBlockEntity port) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        if (!state.getValue(CargoDockingPortBlock.POWERED) && !port.hasPoweredDockPeer(serverLevel)) {
            port.unDock();
            return;
        }

        if (port.isDocked()) {
            if (!port.isValidDockTarget(serverLevel, state)) {
                port.unDock();
            }
            return;
        }

        CargoDockingPortBlockEntity target = port.findTarget(serverLevel, state);
        if (target != null && !target.isDocked()) {
            port.tryDock(serverLevel, target);
        }
    }

    @Override
    public void setRemoved() {
        this.unDock();
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.otherPortPos != null) {
            tag.put("OtherPort", NbtUtils.writeBlockPos(this.otherPortPos));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.otherPortPos = tag.contains("OtherPort") ? NbtUtils.readBlockPos(tag, "OtherPort").orElse(null) : null;
        this.constraintHandle = null;
    }

    private CargoDockingPortBlockEntity findTarget(ServerLevel level, BlockState state) {
        Direction facing = state.getValue(CargoDockingPortBlock.FACING);
        for (int distance = 1; distance <= SEARCH_RANGE; distance++) {
            BlockPos candidatePos = this.worldPosition.relative(facing, distance);
            BlockState candidateState = level.getBlockState(candidatePos);
            if (candidateState.isAir()) {
                continue;
            }

            if (!(candidateState.getBlock() instanceof CargoDockingPortBlock)
                    || candidateState.getValue(CargoDockingPortBlock.FACING) != facing.getOpposite()) {
                return null;
            }

            BlockEntity blockEntity = level.getBlockEntity(candidatePos);
            return blockEntity instanceof CargoDockingPortBlockEntity target ? target : null;
        }
        return null;
    }

    private boolean isValidDockTarget(ServerLevel level, BlockState state) {
        if (this.otherPortPos == null || !isConstraintValid(this.constraintHandle)) {
            return false;
        }
        BlockState otherState = level.getBlockState(this.otherPortPos);
        if (!(otherState.getBlock() instanceof CargoDockingPortBlock)) {
            return false;
        }
        Direction facing = state.getValue(CargoDockingPortBlock.FACING);
        return otherState.getValue(CargoDockingPortBlock.FACING) == facing.getOpposite();
    }

    private boolean hasPoweredDockPeer(ServerLevel level) {
        if (this.otherPortPos == null) {
            return false;
        }
        BlockState otherState = level.getBlockState(this.otherPortPos);
        return otherState.getBlock() instanceof CargoDockingPortBlock
            && otherState.getValue(CargoDockingPortBlock.POWERED);
    }

    private boolean isDocked() {
        return this.otherPortPos != null && isConstraintValid(this.constraintHandle);
    }

    private void tryDock(ServerLevel level, CargoDockingPortBlockEntity target) {
        if (target == this) {
            return;
        }

        Object selfSubLevel = findSubLevel(level, this.worldPosition);
        Object targetSubLevel = findSubLevel(level, target.worldPosition);
        if (selfSubLevel == null || targetSubLevel == null || selfSubLevel == targetSubLevel) {
            return;
        }

        Object handle = createFixedConstraint(level, selfSubLevel, targetSubLevel, anchorFor(this), anchorFor(target));
        if (handle == null) {
            return;
        }

        this.constraintHandle = handle;
        this.otherPortPos = target.worldPosition;
        target.constraintHandle = handle;
        target.otherPortPos = this.worldPosition;
        this.markUpdated();
        target.markUpdated();
    }

    public void unDock() {
        removeConstraint(this.constraintHandle);
        this.constraintHandle = null;

        BlockPos targetPos = this.otherPortPos;
        this.otherPortPos = null;
        if (this.level != null && targetPos != null && this.level.getBlockEntity(targetPos) instanceof CargoDockingPortBlockEntity target) {
            target.constraintHandle = null;
            target.otherPortPos = null;
            target.markUpdated();
        }
        this.markUpdated();
    }

    private void markUpdated() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static Vec3 anchorFor(CargoDockingPortBlockEntity port) {
        Direction facing = port.getBlockState().getValue(CargoDockingPortBlock.FACING);
        return Vec3.atCenterOf(port.worldPosition).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5D));
    }

    private static Object findSubLevel(ServerLevel level, BlockPos pos) {
        try {
            Class<?> sableClass = Class.forName("dev.ryanhcode.sable.Sable", false, CargoDockingPortBlockEntity.class.getClassLoader());
            Field helperField = sableClass.getField("HELPER");
            Object helper = helperField.get(null);
            Method getContaining = helper.getClass().getMethod("getContaining", net.minecraft.world.level.Level.class, net.minecraft.core.Vec3i.class);
            return getContaining.invoke(helper, level, pos);
        } catch (Throwable throwable) {
            VsKubeBridgeMod.LOGGER.debug("Unable to locate Sable sublevel for cargo docking port at {}", pos, throwable);
            return null;
        }
    }

    private static Object createFixedConstraint(ServerLevel level, Object subLevelA, Object subLevelB, Vec3 anchorA, Vec3 anchorB) {
        try {
            ClassLoader loader = CargoDockingPortBlockEntity.class.getClassLoader();
            Class<?> containerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer", false, loader);
            Object container = containerClass.getMethod("getContainer", ServerLevel.class).invoke(null, level);
            Object physicsSystem = container.getClass().getMethod("physicsSystem").invoke(container);
            Object pipeline = physicsSystem.getClass().getMethod("getPipeline").invoke(physicsSystem);

            Class<?> subLevelClass = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, loader);
            Class<?> configClass = Class.forName("dev.ryanhcode.sable.api.physics.constraint.fixed.FixedConstraintConfiguration", false, loader);
            Class<?> physicsConfigClass = Class.forName("dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintConfiguration", false, loader);
            Constructor<?> configConstructor = configClass.getConstructor(org.joml.Vector3dc.class, org.joml.Vector3dc.class, org.joml.Quaterniondc.class);
            Object config = configConstructor.newInstance(toVector(anchorA), toVector(anchorB), new Quaterniond());
            Method addConstraint = pipeline.getClass().getMethod("addConstraint", subLevelClass, subLevelClass, physicsConfigClass);
            return addConstraint.invoke(pipeline, subLevelA, subLevelB, config);
        } catch (Throwable throwable) {
            VsKubeBridgeMod.LOGGER.warn("Unable to create cargo docking port constraint", throwable);
            return null;
        }
    }

    private static Vector3d toVector(Vec3 vec) {
        return new Vector3d(vec.x, vec.y, vec.z);
    }

    private static boolean isConstraintValid(Object handle) {
        if (handle == null) {
            return false;
        }
        try {
            Object result = handle.getClass().getMethod("isValid").invoke(handle);
            return Boolean.TRUE.equals(result);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void removeConstraint(Object handle) {
        if (handle == null) {
            return;
        }
        try {
            handle.getClass().getMethod("remove").invoke(handle);
        } catch (Throwable ignored) {
        }
    }
}
