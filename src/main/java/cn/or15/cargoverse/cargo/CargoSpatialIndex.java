package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import cn.or15.cargoverse.physics.CargoPhysicsSnapshotCache;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Budgeted, incrementally maintained spatial index for physical cargo. */
public final class CargoSpatialIndex {
    static final int INITIAL_BUILD_BUDGET_PER_TICK = 128;
    static final int MOVEMENT_POLL_BUDGET_PER_TICK = 128;
    static final long MOVEMENT_REFRESH_INTERVAL_TICKS = 20L;
    private static final Map<ServerLevel, LevelIndex> LEVEL_INDEXES = new WeakHashMap<>();

    private CargoSpatialIndex() {
    }

    static void tick(MinecraftServer server, CargoContainerSavedData metadata) {
        if (server == null || metadata == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            LevelIndex index = LEVEL_INDEXES.get(level);
            if (index != null) index.process(level, metadata);
        }
    }

    static void upsert(ServerLevel level, long cargoBoxId, CargoPhysicalState entry) {
        if (level == null || cargoBoxId <= 0L || entry == null) return;
        LevelIndex index = LEVEL_INDEXES.computeIfAbsent(level, ignored -> new LevelIndex());
        index.resolveAndPut(level, cargoBoxId, entry);
    }

    static void remove(ServerLevel level, long cargoBoxId) {
        if (level == null || cargoBoxId <= 0L) return;
        LevelIndex index = LEVEL_INDEXES.get(level);
        if (index != null) index.remove(cargoBoxId);
    }

    public static List<IndexedCargo> query(ServerLevel level,
                                            CargoContainerSavedData metadata,
                                            double minX,
                                            double minY,
                                            double minZ,
                                            double maxX,
                                            double maxY,
                                            double maxZ) {
        if (level == null || metadata == null) return List.of();
        LevelIndex index = LEVEL_INDEXES.computeIfAbsent(level, ignored -> new LevelIndex());
        index.process(level, metadata);
        return index.query(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public record IndexedCargo(long containerId,
                               CargoPhysicalState entry,
                               CargoPhysicsAdapter.CargoPhysicsState physicsState,
                               double x,
                               double y,
                               double z) {
    }

    static final class LevelIndex {
        private final Map<Long, IndexedCargo> cargoById = new HashMap<>();
        private final Map<Long, Long> chunkByCargoId = new HashMap<>();
        private final Map<Long, Set<Long>> cargoIdsByChunk = new HashMap<>();
        private final LinkedHashSet<Long> movementQueue = new LinkedHashSet<>();
        private final Map<Long, Long> nextMovementRefresh = new HashMap<>();
        private long initialBuildCursor;
        private boolean initialBuildComplete;
        private long lastProcessGameTime = Long.MIN_VALUE;

        private void process(ServerLevel level, CargoContainerSavedData metadata) {
            long gameTime = level.getGameTime();
            if (this.lastProcessGameTime == gameTime) return;
            this.lastProcessGameTime = gameTime;
            this.refreshMovingCargo(level, metadata, gameTime);
            this.continueInitialBuild(level, metadata, gameTime);
        }

        private void refreshMovingCargo(ServerLevel level, CargoContainerSavedData metadata, long gameTime) {
            for (long cargoBoxId : this.pollDueMovement(gameTime, MOVEMENT_POLL_BUDGET_PER_TICK)) {
                CargoContainerInstance asset = metadata.get(cargoBoxId);
                CargoPhysicalState entry = asset == null ? null : asset.physical();
                if (entry == null) {
                    this.remove(cargoBoxId);
                } else {
                    this.resolveAndPut(level, cargoBoxId, entry);
                }
            }
        }

        private void continueInitialBuild(ServerLevel level, CargoContainerSavedData metadata, long gameTime) {
            if (this.initialBuildComplete) return;
            List<Map.Entry<Long, CargoPhysicalState>> batch = metadata.physicalEntriesAfter(
                this.initialBuildCursor, INITIAL_BUILD_BUDGET_PER_TICK, level.dimension().location().toString());
            for (Map.Entry<Long, CargoPhysicalState> row : batch) {
                this.initialBuildCursor = row.getKey();
                if (!this.cargoById.containsKey(row.getKey())) {
                    this.resolveAndPut(level, row.getKey(), row.getValue());
                }
            }
            if (batch.size() < INITIAL_BUILD_BUDGET_PER_TICK) this.initialBuildComplete = true;
        }

        private void resolveAndPut(ServerLevel level, long cargoBoxId,
                                   CargoPhysicalState entry) {
            CargoPhysicsSnapshotCache.invalidate(level, cargoBoxId);
            CargoPhysicsAdapter.CargoPhysicsState state = CargoPhysicsSnapshotCache
                .get(level, cargoBoxId, entry).orElse(null);
            double x = state == null ? entry.center().getX() + 0.5D : state.posX();
            double y = state == null ? entry.center().getY() + 0.5D : state.posY();
            double z = state == null ? entry.center().getZ() + 0.5D : state.posZ();
            this.putResolved(new IndexedCargo(cargoBoxId, entry, state, x, y, z),
                level.getGameTime() + MOVEMENT_REFRESH_INTERVAL_TICKS);
        }

        void putResolved(IndexedCargo cargo, long nextRefreshTick) {
            long cargoBoxId = cargo.containerId();
            long nextChunk = chunkKey(cargo.x(), cargo.z());
            Long previousChunk = this.chunkByCargoId.put(cargoBoxId, nextChunk);
            if (previousChunk != null && previousChunk != nextChunk) {
                this.removeFromChunk(previousChunk, cargoBoxId);
            }
            this.cargoIdsByChunk.computeIfAbsent(nextChunk, ignored -> new HashSet<>()).add(cargoBoxId);
            if (this.cargoById.put(cargoBoxId, cargo) == null) this.movementQueue.add(cargoBoxId);
            this.nextMovementRefresh.put(cargoBoxId, nextRefreshTick);
        }

        void remove(long cargoBoxId) {
            this.cargoById.remove(cargoBoxId);
            Long chunk = this.chunkByCargoId.remove(cargoBoxId);
            if (chunk != null) this.removeFromChunk(chunk, cargoBoxId);
            this.nextMovementRefresh.remove(cargoBoxId);
            this.movementQueue.remove(cargoBoxId);
        }

        List<Long> pollDueMovement(long gameTime, int budget) {
            int attempts = Math.min(Math.max(0, budget), this.movementQueue.size());
            List<Long> due = new ArrayList<>(attempts);
            for (int i = 0; i < attempts; i++) {
                long cargoBoxId = this.movementQueue.getFirst();
                this.movementQueue.remove(cargoBoxId);
                this.movementQueue.add(cargoBoxId);
                if (gameTime >= this.nextMovementRefresh.getOrDefault(cargoBoxId, Long.MIN_VALUE)) {
                    this.nextMovementRefresh.put(cargoBoxId,
                        gameTime + MOVEMENT_REFRESH_INTERVAL_TICKS);
                    due.add(cargoBoxId);
                }
            }
            return due;
        }

        List<IndexedCargo> query(double minX, double minY, double minZ,
                                 double maxX, double maxY, double maxZ) {
            int minChunkX = Mth.floor(minX) >> 4;
            int maxChunkX = Mth.floor(maxX) >> 4;
            int minChunkZ = Mth.floor(minZ) >> 4;
            int maxChunkZ = Mth.floor(maxZ) >> 4;
            List<IndexedCargo> result = new ArrayList<>();
            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
                for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                    for (long cargoBoxId : this.cargoIdsByChunk.getOrDefault(
                        ChunkPos.asLong(chunkX, chunkZ), Set.of())) {
                        IndexedCargo cargo = this.cargoById.get(cargoBoxId);
                        if (cargo != null
                            && cargo.x() >= minX && cargo.x() <= maxX
                            && cargo.y() >= minY && cargo.y() <= maxY
                            && cargo.z() >= minZ && cargo.z() <= maxZ) {
                            result.add(cargo);
                        }
                    }
                }
            }
            return result;
        }

        private void removeFromChunk(long chunk, long cargoBoxId) {
            Set<Long> ids = this.cargoIdsByChunk.get(chunk);
            if (ids == null) return;
            ids.remove(cargoBoxId);
            if (ids.isEmpty()) this.cargoIdsByChunk.remove(chunk);
        }

        private static long chunkKey(double x, double z) {
            return ChunkPos.asLong(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
        }
    }
}
