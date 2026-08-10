package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.nbt.CompoundTag;

/** Current NBT representation of a cargo spawner terminal. */
final class CargoSpawnerPersistence {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private CargoSpawnerPersistence() {}

    static void save(CompoundTag tag, State state) {
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("TradePointId", state.tradePointId());
        tag.putString("CachedTradePointDefinitionId", state.cachedTradePointDefinitionId());
        tag.putInt("SpawnOffsetX", state.spawnOffsetX());
        tag.putInt("SpawnOffsetY", state.spawnOffsetY());
        tag.putInt("SpawnOffsetZ", state.spawnOffsetZ());
        tag.putLong("LastSpawnedShipId", state.lastSpawnedShipId());
        tag.putString("LastResult", state.lastResult());
    }

    static State load(CompoundTag tag) {
        return new State(TradePointIds.normalize(tag.getString("TradePointId")),
            normalize(tag.getString("CachedTradePointDefinitionId"), 256),
            tag.contains("SpawnOffsetX") ? clampOffset(tag.getInt("SpawnOffsetX")) : 0,
            tag.contains("SpawnOffsetY") ? clampOffset(tag.getInt("SpawnOffsetY")) : 1,
            tag.contains("SpawnOffsetZ") ? clampOffset(tag.getInt("SpawnOffsetZ")) : 0,
            tag.getLong("LastSpawnedShipId"), tag.getString("LastResult"));
    }

    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }

    private static int clampOffset(int value) { return Math.max(-64, Math.min(64, value)); }

    record State(String tradePointId, String cachedTradePointDefinitionId,
                 int spawnOffsetX, int spawnOffsetY, int spawnOffsetZ,
                 long lastSpawnedShipId, String lastResult) {}
}
