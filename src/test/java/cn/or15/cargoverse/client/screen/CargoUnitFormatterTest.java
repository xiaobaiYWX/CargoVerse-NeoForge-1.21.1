package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoUnitFormatterTest {
    @Test
    void formatsOneCargoUnitAsOneLowercaseT() {
        assertEquals("1t", CargoUnitFormatter.amount(1));
    }

    @Test
    void formatsCargoRangesWithOneTrailingSymbol() {
        assertEquals("40/500t", CargoUnitFormatter.range(40, 500));
    }

    @Test
    void preservesFractionalCargoQuantities() {
        assertEquals("1.5t", CargoUnitFormatter.amount(1.5D));
    }
}
