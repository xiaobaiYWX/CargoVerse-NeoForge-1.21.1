package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.content.CargoMeasure;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CargoTransactionQuantityTest {
    @Test void partialStockAndPartialSpaceUseNativeAmounts() {
        assertEquals(70,CargoTransactionQuantity.loading(2,70,128,CargoMeasure.items(64)).effectiveUnits());
        assertEquals(30,CargoTransactionQuantity.loading(2,128,30,CargoMeasure.items(64)).effectiveUnits());
        assertEquals(0,CargoTransactionQuantity.loading(1,128,0,CargoMeasure.items(64)).effectiveUnits());
        assertEquals(300,CargoTransactionQuantity.loading(1,300,1000,CargoMeasure.LIQUID).effectiveUnits());
    }
}
