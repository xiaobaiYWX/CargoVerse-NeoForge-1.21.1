package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoUnitFormatterTest {
    @Test
    void formatsOneUnitAsOneActualItem() {
        assertEquals("1 个", CargoUnitFormatter.amount(1));
    }

    @Test
    void formatsCargoRangesWithOneTrailingSymbol() {
        assertEquals("40/500 个", CargoUnitFormatter.range(40, 500));
    }

    @Test
    void doesNotDisplayFractionalPhysicalItems() {
        assertEquals("1 个", CargoUnitFormatter.amount(1.5D));
    }
}
