package cn.or15.vstrade.vs;

import cn.or15.vstrade.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.blockentity.ShipVelocityBlockEntity;
import cn.or15.vstrade.config.VsBridgeConfig;
import cn.or15.vstrade.ship.ShipMetadataSavedData;
import cn.or15.vstrade.ship.ShipPreset;
import cn.or15.vstrade.ship.ShipPresetReloadListener;
import cn.or15.vstrade.ship.ShipPresetSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.server.level.ServerChunkCache;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.primitives.AABBd;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.ships.properties.ShipTransform;
import org.valkyrienskies.mod.api.VsApi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class VsJsApi {

    private final VsApi api;

    public VsJsApi() {
        this.api = VsApiLocator.getOrThrow();
    }

    public VsApi raw() {
        return api;
    }

    public boolean isChunkInShipyard(Level level, Object chunkX, Object chunkZ) {
        if (level == null) return false;

        int x = toInt(chunkX);
        int z = toInt(chunkZ);

        if (VsBridgeConfig.cacheClaimQueries()) {
            Boolean cached = VsQueryCache.getShipyard(level, x, z);
            if (cached != null) {
                return cached;
            }
        }

        boolean result = api.isChunkInShipyard(level, x, z);
        if (VsBridgeConfig.cacheClaimQueries()) {
            VsQueryCache.putShipyard(level, x, z, result);
        }
        return result;
    }

    public Ship getShipManagingBlock(Level level, BlockPos pos) {
        if (level == null || pos == null) return null;
        return api.getShipManagingBlock(level, pos);
    }

    public Ship getShipManagingChunk(Level level, ChunkPos pos) {
        if (level == null || pos == null) return null;
        return api.getShipManagingChunk(level, pos);
    }

    public Ship getShipManagingChunk(Level level, Object chunkX, Object chunkZ) {
        if (level == null) return null;
        return api.getShipManagingChunk(level, toInt(chunkX), toInt(chunkZ));
    }

    public Ship getShipManagingBlockXYZ(Level level, Object x, Object y, Object z) {
        if (level == null) return null;
        BlockPos pos = new BlockPos(toInt(x), toInt(y), toInt(z));
        return api.getShipManagingBlock(level, pos);
    }

    public boolean isPlayerInClaimedShipArea(ServerPlayer player) {
        if (player == null) return false;
        return api.getShipManagingBlock(player.serverLevel(), player.blockPosition()) != null;
    }

    public Ship getClaimedShipAtPlayer(ServerPlayer player) {
        if (player == null) return null;
        return api.getShipManagingBlock(player.serverLevel(), player.blockPosition());
    }

    public List<Ship> getShipsAtBroad(Level level, Object x, Object y, Object z) {
        if (level == null) return Collections.emptyList();

        double dx = toDouble(x);
        double dy = toDouble(y);
        double dz = toDouble(z);

        if (VsBridgeConfig.cacheBroadQueries()) {
            List<Ship> cached = VsQueryCache.getBroadPoint(level, dx, dy, dz);
            if (cached != null) {
                return cached;
            }
        }

        List<Ship> result = toList(api.getShipsIntersecting(level, dx, dy, dz));
        if (VsBridgeConfig.cacheBroadQueries()) {
            VsQueryCache.putBroadPoint(level, dx, dy, dz, result);
        }
        return result;
    }

    public List<Ship> getShipsInBoxBroad(Level level,
                                         Object minX, Object minY, Object minZ,
                                         Object maxX, Object maxY, Object maxZ) {
        if (level == null) return Collections.emptyList();

        double dMinX = toDouble(minX);
        double dMinY = toDouble(minY);
        double dMinZ = toDouble(minZ);
        double dMaxX = toDouble(maxX);
        double dMaxY = toDouble(maxY);
        double dMaxZ = toDouble(maxZ);

        if (VsBridgeConfig.cacheBroadQueries()) {
            List<Ship> cached = VsQueryCache.getBroadBox(level, dMinX, dMinY, dMinZ, dMaxX, dMaxY, dMaxZ);
            if (cached != null) {
                return cached;
            }
        }

        AABBd box = new AABBd(dMinX, dMinY, dMinZ, dMaxX, dMaxY, dMaxZ);
        List<Ship> result = toList(api.getShipsIntersecting(level, box));
        if (VsBridgeConfig.cacheBroadQueries()) {
            VsQueryCache.putBroadBox(level, dMinX, dMinY, dMinZ, dMaxX, dMaxY, dMaxZ, result);
        }
        return result;
    }

    public List<Ship> getShipsAtStrict(Level level, Object x, Object y, Object z, Object epsilon) {
        if (level == null) return Collections.emptyList();

        final double wx = toDouble(x);
        final double wy = toDouble(y);
        final double wz = toDouble(z);
        final double eps = (epsilon == null) ? 0.10 : toDouble(epsilon);

        List<Ship> broad = getShipsAtBroad(level, wx, wy, wz);
        if (broad.isEmpty()) return Collections.emptyList();

        List<Ship> out = new ArrayList<>();
        for (Ship ship : broad) {
            if (ship == null) continue;
            if (isWorldPointInsideShipLocalAabb(ship, wx, wy, wz, eps)) {
                out.add(ship);
            }
        }
        return out;
    }

    public Ship getFirstShipAtStrict(Level level, Object x, Object y, Object z, Object epsilon) {
        List<Ship> ships = getShipsAtStrict(level, x, y, z, epsilon);
        return ships.isEmpty() ? null : ships.get(0);
    }

    public boolean isPlayerOnShipStrict(ServerPlayer player) {
        return getShipPlayerIsOnStrict(player) != null;
    }

    public Ship getShipPlayerIsOnStrict(ServerPlayer player) {
        if (player == null) return null;
        if (VsBridgeConfig.cacheStrictQueries() && VsQueryCache.hasStrictEntity(player)) {
            return VsQueryCache.getStrictEntity(player);
        }

        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        double eps = 0.15;

        Ship ship = findStrictShipAtSamples(player.serverLevel(), x, y, z, eps);
        if (VsBridgeConfig.cacheStrictQueries()) {
            VsQueryCache.putStrictEntity(player, ship);
        }
        return ship;
    }

    public boolean isEntityOnShipStrict(Entity entity) {
        return getEntityShipStrict(entity) != null;
    }

    public boolean isShipMountingEntity(Entity entity) {
        if (entity == null) return false;
        return api.isShipMountingEntity(entity);
    }

    public Ship getMountedShip(Entity entity) {
        if (entity == null) return null;
        return api.getShipMountedTo(entity);
    }

    public double[] getShipVelocity(Ship ship) {
        if (ship == null) return null;
        Vector3dc v = ship.getVelocity();
        return new double[] { v.x(), v.y(), v.z() };
    }

    public double[] getShipAngularVelocity(Ship ship) {
        if (ship == null) return null;
        Vector3dc w = ship.getAngularVelocity();
        return new double[] { w.x(), w.y(), w.z() };
    }

    public double[] getShipPosition(Ship ship) {
        if (ship == null) return null;
        ShipTransform t = ship.getTransform();
        if (t == null) return null;
        Vector3dc p = t.getPosition();
        return new double[] { p.x(), p.y(), p.z() };
    }

    public double[] getShipRotation(Ship ship) {
        if (ship == null) return null;
        ShipTransform t = ship.getTransform();
        if (t == null) return null;
        Quaterniondc q = t.getRotation();
        return new double[] { q.x(), q.y(), q.z(), q.w() };
    }

    public double getShipSpeed(Ship ship) {
        if (ship == null) return 0.0;
        Vector3dc v = ship.getVelocity();
        return Math.sqrt(v.x() * v.x() + v.y() * v.y() + v.z() * v.z());
    }

    public double getShipHorizontalSpeed(Ship ship) {
        if (ship == null) return 0.0;
        Vector3dc v = ship.getVelocity();
        return Math.sqrt(v.x() * v.x() + v.z() * v.z());
    }

    public Ship getEntityShipStrict(Entity entity) {
        if (entity == null) return null;
        if (VsBridgeConfig.cacheStrictQueries() && VsQueryCache.hasStrictEntity(entity)) {
            return VsQueryCache.getStrictEntity(entity);
        }

        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        double eps = 0.15;

        Ship ship = findStrictShipAtSamples(entity.level(), x, y, z, eps);
        if (VsBridgeConfig.cacheStrictQueries()) {
            VsQueryCache.putStrictEntity(entity, ship);
        }
        return ship;
    }

    public Map<String, Object> getShipSensorData(Level level, Object x, Object y, Object z) {
        AbstractShipSensorBlockEntity sensor = getShipSensor(level, x, y, z);
        return sensor == null ? null : sensorSnapshot(sensor);
    }

    public Map<String, Object> getShipIdentifierData(Level level, Object x, Object y, Object z) {
        AbstractShipSensorBlockEntity sensor = getShipSensor(level, x, y, z);
        return sensor instanceof ShipIdentifierBlockEntity ? sensorSnapshot(sensor) : null;
    }

    public Map<String, Object> getShipVelocityData(Level level, Object x, Object y, Object z) {
        AbstractShipSensorBlockEntity sensor = getShipSensor(level, x, y, z);
        return sensor instanceof ShipVelocityBlockEntity ? sensorSnapshot(sensor) : null;
    }

    public boolean isShipSensor(Level level, Object x, Object y, Object z) {
        return getShipSensor(level, x, y, z) != null;
    }

    public boolean isCargoSpawner(Level level, Object x, Object y, Object z) {
        return getCargoSpawner(level, x, y, z) != null;
    }

    public Map<String, Object> getCargoSpawnerData(Level level, Object x, Object y, Object z) {
        CargoSpawnerBlockEntity spawner = getCargoSpawner(level, x, y, z);
        return spawner == null ? null : spawner.toMap();
    }

    public List<String> getShipPresetIds() {
        return ShipPresetReloadListener.INSTANCE.ids();
    }

    public boolean hasShipPreset(String presetId) {
        return presetId != null && ShipPresetReloadListener.INSTANCE.has(presetId);
    }

    public Map<String, Object> getShipPreset(String presetId) {
        if (presetId == null) {
            return null;
        }
        ShipPreset preset = ShipPresetReloadListener.INSTANCE.get(presetId);
        return preset == null ? null : preset.toMap();
    }

    public List<Map<String, Object>> getAllShipPresets() {
        List<Map<String, Object>> presets = new ArrayList<>();
        for (ShipPreset preset : ShipPresetReloadListener.INSTANCE.all()) {
            presets.add(preset.toMap());
        }
        return presets;
    }

    public Map<String, Object> getShipMetadata(Level level, Object shipId) {
        ShipMetadataSavedData data = ShipMetadataSavedData.get(level);
        if (data == null) {
            return null;
        }
        return data.getAsMap(toLong(shipId));
    }

    public void setShipMetadata(Level level, Object shipId, String presetId, String customName, String cargoType, String missionId) {
        ShipMetadataSavedData data = ShipMetadataSavedData.get(level);
        if (data == null) {
            return;
        }
        data.put(
            toLong(shipId),
            new ShipMetadataSavedData.ShipMetadataEntry(
                "",
                "",
                safeString(presetId),
                safeString(customName),
                safeString(cargoType),
                safeString(missionId),
                "",
                "active",
                ""
            )
        );
    }

    public void clearShipMetadata(Level level, Object shipId) {
        ShipMetadataSavedData data = ShipMetadataSavedData.get(level);
        if (data == null) {
            return;
        }
        data.clear(toLong(shipId));
    }

    public String getResolvedShipName(Level level, Object shipId, String fallback) {
        ShipMetadataSavedData data = ShipMetadataSavedData.get(level);
        if (data == null) {
            return fallback;
        }
        return data.resolveDisplayName(toLong(shipId), fallback);
    }

    public Map<String, Object> spawnShipPreset(Level level,
                                               String presetId,
                                               Object x,
                                               Object y,
                                               Object z,
                                               String customName,
                                               String cargoType,
                                               String missionId) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return ShipPresetSpawner.SpawnResult.failure("Level is not a ServerLevel").toMap();
        }

        BlockPos pos = new BlockPos(toInt(x), toInt(y), toInt(z));
        return ShipPresetSpawner.spawn(serverLevel, presetId, pos, customName, cargoType, missionId).toMap();
    }

    public Map<String, Object> spawnShipPreset(Level level, String presetId, Object x, Object y, Object z) {
        return spawnShipPreset(level, presetId, x, y, z, "", "", "");
    }

    public Map<String, Object> findCargoSpawner(Level level,
                                                Object centerX,
                                                Object centerY,
                                                Object centerZ,
                                                Object range,
                                                String groupId,
                                                String spawnerId) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return failureMap("Level is not a ServerLevel");
        }

        int radius = Math.max(1, Math.min(128, toInt(range)));
        BlockPos center = new BlockPos(toInt(centerX), toInt(centerY), toInt(centerZ));
        String pointId = !safeString(spawnerId).isBlank() ? safeString(spawnerId) : safeString(groupId);
        List<CargoSpawnerBlockEntity> matches = findCargoSpawners(serverLevel, center, radius, pointId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", matches.size() == 1);
        out.put("count", matches.size());
        out.put("spawnerKey", pointId);
        out.put("groupId", pointId);
        out.put("spawnerId", pointId);
        out.put("range", radius);

        List<Map<String, Object>> candidates = new ArrayList<>();
        for (CargoSpawnerBlockEntity match : matches) {
            candidates.add(match.toMap());
        }
        out.put("candidates", candidates);
        out.put("selected", matches.size() == 1 ? matches.get(0).toMap() : null);

        if (matches.isEmpty()) {
            out.put("message", "No cargo spawner matched");
        } else if (matches.size() > 1) {
            out.put("message", "Multiple cargo spawners matched");
        } else {
            out.put("message", "ok");
        }
        return out;
    }

    public Map<String, Object> spawnShipPresetAtSpawner(Level level,
                                                        Object centerX,
                                                        Object centerY,
                                                        Object centerZ,
                                                        Object range,
                                                        String groupId,
                                                        String spawnerId,
                                                        String presetId,
                                                        String customName,
                                                        String cargoType,
                                                        String missionId) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return failureMap("Level is not a ServerLevel");
        }

        int radius = Math.max(1, Math.min(128, toInt(range)));
        BlockPos center = new BlockPos(toInt(centerX), toInt(centerY), toInt(centerZ));
        String pointId = !safeString(spawnerId).isBlank() ? safeString(spawnerId) : safeString(groupId);
        List<CargoSpawnerBlockEntity> matches = findCargoSpawners(serverLevel, center, radius, pointId);
        if (matches.isEmpty()) {
            return failureMap("No cargo spawner matched");
        }
        if (matches.size() > 1) {
            Map<String, Object> out = failureMap("Multiple cargo spawners matched");
            List<Map<String, Object>> candidates = new ArrayList<>();
            for (CargoSpawnerBlockEntity match : matches) {
                candidates.add(match.toMap());
            }
            out.put("candidates", candidates);
            return out;
        }

        return matches.get(0).spawn(serverLevel, presetId, customName, cargoType, missionId, "", "", "", BlockPos.ZERO).toMap();
    }

    private Ship findStrictShipAtSamples(Level level, double x, double y, double z, double eps) {
        Ship ship = getFirstShipAtStrict(level, x, y + 0.05, z, eps);
        if (ship != null) return ship;
        ship = getFirstShipAtStrict(level, x, y + 0.60, z, eps);
        if (ship != null) return ship;
        return getFirstShipAtStrict(level, x, y + 1.20, z, eps);
    }

    private static boolean isWorldPointInsideShipLocalAabb(Ship ship, double wx, double wy, double wz, double eps) {
        AABBic localBox = ship.getShipAABB();
        if (localBox == null) return false;

        Vector3d local = ship.getWorldToShip().transformPosition(new Vector3d(wx, wy, wz));

        return local.x >= (localBox.minX() - eps) && local.x <= (localBox.maxX() + eps)
            && local.y >= (localBox.minY() - eps) && local.y <= (localBox.maxY() + eps)
            && local.z >= (localBox.minZ() - eps) && local.z <= (localBox.maxZ() + eps);
    }

    private static List<Ship> toList(Iterable<Ship> it) {
        if (it == null) return Collections.emptyList();
        List<Ship> out = new ArrayList<>();
        for (Ship s : it) out.add(s);
        return out;
    }

    private static AbstractShipSensorBlockEntity getShipSensor(Level level, Object x, Object y, Object z) {
        if (level == null) return null;
        BlockPos pos = new BlockPos(toInt(x), toInt(y), toInt(z));
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof AbstractShipSensorBlockEntity sensor ? sensor : null;
    }

    private static CargoSpawnerBlockEntity getCargoSpawner(Level level, Object x, Object y, Object z) {
        if (level == null) return null;
        BlockPos pos = new BlockPos(toInt(x), toInt(y), toInt(z));
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof CargoSpawnerBlockEntity spawner ? spawner : null;
    }

    private static List<CargoSpawnerBlockEntity> findCargoSpawners(ServerLevel level,
                                                                   BlockPos center,
                                                                   int range,
                                                                   String spawnerKey) {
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
                    matches.add(spawner);
                }
            }
        }

        matches.sort((a, b) -> {
            double da = a.getBlockPos().distSqr(center);
            double db = b.getBlockPos().distSqr(center);
            return Double.compare(da, db);
        });
        return matches;
    }

    private static Map<String, Object> sensorSnapshot(AbstractShipSensorBlockEntity sensor) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sensorType", sensorType(sensor));
        data.put("deliveryPointId", sensor.getDeliveryPointId());
        data.put("sensorId", sensor.getSensorId());
        data.put("x", sensor.getBlockPos().getX());
        data.put("y", sensor.getBlockPos().getY());
        data.put("z", sensor.getBlockPos().getZ());
        data.put("scanRadius", sensor.getScanRadius());
        data.put("scanHeight", sensor.getScanHeight());
        data.put("shipCount", sensor.getShipCount());
        data.put("primaryShipId", sensor.getPrimaryShipId());
        data.put("primaryData", compoundToMap(sensor.getPrimaryData()));

        List<Map<String, Object>> candidates = new ArrayList<>();
        for (CompoundTag candidate : sensor.getCandidates()) {
            candidates.add(compoundToMap(candidate));
        }
        data.put("candidates", candidates);
        return data;
    }

    private static String sensorType(AbstractShipSensorBlockEntity sensor) {
        if (sensor instanceof ShipIdentifierBlockEntity) return "identifier";
        if (sensor instanceof ShipVelocityBlockEntity) return "velocity";
        return "unknown";
    }

    private static Map<String, Object> compoundToMap(CompoundTag tag) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (tag == null) {
            return map;
        }

        for (String key : tag.getAllKeys()) {
            switch (tag.getTagType(key)) {
                case CompoundTag.TAG_STRING -> map.put(key, tag.getString(key));
                case CompoundTag.TAG_BYTE -> map.put(key, tag.getByte(key));
                case CompoundTag.TAG_SHORT -> map.put(key, tag.getShort(key));
                case CompoundTag.TAG_INT -> map.put(key, tag.getInt(key));
                case CompoundTag.TAG_LONG -> map.put(key, tag.getLong(key));
                case CompoundTag.TAG_FLOAT -> map.put(key, tag.getFloat(key));
                case CompoundTag.TAG_DOUBLE -> map.put(key, tag.getDouble(key));
                case CompoundTag.TAG_COMPOUND -> map.put(key, compoundToMap(tag.getCompound(key)));
                default -> map.put(key, tag.get(key) == null ? null : tag.get(key).toString());
            }
        }
        return map;
    }

    private static int toInt(Object o) {
        if (o == null) return 0;
        if (o instanceof Integer i) return i;
        if (o instanceof Number n) return n.intValue();
        return Integer.parseInt(String.valueOf(o));
    }

    private static long toLong(Object o) {
        if (o == null) return 0L;
        if (o instanceof Long l) return l;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(String.valueOf(o));
    }

    private static double toDouble(Object o) {
        if (o == null) return 0.0;
        if (o instanceof Double d) return d;
        if (o instanceof Number n) return n.doubleValue();
        return Double.parseDouble(String.valueOf(o));
    }

    private static String safeString(String value) {
        return value == null ? "" : value;
    }

    private static Map<String, Object> failureMap(String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", false);
        out.put("message", message);
        return out;
    }

}
