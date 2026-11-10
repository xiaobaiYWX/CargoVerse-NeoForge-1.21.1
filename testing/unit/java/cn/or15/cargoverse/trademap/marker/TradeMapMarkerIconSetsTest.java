package cn.or15.cargoverse.trademap.marker;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapMarkerIconSetsTest {
    @Test
    void exposesAllStructureAndOverlayIconSets() {
        assertEquals(36, TradeMapMarkerIconSets.all().size());
        assertTrue(TradeMapMarkerIconSets.isStructureIconSet(
            ResourceLocation.parse("cargoverse:village")));
        assertTrue(TradeMapMarkerIconSets.isStructureIconSet(
            ResourceLocation.parse("cargoverse:unknown_structure")));
        assertFalse(TradeMapMarkerIconSets.isStructureIconSet(
            TradeMapMarkerIconSets.PLAYER));
    }
}
