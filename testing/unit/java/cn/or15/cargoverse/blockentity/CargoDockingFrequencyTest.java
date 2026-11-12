package cn.or15.cargoverse.blockentity;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class CargoDockingFrequencyTest {
    @Test void groupIdentityUsesStructureAndExactBandChannel() {
        var structure = java.util.UUID.randomUUID();
        int c9 = CargoDockingFrequency.encode(2, 9);
        var group = new CargoDockingGroupKey(structure, c9);
        assertEquals(group, new CargoDockingGroupKey(structure, c9));
        assertNotEquals(group, new CargoDockingGroupKey(java.util.UUID.randomUUID(), c9));
        assertNotEquals(group, new CargoDockingGroupKey(structure, CargoDockingFrequency.encode(2, 8)));
        assertNotEquals(group, new CargoDockingGroupKey(structure, CargoDockingFrequency.encode(3, 9)));
    }

    @Test void everyBandAndChannelIsUniqueAndPersistsIndependently() {
        var groups = new HashSet<Integer>();
        for (int band = 0; band < 26; band++) {
            for (int channel = 0; channel < 10; channel++) {
                int value = CargoDockingFrequency.encode(band, channel);
                assertTrue(groups.add(value));
                assertEquals(band, CargoDockingFrequency.band(value));
                assertEquals(channel, CargoDockingFrequency.channel(value));
                var tag = new CompoundTag();
                CargoDockingFrequency.write(tag, value);
                assertEquals(value, CargoDockingFrequency.read(tag));
                assertEquals(band, tag.getInt("DockingBand"));
                assertEquals(channel, tag.getInt("DockingChannel"));
            }
        }
        assertEquals(260, groups.size());
        assertEquals("A-0", CargoDockingFrequency.format(0));
        assertEquals("C-9", CargoDockingFrequency.format(CargoDockingFrequency.encode(2, 9)));
        assertEquals("Z-9", CargoDockingFrequency.format(259));
    }

    @Test void numericFrequencyIsIgnoredAndMalformedPartsUseDefault() {
        var tag = new CompoundTag();
        assertEquals(0, CargoDockingFrequency.read(tag));
        tag.putInt("DockingFrequency", 999999);
        assertEquals(0, CargoDockingFrequency.read(tag));
        tag.putInt("DockingFrequency", 29);
        assertEquals("A-0", CargoDockingFrequency.format(CargoDockingFrequency.read(tag)));
        tag.putInt("DockingBand", 26);
        tag.putInt("DockingChannel", 0);
        assertEquals(0, CargoDockingFrequency.read(tag));
        CargoDockingFrequency.write(tag, 259);
        assertEquals(259, CargoDockingFrequency.read(tag));
        assertFalse(CargoDockingFrequency.isValid(-1));
        assertFalse(CargoDockingFrequency.isValid(260));
        assertThrows(IllegalArgumentException.class, () -> CargoDockingFrequency.encode(26, 0));
        assertThrows(IllegalArgumentException.class, () -> CargoDockingFrequency.encode(0, 10));
    }
}
