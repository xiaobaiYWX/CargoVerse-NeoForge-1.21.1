package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Secondary indexes for active rail connections. The manager owns connection
 * lifecycle; this class owns the invariant that all lookup views stay in sync.
 */
final class CargoRailConnectionIndex<T> {
    private final Map<BlockPos, T> byInterface = new HashMap<>();
    private final Map<UUID, Map<BlockPos, T>> byPath = new HashMap<>();
    private final Map<UUID, T> byCargo = new HashMap<>();

    Map<BlockPos, T> byInterface() {
        return this.byInterface;
    }

    Map<BlockPos, T> forPath(UUID pathId) {
        return this.byPath.getOrDefault(pathId, Map.of());
    }

    T forCargo(UUID cargoId) {
        return cargoId == null ? null : this.byCargo.get(cargoId);
    }

    boolean containsCargo(UUID cargoId) {
        return cargoId != null && this.byCargo.containsKey(cargoId);
    }

    void put(BlockPos interfacePos, UUID pathId, UUID cargoId, T value) {
        T previous = this.byInterface.put(interfacePos, value);
        if (previous != null && previous != value) {
            throw new IllegalStateException("Rail connection replacement must be removed before indexing");
        }
        this.byPath.computeIfAbsent(pathId, ignored -> new HashMap<>()).put(interfacePos, value);
        if (cargoId != null) this.byCargo.put(cargoId, value);
    }

    void remove(BlockPos interfacePos, UUID pathId, UUID cargoId, T value) {
        this.byInterface.remove(interfacePos, value);
        Map<BlockPos, T> pathConnections = this.byPath.get(pathId);
        if (pathConnections != null) {
            pathConnections.remove(interfacePos, value);
            if (pathConnections.isEmpty()) this.byPath.remove(pathId);
        }
        if (cargoId != null) this.byCargo.remove(cargoId, value);
    }

    void movePath(BlockPos interfacePos, UUID previousPath, UUID nextPath, T value) {
        Map<BlockPos, T> previous = this.byPath.get(previousPath);
        if (previous != null) {
            previous.remove(interfacePos, value);
            if (previous.isEmpty()) this.byPath.remove(previousPath);
        }
        this.byPath.computeIfAbsent(nextPath, ignored -> new HashMap<>()).put(interfacePos, value);
    }
}
