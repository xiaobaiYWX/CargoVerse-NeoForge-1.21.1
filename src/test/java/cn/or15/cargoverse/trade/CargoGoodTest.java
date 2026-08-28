package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoGoodTest {
    @Test
    void normalizesKnownAndInvalidValues() {
        assertEquals("cargoverse:raw_resource/ore", CargoGood.normalize("cargoverse:raw_resource/ore"));
        assertEquals("none", CargoGood.normalize(null));
        assertEquals("none", CargoGood.normalize("invalid"));
    }

    @Test
    void preservesDistinctNamespacedGoodIds() {
        assertEquals(CargoGood.NONE, CargoGood.from(" ORE "));
        assertEquals("addon:raw_resource/ore", CargoGood.from("addon:raw_resource/ore").id());
        org.junit.jupiter.api.Assertions.assertNotEquals(
            CargoGood.from("addon:raw_resource/ore"), CargoGood.from("cargoverse:raw_resource/ore"));
        assertEquals("none", CargoGood.normalize("cargoverse:ore"));
    }

    @Test
    void classesAreFixedAndUseTheirOwnDecal() {
        assertEquals(24, CargoClass.values().length);
        for (CargoClass cargoClass : CargoClass.values()) {
            assertEquals(cargoClass, CargoClass.from(cargoClass.id()));
            assertEquals(cargoClass.id(), cargoClass.decalId());
        }
        assertEquals(CargoClass.RAW_RESOURCE, CargoGood.cargoClass("addon:raw_resource/ore"));
        assertEquals(CargoClass.NONE, CargoGood.cargoClass("addon:future_class/ore"));
        assertEquals("addon:future_class/ore", CargoGood.normalize("addon:future_class/ore"));
    }
}
