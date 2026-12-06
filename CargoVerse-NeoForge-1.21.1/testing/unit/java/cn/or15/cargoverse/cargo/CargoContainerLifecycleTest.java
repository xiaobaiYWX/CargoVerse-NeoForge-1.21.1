package cn.or15.cargoverse.cargo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CargoContainerLifecycleTest {
    @Test void fixedLossShrinksActualQuantityAndMassWithoutInvalidatingTheContainer() {
        var original=CargoContainerSavedDataTest.loaded(1);
        var damaged=original.withLoad(CargoLoadMutation.remove(original.load(),10));
        assertEquals(2,damaged.load().units());
        assertEquals(49,damaged.totalMass());
        damaged=damaged.withLoad(CargoLoadMutation.remove(damaged.load(),damaged.load().units()));
        assertFalse(damaged.hasCargo());
        assertTrue(damaged.isActive());
        assertEquals(45,damaged.totalMass());
    }
    @Test void partialWithdrawalPreservesVariantAndAllocatesAcquisitionCost() {
        var original=CargoTestFixtures.load(12,240);
        var left=CargoLoadMutation.remove(original,5);
        assertEquals(7,left.units()); assertEquals(140,left.acquisitionCost());
        assertEquals(original.identity(),left.identity());
        assertFalse(CargoLoadMutation.remove(left,7).isInvalid());
        assertTrue(CargoLoadMutation.remove(left,7).isEmpty());
    }
    @Test void baseMassAndItemMassStayIndependent() {
        var original=CargoContainerSavedDataTest.loaded(2);
        assertEquals(69,original.totalMass());
        assertEquals(89,original.withContainer(original.container().withEmptyMass(65)).totalMass());
    }
}
