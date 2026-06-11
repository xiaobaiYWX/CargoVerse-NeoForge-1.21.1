package cn.or15.vstrade.vs;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.valkyrienskies.core.api.ships.Ship;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class VsQueryCache {
    private static final Map<ChunkKey, Boolean> SHIPYARD_CACHE = new HashMap<>();
    private static final Map<PointKey, List<Ship>> BROAD_POINT_CACHE = new HashMap<>();
    private static final Map<BoxKey, List<Ship>> BROAD_BOX_CACHE = new HashMap<>();
    private static final Map<EntityKey, ShipResult> STRICT_ENTITY_CACHE = new HashMap<>();
    private static long tickCounter = 0L;

    private VsQueryCache() {
    }

    public static synchronized void advanceTick() {
        tickCounter++;
        SHIPYARD_CACHE.clear();
        BROAD_POINT_CACHE.clear();
        BROAD_BOX_CACHE.clear();
        STRICT_ENTITY_CACHE.clear();
    }

    public static synchronized long getTickCounter() {
        return tickCounter;
    }

    public static synchronized Boolean getShipyard(Level level, int chunkX, int chunkZ) {
        return SHIPYARD_CACHE.get(new ChunkKey(levelId(level), chunkX, chunkZ));
    }

    public static synchronized void putShipyard(Level level, int chunkX, int chunkZ, boolean value) {
        SHIPYARD_CACHE.put(new ChunkKey(levelId(level), chunkX, chunkZ), value);
    }

    public static synchronized List<Ship> getBroadPoint(Level level, double x, double y, double z) {
        return BROAD_POINT_CACHE.get(new PointKey(levelId(level), x, y, z));
    }

    public static synchronized void putBroadPoint(Level level, double x, double y, double z, List<Ship> ships) {
        BROAD_POINT_CACHE.put(new PointKey(levelId(level), x, y, z), freeze(ships));
    }

    public static synchronized List<Ship> getBroadBox(Level level,
                                                      double minX, double minY, double minZ,
                                                      double maxX, double maxY, double maxZ) {
        return BROAD_BOX_CACHE.get(new BoxKey(levelId(level), minX, minY, minZ, maxX, maxY, maxZ));
    }

    public static synchronized void putBroadBox(Level level,
                                                double minX, double minY, double minZ,
                                                double maxX, double maxY, double maxZ,
                                                List<Ship> ships) {
        BROAD_BOX_CACHE.put(
            new BoxKey(levelId(level), minX, minY, minZ, maxX, maxY, maxZ),
            freeze(ships)
        );
    }

    public static synchronized boolean hasStrictEntity(Entity entity) {
        return STRICT_ENTITY_CACHE.containsKey(EntityKey.of(entity));
    }

    public static synchronized Ship getStrictEntity(Entity entity) {
        ShipResult result = STRICT_ENTITY_CACHE.get(EntityKey.of(entity));
        return result == null ? null : result.ship();
    }

    public static synchronized void putStrictEntity(Entity entity, Ship ship) {
        STRICT_ENTITY_CACHE.put(EntityKey.of(entity), new ShipResult(ship));
    }

    private static List<Ship> freeze(List<Ship> ships) {
        if (ships == null || ships.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(List.copyOf(ships));
    }

    private static String levelId(Level level) {
        if (level == null) {
            return "null";
        }
        try {
            return String.valueOf(level.dimension().location());
        } catch (Throwable ignored) {
            return String.valueOf(System.identityHashCode(level));
        }
    }

    private record ChunkKey(String levelKey, int chunkX, int chunkZ) {
    }

    private record PointKey(String levelKey, long xBits, long yBits, long zBits) {
        private PointKey(String levelKey, double x, double y, double z) {
            this(levelKey, Double.doubleToLongBits(x), Double.doubleToLongBits(y), Double.doubleToLongBits(z));
        }
    }

    private record BoxKey(String levelKey,
                          long minXBits, long minYBits, long minZBits,
                          long maxXBits, long maxYBits, long maxZBits) {
        private BoxKey(String levelKey,
                       double minX, double minY, double minZ,
                       double maxX, double maxY, double maxZ) {
            this(
                levelKey,
                Double.doubleToLongBits(minX), Double.doubleToLongBits(minY), Double.doubleToLongBits(minZ),
                Double.doubleToLongBits(maxX), Double.doubleToLongBits(maxY), Double.doubleToLongBits(maxZ)
            );
        }
    }

    private record EntityKey(String levelKey, int entityId) {
        private static EntityKey of(Entity entity) {
            if (entity == null) {
                return new EntityKey("null", -1);
            }
            return new EntityKey(levelId(entity.level()), entity.getId());
        }
    }

    private record ShipResult(Ship ship) {
    }
}
