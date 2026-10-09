package cn.or15.cargoverse.cargo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoNumbersTest {
    @Test
    void roundedValuesRejectInvalidInputsAndSaturate() {
        assertEquals(0, CargoNumbers.roundedNonNegativeInt(Double.NaN));
        assertEquals(0, CargoNumbers.roundedNonNegativeInt(-1.0D));
        assertEquals(2, CargoNumbers.roundedNonNegativeInt(1.6D));
        assertEquals(Integer.MAX_VALUE,
            CargoNumbers.roundedNonNegativeInt(Double.MAX_VALUE));
    }

    @Test
    void wholeValuesFloorPositiveFractionsAndSaturate() {
        assertEquals(0, CargoNumbers.wholeNonNegativeInt(0.9D));
        assertEquals(7, CargoNumbers.wholeNonNegativeInt(7.9D));
        assertEquals(Integer.MAX_VALUE,
            CargoNumbers.wholeNonNegativeInt(Double.MAX_VALUE));
    }

    @Test
    void nonNegativeAdditionCannotOverflow() {
        assertEquals(7, CargoNumbers.saturatedAdd(3, 4));
        assertEquals(4, CargoNumbers.saturatedAdd(-3, 4));
        assertEquals(Integer.MAX_VALUE,
            CargoNumbers.saturatedAdd(Integer.MAX_VALUE, 1));
    }
}
