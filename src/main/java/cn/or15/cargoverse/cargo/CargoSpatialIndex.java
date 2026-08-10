package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import cn.or15.cargoverse.physics.CargoPhysicsSnapshotCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class CargoSpatialIndex {
    private static final long REFRESH_INTERVAL_TICKS = 20L;
    private static final Map<ServerLevel, LevelIndex> LEVEL_INDEXES = new WeakHashMap<>();

    private CargoSpatialIndex() {
    }

    public static List<IndexedCargo> query(ServerLevel level,
                                            CargoBoxSavedData metadata,
                                            double minX,
                                            double minY,
                                            double minZ,
                                            double maxX,
                                            double maxY,
                                            double maxZ) {
        if (level == null || metadata == null) {
            return List.of();
        }
        LevelIndex index = LEVEL_INDEXES.computeIfAbsent(level, ignored -> new LevelIndex());
        index.refresh(level, metadata);
        int minChunkX = Mth.floor(minX) >> 4;
        int maxChunkX = Mth.floor(maxX) >> 4;
        int minChunkZ = Mth.floor(minZ) >> 4;
        int maxChunkZ = Mth.floor(maxZ) >> 4;
        List<IndexedCargo> result = new ArrayList<>();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                for (IndexedCargo cargo : index.byChunk.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of())) {
                    if (cargo.x >= minX && cargo.x <= maxX
                        && cargo.y >= minY && cargo.y <= maxY
                        && cargo.z >= minZ && cargo.z <= maxZ) {
                        result.add(cargo);
                    }
                }
            }
        }
        return result;
    }

    public record IndexedCargo(long cargoBoxId,
                               CargoBoxSavedData.CargoBoxEntry entry,
                               CargoPhysicsAdapter.CargoPhysicsState physicsState,
                               double x,
                               double y,
                               double z) {
    }

    private static final class LevelIndex {
        private long lastRefreshGameTime = Long.MIN_VALUE;
        private final Map<Long, List<IndexedCargo>> byChunk = new HashMap<>();

        private void refresh(ServerLevel level, CargoBoxSavedData metadata) {
            long gameTime = level.getGameTime();
            if (lastRefreshGameTime != Long.MIN_VALUE && gameTime - lastRefreshGameTime < REFRESH_INTERVAL_TICKS) {
                return;
            }
            lastRefreshGameTime = gameTime;
            byChunk.clear();
            for (Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> row : metadata.entriesSnapshot()) {
                CargoBoxSavedData.CargoBoxEntry entry = row.getValue();
                CargoPhysicsAdapter.CargoPhysicsState state = CargoPhysicsSnapshotCache.get(level, row.getKey(), entry).orElse(null);
                double x = state == null ? entry.center().getX() + 0.5D : state.posX();
                double y = state == null ? entry.center().getY() + 0.5D : state.posY();
                double z = state == null ? entry.center().getZ() + 0.5D : state.posZ();
                IndexedCargo indexed = new IndexedCargo(row.getKey(), entry, state, x, y, z);
                long chunkKey = ChunkPos.asLong(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
                byChunk.computeIfAbsent(chunkKey, ignored -> new ArrayList<>()).add(indexed);
            }
        }
    }
}
