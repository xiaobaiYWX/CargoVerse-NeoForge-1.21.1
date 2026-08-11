package cn.or15.cargoverse.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoSpawnerConfigTest {
    @Test
    void normalizesBindingAndClampsOffsets() {
        CargoSpawnerConfig config = new CargoSpawnerConfig();

        assertTrue(config.update("  test:station  ", -100, 12, 100));
        assertEquals("test:station", config.tradePointId());
        assertEquals(-64, config.spawnOffsetX());
        assertEquals(12, config.spawnOffsetY());
        assertEquals(64, config.spawnOffsetZ());
        assertFalse(config.update("test:station", 1, 2, 3));
    }

    @Test
    void generatedBindingClearsDefinitionCache() {
        CargoSpawnerConfig config = new CargoSpawnerConfig();
        config.updateCachedDefinition("test:old_definition");

        assertTrue(config.bindGenerated("test:new_station"));
        assertEquals("", config.cachedTradePointDefinitionId());
        assertFalse(config.bindGenerated("test:new_station"));
    }
}
