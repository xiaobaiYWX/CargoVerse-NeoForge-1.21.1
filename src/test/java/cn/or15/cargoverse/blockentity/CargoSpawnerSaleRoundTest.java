package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.trade.TradePointSaleSlot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoSpawnerSaleRoundTest {
    @Test
    void synchronizesStableOrderedSaleSlots() {
        CargoSpawnerSaleRound round = new CargoSpawnerSaleRound();
        List<TradePointSaleSlot> slots = List.of(
            new TradePointSaleSlot("cargoverse:grain", "agriculture", 0, true),
            new TradePointSaleSlot("cargoverse:ore", "ore", 2, false)
        );

        assertTrue(round.synchronize(slots));
        assertEquals(List.of("cargoverse:grain|agriculture", "cargoverse:ore|ore"), round.keys());
        assertEquals("ore", round.cargoType("cargoverse:ore|ore"));
        assertTrue(round.contains(" cargoverse:grain|agriculture "));
        assertFalse(round.synchronize(slots));
    }

    @Test
    void parsesLegacyDefinitionOnlyKeysAndClearsState() {
        CargoSpawnerSaleRound round = new CargoSpawnerSaleRound();
        round.synchronize(List.of(new TradePointSaleSlot("cargoverse:grain", "agriculture", 0, true)));

        assertEquals("cargoverse:legacy", CargoSpawnerSaleRound.definitionIdFromKey("cargoverse:legacy"));
        assertEquals("none", CargoSpawnerSaleRound.cargoTypeFromKey("cargoverse:legacy"));
        assertTrue(round.clear());
        assertFalse(round.clear());
        assertTrue(round.keys().isEmpty());
    }
}
