package cn.or15.vstrade.mission;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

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

    public static CargoDefinitionSpawner.SpawnResult spawnAtNearest(ServerLevel level,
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

    public static CargoDefinitionSpawner.SpawnResult spawnAtNearest(ServerLevel level,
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
            return CargoDefinitionSpawner.SpawnResult.failure("No cargo spawner matched");
        }
        return spawner.spawn(level, presetId, customName, cargoType, missionId, runtimeId, ownerTeamId, affixIdsRaw, BlockPos.ZERO);
    }

    public static CargoBoxSavedData.CargoBoxEntry findCargoBoxById(ServerLevel level, long cargoBoxId) {
        if (level == null || cargoBoxId <= 0L) {
            return null;
        }
        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        return metadata == null ? null : metadata.get(cargoBoxId);
    }

    public static CargoBoxSavedData.CargoBoxEntry findShipById(ServerLevel level, long shipId) {
        return findCargoBoxById(level, shipId);
    }

    public static boolean deleteCargoBoxById(ServerLevel level, long cargoBoxId) {
        if (level == null || cargoBoxId <= 0L) {
            return false;
        }

        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        CargoBoxSavedData.CargoBoxEntry entry = metadata == null ? null : metadata.get(cargoBoxId);
        if (entry == null) {
            return false;
        }

        if (CargoPhysicsAdapters.current().removeCargoBox(level, entry)) {
            metadata.clear(cargoBoxId);
            return true;
        }

        BlockPos origin = entry.origin() == null ? BlockPos.ZERO : entry.origin();
        int sizeX = Math.max(0, entry.sizeX());
        int sizeY = Math.max(0, entry.sizeY());
        int sizeZ = Math.max(0, entry.sizeZ());
        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        metadata.clear(cargoBoxId);
        return true;
    }

    public static boolean deleteShipById(ServerLevel level, long shipId) {
        return deleteCargoBoxById(level, shipId);
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}
