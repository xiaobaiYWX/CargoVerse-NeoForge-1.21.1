package cn.or15.cargoverse.physics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MassTrimSettingsTest {
    @Test
    void interpolatesAndClampsToTheSelectedEndpoints() {
        var settings = new MassTrimSettings(0, 10, 50, 150);
        assertEquals(50, settings.massAt(0));
        assertEquals(80, settings.massAt(3));
        assertEquals(150, settings.massAt(15));
        var narrow = new MassTrimSettings(3, 7, 10, 13);
        assertEquals(10, narrow.massAt(1));
        assertEquals(11, narrow.massAt(4));
        assertEquals(12, narrow.massAt(5));
    }

    @Test
    void acceptsFixedMassAndAnInstantThreshold() {
        assertEquals(40, new MassTrimSettings(1, 10, 40, 40).massAt(5));
        var threshold = new MassTrimSettings(5, 5, 30, 90);
        assertEquals(30, threshold.massAt(4));
        assertEquals(90, threshold.massAt(5));
    }

    @Test
    void roundTripsTheMappingAndRejectsInvalidEndpoints() {
        var settings = new MassTrimSettings(1, 10, 30, 150);
        assertEquals(settings, MassTrimSettings.load(settings.save()));
        assertEquals(MassTrimSettings.DEFAULT, MassTrimSettings.load(new CompoundTag()));
        assertThrows(IllegalArgumentException.class, () -> new MassTrimSettings(10, 1, 30, 150));
        assertThrows(IllegalArgumentException.class, () -> new MassTrimSettings(1, 10, 30, 151));
    }
}
