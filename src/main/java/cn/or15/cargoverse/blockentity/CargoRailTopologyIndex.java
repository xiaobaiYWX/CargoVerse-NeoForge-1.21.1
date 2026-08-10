package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Mutable path adjacency index used for connected-component rebuilds. */
final class CargoRailTopologyIndex {
    private final Map<UUID, CargoRailPathSavedData.Path> pathsById = new LinkedHashMap<>();
    private final Map<BlockPos, Map<UUID, CargoRailPathSavedData.Path>> pathsByNode = new LinkedHashMap<>();

    CargoRailTopologyIndex() {}

    CargoRailTopologyIndex(Collection<CargoRailPathSavedData.Path> source) {
        reset(source);
    }

    void reset(Collection<CargoRailPathSavedData.Path> source) {
        this.pathsById.clear();
        this.pathsByNode.clear();
        addAll(source);
    }

    void addAll(Iterable<CargoRailPathSavedData.Path> paths) {
        if (paths == null) return;
        for (CargoRailPathSavedData.Path path : paths) add(path);
    }

    void add(CargoRailPathSavedData.Path path) {
        if (path == null) return;
        CargoRailPathSavedData.Path previous = this.pathsById.put(path.id(), path);
        if (previous != null) removeFromNodes(previous);
        this.pathsByNode.computeIfAbsent(path.startNode(), ignored -> new LinkedHashMap<>()).put(path.id(), path);
        this.pathsByNode.computeIfAbsent(path.endNode(), ignored -> new LinkedHashMap<>()).put(path.id(), path);
    }

    void removeAll(Iterable<CargoRailPathSavedData.Path> paths) {
        if (paths == null) return;
        for (CargoRailPathSavedData.Path path : paths) remove(path == null ? null : path.id());
    }

    void remove(UUID pathId) {
        if (pathId == null) return;
        CargoRailPathSavedData.Path removed = this.pathsById.remove(pathId);
        if (removed != null) removeFromNodes(removed);
    }

    List<CargoRailPathSavedData.Path> pathsAtNode(BlockPos node) {
        Map<UUID, CargoRailPathSavedData.Path> incident = this.pathsByNode.get(node);
        return incident == null ? List.of() : List.copyOf(incident.values());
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
            for (CargoRailPathSavedData.Path path : pathsAtNode(node)) {
                if (!pathIds.add(path.id())) continue;
                componentPaths.add(path);
                if (nodes.add(path.startNode())) pending.addLast(path.startNode());
                if (nodes.add(path.endNode())) pending.addLast(path.endNode());
            }
        }
        return new Component(Set.copyOf(nodes), Set.copyOf(pathIds), List.copyOf(componentPaths));
    }

    List<CargoRailPathSavedData.Path> allPaths() {
        return List.copyOf(this.pathsById.values());
    }

    private void removeFromNodes(CargoRailPathSavedData.Path path) {
        removeFromNode(path.startNode(), path.id());
        removeFromNode(path.endNode(), path.id());
    }

    private void removeFromNode(BlockPos node, UUID pathId) {
        Map<UUID, CargoRailPathSavedData.Path> incident = this.pathsByNode.get(node);
        if (incident == null) return;
        incident.remove(pathId);
        if (incident.isEmpty()) this.pathsByNode.remove(node);
    }

    record Component(Set<BlockPos> nodes, Set<UUID> pathIds,
                     List<CargoRailPathSavedData.Path> paths) {}
}
