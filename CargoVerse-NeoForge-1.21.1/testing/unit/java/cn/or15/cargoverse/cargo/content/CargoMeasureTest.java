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
    @Test void capacityAndStockLimitNativeTransfersIncludingRemainders() {
        assertEquals(1300, CargoMeasure.LIQUID.transferableAmount(2, 1300, 3000));
        assertEquals(1700, CargoMeasure.LIQUID.transferableAmount(2, 3000, 1700));
        assertEquals(900, CargoMeasure.LIQUID.transferableAmount(1, 900, 10000));
        assertEquals(700, CargoMeasure.LIQUID.transferableAmount(1, 10000, 700));
        assertEquals(0, CargoMeasure.LIQUID.transferableAmount(0, 3000, 3000));
    }
    @Test void massUsesEveryNativeUnitRatherThanTruncatingToWholeBuckets() {
        assertEquals(1.3, CargoMeasure.LIQUID.massFor(1300, 1), 1e-12);
        assertEquals(0.3, CargoMeasure.LIQUID.massFor(300, 1), 1e-12);
        assertEquals(0, CargoMeasure.LIQUID.massFor(1300, 0));
        assertEquals(12, CargoMeasure.ITEMS.massFor(6, 2));
    }
    @Test void stackSizesAndTailAmountsShareTheSameSettlementRulesAsLiquids() {
        var stacks=CargoMeasure.items(64);
        assertEquals(128,stacks.nativeAmount(2));
        assertEquals(70,stacks.transferableAmount(2,70,128));
        assertEquals(6,stacks.transferableAmount(1,100,6));
        assertEquals(1,stacks.priceFor(1,10));
        assertEquals(5,stacks.priceFor(32,10));
        assertEquals(11,stacks.priceFor(70,10));
        assertEquals(0.1,stacks.massFor(1,0.1));
        assertEquals(0.2,stacks.massFor(65,0.1));
        assertEquals(3,CargoMeasure.LIQUID.priceFor(300,10));
        assertEquals(1,CargoMeasure.LIQUID.priceFor(1,10));
        assertEquals(0.1,CargoMeasure.LIQUID.massFor(1,1));
        assertEquals(0.3,CargoMeasure.LIQUID.massFor(300,1));
        assertEquals(13,CargoMeasure.LIQUID.priceFor(1300,10));
        assertEquals(36,stacks.priceFor(64,50,0.9,0.8));
        assertEquals(100,stacks.priceFor(64,100,0.1,10));
        assertEquals(0,stacks.priceFor(1,0));
        assertThrows(ArithmeticException.class,()->stacks.priceFor(128,Integer.MAX_VALUE));
    }
    @Test void largeNaturalStockDoesNotLoseThePartAboveOneContainerIntegerRange() {
        var measure=CargoMeasure.items(64);
        assertEquals(999999999.5,measure.subtractNative(1_000_000_000,32));
        assertEquals(1,CargoMeasure.items(99).availableNative(1/99D));
        assertEquals(300,CargoMeasure.LIQUID.availableNative(CargoMeasure.LIQUID.subtractNative(1.3,1000)));
    }
    @Test void invalidAmountsAndOverflowFailBeforeMutation() {
        assertThrows(ArithmeticException.class, () -> CargoMeasure.LIQUID.nativeAmount(Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> CargoMeasure.LIQUID.nativeAmount(-1));
        assertThrows(IllegalArgumentException.class, () -> CargoMeasure.LIQUID.wholeUnits(-1));
        assertThrows(IllegalArgumentException.class, () -> CargoMeasure.LIQUID.massFor(1, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new CargoMeasure("mB", 0));
    }
}
