package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoTypeTest {
    @Test
    void normalizesKnownAndInvalidValues() {
        assertEquals("ore", CargoType.normalize("ore"));
        assertEquals("none", CargoType.normalize(null));
        assertEquals("none", CargoType.normalize("invalid"));
    }

    @Test
    void preservesStrictDataPackIds() {
        assertEquals(CargoType.NONE, CargoType.from(" ORE "));
        assertEquals(CargoType.ORE, CargoType.from("ore"));
        assertEquals("cargo_type.cargoverse.ore", CargoType.ORE.translationKey());
    }
}
