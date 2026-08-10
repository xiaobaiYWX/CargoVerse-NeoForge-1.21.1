package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Owns the long-lived topology index and coalesces dirty-node updates. */
final class CargoRailTopologyRuntime {
    private final CargoRailTopologyIndex index = new CargoRailTopologyIndex();
    private final Set<BlockPos> dirtyNodes = new HashSet<>();
    private boolean initialized;

    void markDirty(BlockPos node) {
        if (node != null) this.dirtyNodes.add(node.immutable());
    }

    void markDirty(Iterable<BlockPos> nodes) {
        if (nodes == null) return;
        for (BlockPos node : nodes) markDirty(node);
    }

    void addPaths(Iterable<CargoRailPathSavedData.Path> paths) {
        if (this.initialized) this.index.addAll(paths);
    }

    void removePaths(Iterable<CargoRailPathSavedData.Path> paths) {
        if (this.initialized) this.index.removeAll(paths);
    }

    Update poll(Supplier<List<CargoRailPathSavedData.Path>> initialPaths) {
        if (!this.initialized) {
            this.index.reset(initialPaths.get());
            this.initialized = true;
            this.dirtyNodes.clear();
            return new Update(true, Set.of(), null, this.index.allPaths());
        }
        if (this.dirtyNodes.isEmpty()) return null;
        Set<BlockPos> seeds = Set.copyOf(this.dirtyNodes);
        this.dirtyNodes.clear();
        return new Update(false, seeds, this.index.componentFrom(seeds), List.of());
    }

    record Update(boolean full, Set<BlockPos> seeds,
                  CargoRailTopologyIndex.Component component,
                  List<CargoRailPathSavedData.Path> allPaths) {}
}
