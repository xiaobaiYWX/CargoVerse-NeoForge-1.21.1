package cn.or15.cargoverse.cargo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CargoContainerLifecycleTest {
    @Test void fixedLossShrinksActualQuantityAndMassWithoutInvalidatingTheContainer() {
        var original=CargoContainerSavedDataTest.loaded(1);
        var runtime=new CargoAffixRuntime(original);
        runtime.damageAmount(10);
        assertEquals(2,runtime.load().units());
        assertEquals(49,runtime.asset().totalMass());
        runtime.damageAmount(10);
        assertFalse(runtime.asset().hasCargo());
        assertTrue(runtime.asset().isActive());
        assertEquals(45,runtime.asset().totalMass());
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
