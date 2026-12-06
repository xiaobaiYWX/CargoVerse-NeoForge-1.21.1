package cn.or15.cargoverse.client.trademap;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapMarkerIconTest {
    @Test
    void onlyExactVanillaStructureIdsSelectDedicatedArtwork() {
        assertEquals(TradeMapMarkerIcon.VILLAGE,
            TradeMapMarkerIcon.forStructure(ResourceLocation.withDefaultNamespace("village_savanna")));
        assertEquals(TradeMapMarkerIcon.RUINED_PORTAL,
            TradeMapMarkerIcon.forStructure(ResourceLocation.withDefaultNamespace("ruined_portal_nether")));
        assertEquals(TradeMapMarkerIcon.UNKNOWN_STRUCTURE,
            TradeMapMarkerIcon.forStructure(ResourceLocation.parse("example:village_savanna")));
        assertEquals(TradeMapMarkerIcon.UNKNOWN_STRUCTURE,
            TradeMapMarkerIcon.forStructure(ResourceLocation.parse("example:lighthouse")));
    }
}
