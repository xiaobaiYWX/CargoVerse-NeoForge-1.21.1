package cn.or15.vstrade.mission;

import cn.or15.vstrade.blockentity.AbstractShipSensorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

public final class DeliveryMatchHelper {
    private DeliveryMatchHelper() {
    }

    public static AbstractShipSensorBlockEntity findNearestShipSensor(ServerLevel level, BlockPos center, int range, String deliveryPointId) {
        List<AbstractShipSensorBlockEntity> matches = new ArrayList<>();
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
                    if (!(blockEntity instanceof AbstractShipSensorBlockEntity sensor)) {
                        continue;
                    }
                    BlockPos pos = sensor.getBlockPos();
                    if (Math.abs(pos.getX() - center.getX()) > range
                        || Math.abs(pos.getY() - center.getY()) > range
                        || Math.abs(pos.getZ() - center.getZ()) > range) {
                        continue;
                    }
                    if (!safeString(deliveryPointId).isBlank() && !safeString(deliveryPointId).equals(sensor.getDeliveryPointId())) {
                        continue;
                    }
                    matches.add(sensor);
                }
            }
        }

        matches.sort((a, b) -> Double.compare(a.getBlockPos().distSqr(center), b.getBlockPos().distSqr(center)));
        return matches.isEmpty() ? null : matches.get(0);
    }

    public static boolean matchesDelivery(AbstractShipSensorBlockEntity sensor, DeliveryCriteria criteria) {
        if (sensor == null || criteria == null) {
            return false;
        }
        if (!safeString(criteria.deliveryPointId()).isBlank() && !safeString(criteria.deliveryPointId()).equals(sensor.getDeliveryPointId())) {
            return false;
        }
        if (matchesCandidate(sensor.getPrimaryData(), criteria)) {
            return true;
        }
        for (CompoundTag candidate : sensor.getCandidates()) {
            if (matchesCandidate(candidate, criteria)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesCandidate(CompoundTag candidate, DeliveryCriteria criteria) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }

        boolean hasFilter = false;

        if (criteria.shipId() > 0L) {
            hasFilter = true;
            if (candidate.getLong("ShipId") != criteria.shipId()) {
                return false;
            }
        }

        if (!safeString(criteria.runtimeId()).isBlank()) {
            hasFilter = true;
            if (!safeString(criteria.runtimeId()).equals(candidate.getString("RuntimeId"))) {
                return false;
            }
        }

        if (!safeString(criteria.ownerTeamId()).isBlank()) {
            hasFilter = true;
            if (!safeString(criteria.ownerTeamId()).equals(candidate.getString("OwnerTeamId"))) {
                return false;
            }
        }

        if (!safeString(criteria.missionId()).isBlank()) {
            hasFilter = true;
            if (!safeString(criteria.missionId()).equals(candidate.getString("MissionId"))) {
                return false;
            }
        }

        if (!safeString(criteria.cargoPresetId()).isBlank()) {
            hasFilter = true;
            if (!safeString(criteria.cargoPresetId()).equals(candidate.getString("PresetId"))) {
                return false;
            }
        }

        if (!safeString(criteria.cargoType()).isBlank()) {
            hasFilter = true;
            if (!safeString(criteria.cargoType()).equals(candidate.getString("CargoType"))) {
                return false;
            }
        }

        if (!safeString(criteria.cargoName()).isBlank()) {
            hasFilter = true;
            if (!safeString(criteria.cargoName()).equals(candidate.getString("ShipName"))) {
                return false;
            }
        }

        return hasFilter || candidate.getLong("ShipId") > 0L;
    }

    public record DeliveryCriteria(
        String tradeTemplateId,
        String deliveryPointId,
        long shipId,
        String runtimeId,
        String ownerTeamId,
        String cargoPresetId,
        String cargoName,
        String cargoType,
        String missionId
    ) {
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}
