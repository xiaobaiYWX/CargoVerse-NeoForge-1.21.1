package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoRailBlock;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.SEARCH_INTERVAL;

/**
 * Runtime controller for cargo rails. Sable handles are deliberately transient;
 * logical attachments are persisted separately and rebuilt after loading.
 *
 * <p>It deliberately persists no constraint handles. Loaded, collinear rail
 * blocks are grouped and only the stable controller of each group scans, so
 * adding rail length does not create one spatial scan per rail block.</p>
 */
final class CargoRailManager {
    private static final CargoRailRuntimeRegistry RUNTIMES = new CargoRailRuntimeRegistry();

    private CargoRailManager() {
    }

    static void register(ServerLevel level, CargoRailBlockEntity blockEntity) {
        CargoRailLevelRuntime state = RUNTIMES.getOrCreate(level);
        state.register(level, blockEntity);
    }

    static void tick(ServerLevel level, CargoRailBlockEntity blockEntity) {
        register(level, blockEntity);
        CargoRailLevelRuntime state = RUNTIMES.get(level);
        boolean rail = blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
        if (!rail) return;

        state.ensureGroups(level);
        long gameTime = level.getGameTime();
        for (RailGroup group : state.groupsAt(blockEntity.getBlockPos())) {
            if (!group.controller.equals(blockEntity.getBlockPos())) continue;
            if (!state.beginGroupTick(group, gameTime)) continue;
            state.synchronizeGroupPower(level, group);
            state.validateConnections(level, group, gameTime);
        }
        if (Math.floorMod(gameTime, SEARCH_INTERVAL) == 0L
            && state.beginCaptureTick(gameTime)) {
            state.captureNearestInterfaces(level, gameTime);
        }
    }

    /** Rebuild persisted Sable handles before this level advances physics. */
    static void prePhysicsTick(ServerLevel level, double timeStep) {
        CargoRailLevelRuntime state = RUNTIMES.get(level);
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
        CargoRailLevelRuntime state = RUNTIMES.get(level);
        if (state == null) return;
        long gameTime = level.getGameTime();
        UUID cargoId = cargo.getUniqueId();
        RailConnection indexed = state.connectionForCargo(cargoId);
        List<BlockPos> attached = indexed == null ? List.of() : List.of(indexed.interfacePos);
        for (BlockPos interfacePos : attached) {
            state.persistBeforeInterfaceUnload(level, interfacePos);
            state.releaseByInterface(level, interfacePos, gameTime, false);
        }
    }

    static void unregister(ServerLevel level, CargoRailBlockEntity blockEntity) {
        CargoRailLevelRuntime state = RUNTIMES.get(level);
        if (state == null) return;
        state.unregister(level, blockEntity);
    }

    static void pathChanged(ServerLevel level, BlockPos pos) {
        CargoRailLevelRuntime state = RUNTIMES.get(level);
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
        CargoRailLevelRuntime state = RUNTIMES.get(level);
        if (state == null) return;
        state.removeTopologyPaths(removedPaths);
        state.markTopologyDirty(removedPaths.stream()
            .flatMap(path -> path.nodes().stream()).toList());
        List<BlockPos> affectedInterfaces = removedPathIds.stream()
            .flatMap(pathId -> state.connectionPositionsForPath(pathId).stream())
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
        CargoRailLevelRuntime state = RUNTIMES.get(level);
        if (state == null) return;
        if (rail) {
            state.removeTopologyPaths(removedPaths);
            state.markTopologyDirty(removedPaths.stream()
                .flatMap(path -> path.nodes().stream()).toList());
            Set<UUID> removedPathIds = removedPaths.stream().map(CargoRailPathSavedData.Path::id)
                .collect(java.util.stream.Collectors.toSet());
            Set<BlockPos> affected = new HashSet<>();
            for (UUID pathId : removedPathIds) {
                affected.addAll(state.connectionPositionsForPath(pathId));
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

    static void resetForTest(ServerLevel level) {
        RUNTIMES.remove(level);
    }

    static CargoRailLevelRuntime runtimeForTest(ServerLevel level) {
        return RUNTIMES.get(level);
    }

}
