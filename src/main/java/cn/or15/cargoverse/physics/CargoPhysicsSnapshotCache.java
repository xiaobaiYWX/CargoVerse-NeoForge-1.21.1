package cn.or15.cargoverse.physics;

import cn.or15.cargoverse.cargo.CargoBoxSavedData;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class CargoPhysicsSnapshotCache {
    private static final long CACHE_INTERVAL_TICKS = 20L;
    private static final Map<ServerLevel, LevelCache> LEVEL_CACHES = new WeakHashMap<>();

    private CargoPhysicsSnapshotCache() {
    }

    public static Optional<CargoPhysicsAdapter.CargoPhysicsState> get(ServerLevel level,
                                                                      long cargoBoxId,
                                                                      CargoBoxSavedData.CargoBoxEntry entry) {
        if (level == null || cargoBoxId <= 0L || entry == null) {
            return Optional.empty();
        }
        long timeSlice = level.getGameTime() / CACHE_INTERVAL_TICKS;
        LevelCache cache = LEVEL_CACHES.computeIfAbsent(level, ignored -> new LevelCache());
        if (cache.timeSlice != timeSlice) {
            cache.timeSlice = timeSlice;
            cache.states.clear();
        }
        return cache.states.computeIfAbsent(cargoBoxId, ignored -> CargoPhysicsAdapters.current().getState(level, entry));
    }

    public static void invalidate(ServerLevel level, long cargoBoxId) {
        LevelCache cache = LEVEL_CACHES.get(level);
        if (cache != null) {
            cache.states.remove(cargoBoxId);
        }
    }

    private static final class LevelCache {
        private long timeSlice = Long.MIN_VALUE;
        private final Map<Long, Optional<CargoPhysicsAdapter.CargoPhysicsState>> states = new HashMap<>();
    }
}
