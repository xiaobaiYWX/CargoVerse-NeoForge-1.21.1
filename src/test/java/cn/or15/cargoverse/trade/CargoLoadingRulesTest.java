package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CargoLoadingRulesTest {
    @Test void emptyContainerAcceptsAnyCanonicalMaterial() {
        assertTrue(CargoLoadingRules.acceptsCurrentLoad("none", 0, "cargoverse:raw_resource/ore"));
    }

    @Test void sameMaterialCanTopUpButDifferentMaterialCannot() {
        assertTrue(CargoLoadingRules.acceptsCurrentLoad("cargoverse:raw_resource/ore", 8, "cargoverse:raw_resource/ore"));
        assertFalse(CargoLoadingRules.acceptsCurrentLoad("cargoverse:raw_resource/ore", 8, "cargoverse:agriculture/agriculture"));
    }

    @Test void loadAmountUsesTheSmallerOfRemainingCapacityAndWholeStockUnits() {
        assertEquals(12, CargoLoadingRules.loadAmount(20, 8, 100.0D));
        assertEquals(5, CargoLoadingRules.loadAmount(20, 8, 5.9D));
        assertEquals(0, CargoLoadingRules.loadAmount(20, 20, 100.0D));
    }

    @Test void pristineTopUpImprovesIntegrityByWeightedUnits() {
        assertEquals(0.75D, CargoLoadingRules.blendedIntegrityRatio(10, 0.5D, 10), 0.000001D);
        assertEquals(1.0D, CargoLoadingRules.blendedIntegrityRatio(0, 0.0D, 10), 0.000001D);
    }
}
