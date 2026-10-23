package cn.or15.cargoverse.cargo.content;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoMeasureTest {
    @Test void operationLabelsFollowTheMeasurementRatherThanAFluidSpecialCase() {
        assertEquals("pcs", CargoMeasure.ITEMS.operationUnit());
        assertEquals("1000mB", CargoMeasure.LIQUID.operationUnit());
        assertEquals("mob", CargoMeasure.ENTITIES.operationUnit());
        assertEquals("250mB", new CargoMeasure("mB", 250).operationUnit());
    }
    @Test void nativeAmountsRetainRemaindersWhileOperationsUseWholeSteps() {
        assertEquals(1000, CargoMeasure.LIQUID.nativeAmount(1));
        assertEquals(1, CargoMeasure.LIQUID.wholeUnits(1300));
        assertEquals(300, CargoMeasure.LIQUID.remainder(1300));
        assertEquals(0, CargoMeasure.LIQUID.wholeUnits(999));
        assertEquals(37, CargoMeasure.ITEMS.nativeAmount(37));
        assertEquals(3, CargoMeasure.ENTITIES.nativeAmount(3));
    }
    @Test void capacityAndStockLimitWholeTransferWithoutConsumingRemainders() {
        assertEquals(1000, CargoMeasure.LIQUID.transferableAmount(2, 1300, 3000));
        assertEquals(1000, CargoMeasure.LIQUID.transferableAmount(2, 3000, 1700));
        assertEquals(0, CargoMeasure.LIQUID.transferableAmount(1, 900, 10000));
        assertEquals(0, CargoMeasure.LIQUID.transferableAmount(1, 10000, 700));
        assertEquals(0, CargoMeasure.LIQUID.transferableAmount(0, 3000, 3000));
    }
    @Test void massUsesEveryNativeUnitRatherThanTruncatingToWholeBuckets() {
        assertEquals(1.3, CargoMeasure.LIQUID.massFor(1300, 1), 1e-12);
        assertEquals(0.3, CargoMeasure.LIQUID.massFor(300, 1), 1e-12);
        assertEquals(0, CargoMeasure.LIQUID.massFor(1300, 0));
        assertEquals(12, CargoMeasure.ITEMS.massFor(6, 2));
    }
    @Test void invalidAmountsAndOverflowFailBeforeMutation() {
        assertThrows(ArithmeticException.class, () -> CargoMeasure.LIQUID.nativeAmount(Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> CargoMeasure.LIQUID.nativeAmount(-1));
        assertThrows(IllegalArgumentException.class, () -> CargoMeasure.LIQUID.wholeUnits(-1));
        assertThrows(IllegalArgumentException.class, () -> CargoMeasure.LIQUID.massFor(1, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new CargoMeasure("mB", 0));
    }
}
