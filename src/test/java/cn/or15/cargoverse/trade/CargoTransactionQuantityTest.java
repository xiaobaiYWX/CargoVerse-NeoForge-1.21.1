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
        assertEquals(40, overloaded.effectiveUnits());
        assertTrue(overloaded.overloaded());
    }

    @Test
    void unloadingClampsToCargoAndMarketCapacity() {
        assertEquals(15, CargoTransactionQuantity.unloading(100, 20, 15.9D));
        assertEquals(8, CargoTransactionQuantity.unloading(100, 8, 50.0D));
    }
}
