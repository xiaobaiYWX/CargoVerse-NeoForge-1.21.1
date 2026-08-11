package cn.or15.cargoverse.cargo;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Lazily discovers legacy entries and keeps new runtime entries dimension-addressable. */
public final class CargoRuntimeLocationIndex {
    private static final Map<MinecraftServer, State> STATES = new WeakHashMap<>();

    private CargoRuntimeLocationIndex() {
    }

    static synchronized void record(ServerLevel level, long shipId) {
        if (level == null || shipId <= 0L) return;
        State state = STATES.computeIfAbsent(level.getServer(), ignored -> new State());
        state.dimensionByShipId.put(shipId, level.dimension());
        state.knownMissing.remove(shipId);
    }

    static synchronized void forget(ServerLevel level, long shipId) {
        if (level == null || shipId <= 0L) return;
        State state = STATES.get(level.getServer());
        if (state != null) state.dimensionByShipId.remove(shipId, level.dimension());
    }

    public static synchronized boolean exists(MinecraftServer server, long shipId) {
        if (server == null || shipId <= 0L) return false;
        State state = STATES.computeIfAbsent(server, ignored -> new State());
        ResourceKey<Level> knownDimension = state.dimensionByShipId.get(shipId);
        if (knownDimension != null) {
            ServerLevel level = server.getLevel(knownDimension);
            if (level != null && CargoRuntimeSavedData.get(level).findByShipId(shipId) != null) return true;
            state.dimensionByShipId.remove(shipId);
        }
        if (state.knownMissing.contains(shipId)) return false;
        for (ServerLevel level : server.getAllLevels()) {
            if (CargoRuntimeSavedData.get(level).findByShipId(shipId) != null) {
                state.dimensionByShipId.put(shipId, level.dimension());
                return true;
            }
        }
        state.knownMissing.add(shipId);
        return false;
    }

    private static final class State {
        private final Map<Long, ResourceKey<Level>> dimensionByShipId = new HashMap<>();
        private final Set<Long> knownMissing = new HashSet<>();
    }
}
