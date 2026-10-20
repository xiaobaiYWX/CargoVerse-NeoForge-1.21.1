package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CargoLoadingRulesTest {
    @Test void emptyContainerAcceptsAnyCanonicalMaterial() {
        assertTrue(CargoLoadingRules.acceptsCurrentLoad("none", 0, "minecraft:iron_ingot"));
    }

    @Test void sameMaterialCanTopUpButDifferentMaterialCannot() {
        assertTrue(CargoLoadingRules.acceptsCurrentLoad("minecraft:iron_ingot", 8, "minecraft:iron_ingot"));
        assertFalse(CargoLoadingRules.acceptsCurrentLoad("minecraft:iron_ingot", 8, "minecraft:wheat"));
    }

    @Test void loadAmountUsesTheSmallerOfRemainingCapacityAndWholeStockUnits() {
        assertEquals(12, CargoLoadingRules.loadAmount(20, 8, 100.0D));
        assertEquals(5, CargoLoadingRules.loadAmount(20, 8, 5.9D));
        assertEquals(0, CargoLoadingRules.loadAmount(20, 20, 100.0D));
    }

}
