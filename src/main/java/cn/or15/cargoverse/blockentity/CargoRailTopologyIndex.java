package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Immutable node-to-path index used for bounded connected-component rebuilds. */
final class CargoRailTopologyIndex {
    private final List<CargoRailPathSavedData.Path> paths;
    private final Map<BlockPos, List<CargoRailPathSavedData.Path>> pathsByNode;

    CargoRailTopologyIndex(Collection<CargoRailPathSavedData.Path> source) {
        this.paths = source == null ? List.of() : List.copyOf(source);
        Map<BlockPos, List<CargoRailPathSavedData.Path>> mutable = new HashMap<>();
        for (CargoRailPathSavedData.Path path : this.paths) {
            mutable.computeIfAbsent(path.startNode(), ignored -> new ArrayList<>()).add(path);
            mutable.computeIfAbsent(path.endNode(), ignored -> new ArrayList<>()).add(path);
        }
        Map<BlockPos, List<CargoRailPathSavedData.Path>> frozen = new HashMap<>();
        mutable.forEach((node, incident) -> frozen.put(node, List.copyOf(incident)));
        this.pathsByNode = Map.copyOf(frozen);
    }

    Component componentFrom(Collection<BlockPos> seeds) {
        if (seeds == null || seeds.isEmpty()) return new Component(Set.of(), Set.of(), List.of());
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        Set<BlockPos> nodes = new HashSet<>();
        for (BlockPos seed : seeds) {
            if (seed != null && nodes.add(seed.immutable())) pending.add(seed.immutable());
        }
        Set<UUID> pathIds = new HashSet<>();
        List<CargoRailPathSavedData.Path> componentPaths = new ArrayList<>();
        while (!pending.isEmpty()) {
            BlockPos node = pending.removeFirst();
            for (CargoRailPathSavedData.Path path : this.pathsByNode.getOrDefault(node, List.of())) {
                if (!pathIds.add(path.id())) continue;
                componentPaths.add(path);
                if (nodes.add(path.startNode())) pending.addLast(path.startNode());
                if (nodes.add(path.endNode())) pending.addLast(path.endNode());
            }
        }
        return new Component(Set.copyOf(nodes), Set.copyOf(pathIds), List.copyOf(componentPaths));
    }

    List<CargoRailPathSavedData.Path> allPaths() {
        return this.paths;
    }

    record Component(Set<BlockPos> nodes, Set<UUID> pathIds,
                     List<CargoRailPathSavedData.Path> paths) {}
}
