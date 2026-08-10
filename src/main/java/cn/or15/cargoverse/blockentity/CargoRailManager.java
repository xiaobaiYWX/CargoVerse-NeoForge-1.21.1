package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import cn.or15.cargoverse.mixin.sable.MassTrackerAccessor;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static cn.or15.cargoverse.blockentity.CargoRailPhysics.*;

import static cn.or15.cargoverse.blockentity.CargoRailTypes.*;

/**
 * Runtime controller for cargo rails. Sable handles are deliberately transient;
 * logical attachments are persisted separately and rebuilt after loading.
 *
 * <p>It deliberately persists no constraint handles. Loaded, collinear rail
 * blocks are grouped and only the stable controller of each group scans, so
 * adding rail length does not create one spatial scan per rail block.</p>
 */
final class CargoRailManager {
    /** Reserved per-dimension identifier for constraints whose first body is Sable's static world. */
    static final UUID STATIC_WORLD_ID = new UUID(0L, 0L);
    // Measured from the piston-head surface anchor, not from the block center.
    // Must stay below sqrt(0.5^2 + 0.5^2), otherwise a side-facing interface
    // beside the rail can still enter the capture volume.
    static final double CAPTURE_DISTANCE = 0.60D;
    static final double DETACH_MARGIN = 0.70D;
    static final double MAX_LATERAL_HOLD_ERROR = 1.25D;
    static final double MAX_CAPTURE_RELATIVE_SPEED = 8.0D;
    static final double MAX_CAPTURE_RELATIVE_ANGULAR_SPEED = 2.5D;
    /** The model's S/N axis may point either way along the unsigned rail axis. */
    static final double MIN_INTERFACE_RAIL_AXIS_DOT = Math.cos(Math.toRadians(15.0D));
    static final long SEARCH_INTERVAL = 5L;
    static final long RECAPTURE_COOLDOWN = 20L;
    static final int RESTORE_BUDGET_PER_TICK = 32;
    static final long RESTORE_MAX_BACKOFF = 200L;
    /**
     * A new slider may enter a rail only through the main-block-sized world-space
     * box around a topological open endpoint.  This is intentionally independent
     * from the spatial-bucket size: buckets only find candidates and must never
     * become part of the gameplay capture volume.
     */
    static final double CAPTURE_ENDPOINT_RANGE = 0.85D;
    static final double INTERFACE_INDEX_CELL_SIZE = 4.0D;
    static final int ALIGNMENT_TICKS = 8;
    /** Fraction of axial relative velocity retained by one physics tick. */
    static final double RAIL_DAMPING_RETAINED_VELOCITY = 0.90D;
    /** Physical rail centerline sits 10 model pixels below the visible rail model. */
    static final double PHYSICS_RAIL_NORMAL_OFFSET = 10.0D / 16.0D;
    /** Avoid keeping a constrained body awake for imperceptible rail motion. */
    static final double RAIL_DAMPING_STOP_THRESHOLD = 0.02D;

    static final EnumSet<ConstraintJointAxis> SLIDING_LOCKS = EnumSet.of(
        ConstraintJointAxis.LINEAR_Y,
        ConstraintJointAxis.LINEAR_Z,
        ConstraintJointAxis.ANGULAR_X,
        ConstraintJointAxis.ANGULAR_Y,
        ConstraintJointAxis.ANGULAR_Z
    );

    static final Map<Level, CargoRailLevelRuntime> LEVELS = new WeakHashMap<>();

    private CargoRailManager() {
    }

    static void register(ServerLevel level, CargoRailBlockEntity blockEntity) {
        CargoRailLevelRuntime state = LEVELS.computeIfAbsent(level, ignored -> new CargoRailLevelRuntime());
        boolean rail = blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
        Map<BlockPos, CargoRailBlockEntity> target = rail ? state.rails : state.interfaces;
        if (target.putIfAbsent(blockEntity.getBlockPos().immutable(), blockEntity) == null && rail) {
            List<CargoRailPathSavedData.Path> adjacent =
                CargoRailPathSavedData.get(level).pathsAtNode(blockEntity.getBlockPos());
            blockEntity.synchronizePaths(adjacent);
            state.addTopologyPaths(adjacent);
            state.markTopologyDirty(blockEntity.getBlockPos());
        } else if (!rail) {
            state.updateInterfaceIndex(level, blockEntity);
            state.expediteRestore(blockEntity.getBlockPos());
        }
    }

    static void tick(ServerLevel level, CargoRailBlockEntity blockEntity) {
        register(level, blockEntity);
        CargoRailLevelRuntime state = LEVELS.get(level);
        boolean rail = blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
        if (!rail) return;

        state.ensureGroups(level);
        long gameTime = level.getGameTime();
        for (RailGroup group : state.groupsAtNode.getOrDefault(blockEntity.getBlockPos(), List.of())) {
            if (!group.controller.equals(blockEntity.getBlockPos())) continue;
            Long previousTick = state.lastGroupTick.put(group.pathId, gameTime);
            if (previousTick != null && previousTick == gameTime) continue;
            state.synchronizeGroupPower(level, group);
            state.validateConnections(level, group, gameTime);
        }
        if (Math.floorMod(gameTime, SEARCH_INTERVAL) == 0L
            && state.lastCaptureTick != gameTime) {
            state.lastCaptureTick = gameTime;
            state.captureNearestInterfaces(level, gameTime);
        }
    }

    /** Rebuild persisted Sable handles before this level advances physics. */
    static void prePhysicsTick(ServerLevel level, double timeStep) {
        CargoRailLevelRuntime state = LEVELS.get(level);
        if (state == null) return;
        state.ensureGroups(level);
        long gameTime = level.getGameTime();
        state.restorePersistentAttachments(level, gameTime);
        state.applySlidingDamping(level);
    }

    /**
     * Called from Sable immediately before its native rigid body is removed.
     * Block-entity unload callbacks happen after this point and are too late to
     * remove constraints safely.
     */
    static void beforeSubLevelRemoved(ServerSubLevel cargo) {
        if (cargo == null || cargo.getLevel() == null) return;
        ServerLevel level = cargo.getLevel();
        CargoRailLevelRuntime state = LEVELS.get(level);
        if (state == null) return;
        long gameTime = level.getGameTime();
        UUID cargoId = cargo.getUniqueId();
        RailConnection indexed = state.connectionIndex.forCargo(cargoId);
        List<BlockPos> attached = indexed == null ? List.of() : List.of(indexed.interfacePos);
        for (BlockPos interfacePos : attached) {
            state.persistBeforeInterfaceUnload(level, interfacePos);
            state.releaseByInterface(level, interfacePos, gameTime, false);
        }
    }

    static void unregister(ServerLevel level, CargoRailBlockEntity blockEntity) {
        CargoRailLevelRuntime state = LEVELS.get(level);
        if (state == null) return;
        BlockPos pos = blockEntity.getBlockPos();
        if (state.rails.remove(pos, blockEntity)) {
            state.markTopologyDirty(pos);
        }
        if (state.interfaces.get(pos) == blockEntity) {
            state.persistBeforeInterfaceUnload(level, pos);
            state.interfaces.remove(pos, blockEntity);
            state.removeInterfaceIndex(pos);
            state.releaseByInterface(level, pos, level.getGameTime(), false);
        }
    }

    static void pathChanged(ServerLevel level, BlockPos pos) {
        CargoRailLevelRuntime state = LEVELS.get(level);
        if (state != null) {
            if (level.getBlockEntity(pos) instanceof CargoRailBlockEntity rail) {
                state.addTopologyPaths(rail.paths());
            }
            state.markTopologyDirty(pos);
            state.expediteAllRestores();
        }
    }

    static void clearNodePaths(ServerLevel level, BlockPos pos) {
        List<CargoRailPathSavedData.Path> removedPaths = CargoRailPathSavedData.get(level).removeNode(pos);
        if (removedPaths.isEmpty()) return;
        Set<UUID> removedPathIds = removedPaths.stream().map(CargoRailPathSavedData.Path::id)
            .collect(java.util.stream.Collectors.toSet());
        CargoRailAttachmentSavedData.get(level).removePaths(List.copyOf(removedPathIds));
        for (CargoRailPathSavedData.Path path : removedPaths) {
            clearPathFromNode(level, path.startNode(), path.id());
            clearPathFromNode(level, path.endNode(), path.id());
        }
        CargoRailLevelRuntime state = LEVELS.get(level);
        if (state == null) return;
        state.removeTopologyPaths(removedPaths);
        state.markTopologyDirty(removedPaths.stream()
            .flatMap(path -> path.nodes().stream()).toList());
        List<BlockPos> affectedInterfaces = removedPathIds.stream()
            .flatMap(pathId -> state.connectionIndex.forPath(pathId).keySet().stream())
            .distinct().toList();
        for (BlockPos interfacePos : affectedInterfaces) {
            state.release(level, interfacePos, level.getGameTime(), null, true);
        }
    }

    static void permanentlyRemove(ServerLevel level, BlockPos pos, boolean rail) {
        CargoRailAttachmentSavedData saved = CargoRailAttachmentSavedData.get(level);
        if (rail) saved.removeRail(pos);
        else saved.removeInterface(pos);
        List<CargoRailPathSavedData.Path> removedPaths = rail
            ? CargoRailPathSavedData.get(level).removeNode(pos) : List.of();
        if (!removedPaths.isEmpty()) {
            saved.removePaths(removedPaths.stream().map(CargoRailPathSavedData.Path::id).toList());
        }
        for (CargoRailPathSavedData.Path path : removedPaths) {
            clearPathFromNode(level, path.startNode(), path.id());
            clearPathFromNode(level, path.endNode(), path.id());
        }
        CargoRailLevelRuntime state = LEVELS.get(level);
        if (state == null) return;
        if (rail) {
            state.removeTopologyPaths(removedPaths);
            state.markTopologyDirty(removedPaths.stream()
                .flatMap(path -> path.nodes().stream()).toList());
            Set<UUID> removedPathIds = removedPaths.stream().map(CargoRailPathSavedData.Path::id)
                .collect(java.util.stream.Collectors.toSet());
            Set<BlockPos> affected = new HashSet<>();
            for (UUID pathId : removedPathIds) {
                affected.addAll(state.connectionIndex.forPath(pathId).keySet());
            }
            List<BlockPos> affectedInterfaces = List.copyOf(affected);
            for (BlockPos interfacePos : affectedInterfaces) {
                state.release(level, interfacePos, level.getGameTime(), null, true);
            }
        } else {
            state.removeInterfaceIndex(pos);
            state.releaseByInterface(level, pos, level.getGameTime(), true);
        }
    }

    static void clearPathFromNode(ServerLevel level, BlockPos node, UUID pathId) {
        if (level.getBlockEntity(node) instanceof CargoRailBlockEntity rail) rail.removePath(pathId);
    }

}
