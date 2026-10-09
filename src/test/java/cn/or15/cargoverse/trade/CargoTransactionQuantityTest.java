package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoTransactionQuantityTest {
    @Test
    void loadingClampsToStockBeforeCheckingCapacity() {
        var withinCapacity = CargoTransactionQuantity.loading(100, 20.0D, 30);
        assertEquals(20, withinCapacity.effectiveUnits());
        assertFalse(withinCapacity.overloaded());

        var overloaded = CargoTransactionQuantity.loading(100, 40.0D, 30);
        assertEquals(30, overloaded.effectiveUnits());
        assertTrue(overloaded.overloaded());
    }

    @Test
    void loadingNeverCarriesMoreThanRemainingCapacity() {
        var noCapacity = CargoTransactionQuantity.loading(100, 100.0D, 0);
        assertEquals(0, noCapacity.effectiveUnits());
        assertTrue(noCapacity.overloaded());

        var extremeRequest = CargoTransactionQuantity.loading(
            Integer.MAX_VALUE, Double.MAX_VALUE, 30);
        assertEquals(30, extremeRequest.effectiveUnits());
        assertTrue(extremeRequest.overloaded());
    }

    @Test
    void unloadingClampsOnlyToRequestedAndCarriedUnits() {
        assertEquals(20, CargoTransactionQuantity.unloading(100, 20));
        assertEquals(5, CargoTransactionQuantity.unloading(5, 20));
        assertEquals(0, CargoTransactionQuantity.unloading(-1, 20));
        assertEquals(Integer.MAX_VALUE, CargoTransactionQuantity.unloading(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertEquals(8, CargoTransactionQuantity.unloading(100, 8));
    }
}
