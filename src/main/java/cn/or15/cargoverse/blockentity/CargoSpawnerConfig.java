package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.trade.TradePointIds;

/** Mutable, validated configuration owned by one cargo spawner terminal. */
final class CargoSpawnerConfig {
    private String tradePointId = "";
    private String cachedTradePointDefinitionId = "";
    private int spawnOffsetX;
    private int spawnOffsetY = 1;
    private int spawnOffsetZ;

    boolean update(String tradePointId, int offsetX, int offsetY, int offsetZ) {
        String normalized = TradePointIds.normalize(tradePointId);
        boolean bindingChanged = !normalized.equals(this.tradePointId);
        this.tradePointId = normalized;
        this.spawnOffsetX = clampOffset(offsetX);
        this.spawnOffsetY = clampOffset(offsetY);
        this.spawnOffsetZ = clampOffset(offsetZ);
        return bindingChanged;
    }

    boolean bindGenerated(String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.isBlank() || normalized.equals(this.tradePointId)) return false;
        this.tradePointId = normalized;
        this.cachedTradePointDefinitionId = "";
        return true;
    }

    boolean updateCachedDefinition(String definitionId) {
        String normalized = normalize(definitionId, 256);
        if (normalized.equals(this.cachedTradePointDefinitionId)) return false;
        this.cachedTradePointDefinitionId = normalized;
        return true;
    }

    void load(CargoSpawnerPersistence.State state) {
        this.tradePointId = TradePointIds.normalize(state.tradePointId());
        this.cachedTradePointDefinitionId = normalize(state.cachedTradePointDefinitionId(), 256);
        this.spawnOffsetX = clampOffset(state.spawnOffsetX());
        this.spawnOffsetY = clampOffset(state.spawnOffsetY());
        this.spawnOffsetZ = clampOffset(state.spawnOffsetZ());
    }

    String tradePointId() { return this.tradePointId; }
    String cachedTradePointDefinitionId() { return this.cachedTradePointDefinitionId; }
    int spawnOffsetX() { return this.spawnOffsetX; }
    int spawnOffsetY() { return this.spawnOffsetY; }
    int spawnOffsetZ() { return this.spawnOffsetZ; }
    boolean isBound() { return !this.tradePointId.isBlank(); }

    private static int clampOffset(int value) { return Math.max(-64, Math.min(64, value)); }
    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}
