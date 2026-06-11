package cn.or15.vstrade.mission;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.ship.ShipMetadataSavedData;
import cn.or15.vstrade.ship.ShipPresetSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

import java.util.ArrayList;
import java.util.List;

public final class CargoSpawnHelper {
    private CargoSpawnHelper() {
    }

    public static CargoSpawnerBlockEntity findNearestCargoSpawner(ServerLevel level, BlockPos center, int range, String spawnerKey) {
        return findNearestCargoSpawner(level, center, range, spawnerKey, "");
    }

    public static CargoSpawnerBlockEntity findNearestCargoSpawner(ServerLevel level, BlockPos center, int range, String spawnerKey, String sellTemplateId) {
        List<CargoSpawnerBlockEntity> matches = new ArrayList<>();
        ServerChunkCache chunkSource = level.getChunkSource();
        int minChunkX = (center.getX() - range) >> 4;
        int maxChunkX = (center.getX() + range) >> 4;
        int minChunkZ = (center.getZ() - range) >> 4;
        int maxChunkZ = (center.getZ() + range) >> 4;

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk chunk = chunkSource.getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof CargoSpawnerBlockEntity spawner)) {
                        continue;
                    }
                    BlockPos pos = spawner.getBlockPos();
                    if (Math.abs(pos.getX() - center.getX()) > range
                        || Math.abs(pos.getY() - center.getY()) > range
                        || Math.abs(pos.getZ() - center.getZ()) > range) {
                        continue;
                    }
                    if (!safeString(spawnerKey).isBlank() && !safeString(spawnerKey).equals(spawner.pointKey())) {
                        continue;
                    }
                    if (!safeString(sellTemplateId).isBlank()) {
                        String boundTemplateId = safeString(spawner.getSellTemplateId());
                        if (!boundTemplateId.isBlank() && !safeString(sellTemplateId).equals(boundTemplateId)) {
                            continue;
                        }
                    }
                    matches.add(spawner);
                }
            }
        }

        matches.sort((a, b) -> Double.compare(a.getBlockPos().distSqr(center), b.getBlockPos().distSqr(center)));
        return matches.isEmpty() ? null : matches.get(0);
    }

    public static ShipPresetSpawner.SpawnResult spawnAtNearest(ServerLevel level,
                                                               BlockPos center,
                                                               int range,
                                                               String spawnerKey,
                                                               String sellTemplateId,
                                                               String presetId,
                                                               String customName,
                                                               String cargoType,
                                                               String missionId,
                                                               String runtimeId,
                                                               String ownerTeamId) {
        return spawnAtNearest(level, center, range, spawnerKey, sellTemplateId, presetId, customName, cargoType, missionId, runtimeId, ownerTeamId, "");
    }

    public static ShipPresetSpawner.SpawnResult spawnAtNearest(ServerLevel level,
                                                               BlockPos center,
                                                               int range,
                                                               String spawnerKey,
                                                               String sellTemplateId,
                                                               String presetId,
                                                               String customName,
                                                               String cargoType,
                                                               String missionId,
                                                               String runtimeId,
                                                               String ownerTeamId,
                                                               String affixIdsRaw) {
        CargoSpawnerBlockEntity spawner = findNearestCargoSpawner(level, center, range, spawnerKey, sellTemplateId);
        if (spawner == null) {
            return ShipPresetSpawner.SpawnResult.failure("No cargo spawner matched");
        }
        return spawner.spawn(level, presetId, customName, cargoType, missionId, runtimeId, ownerTeamId, affixIdsRaw, BlockPos.ZERO);
    }

    public static ServerShip findShipById(ServerLevel level, long shipId) {
        if (level == null || shipId <= 0L) {
            return null;
        }

        VsiServerShipWorld shipWorld = VSGameUtilsKt.getShipObjectWorld(level);
        for (ServerShip ship : shipWorld.getAllShips()) {
            if (ship != null && ship.getId() == shipId) {
                return ship;
            }
        }
        return null;
    }

    public static boolean deleteShipById(ServerLevel level, long shipId) {
        ServerShip ship = findShipById(level, shipId);
        if (ship == null) {
            ShipMetadataSavedData metadata = ShipMetadataSavedData.get(level);
            if (metadata != null) {
                metadata.clear(shipId);
            }
            return false;
        }

        VsiServerShipWorld shipWorld = VSGameUtilsKt.getShipObjectWorld(level);
        shipWorld.deleteShip(ship);

        ShipMetadataSavedData metadata = ShipMetadataSavedData.get(level);
        if (metadata != null) {
            metadata.clear(shipId);
        }
        return true;
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}
