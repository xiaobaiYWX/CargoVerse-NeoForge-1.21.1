package cn.or15.cargoverse.cargo.data;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ItemCargoPresentationCatalogTest {
    @Test
    void duplicateChunkAbortsPendingSnapshotAndKeepsLastCompleteCatalog() {
        var catalog = new ItemCargoPresentationCatalog();
        catalog.receive(Map.of("test:stable", new ItemCargoPresentation("Stable", null)), true, true);
        catalog.receive(Map.of("test:next", new ItemCargoPresentation("Next", null)), true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(
            Map.of("test:next", new ItemCargoPresentation("Overwrite", null)), false, true));
        catalog.receive(Map.of("test:late", new ItemCargoPresentation("Late", null)), false, true);
        assertEquals("Stable", catalog.displayName("test:stable"));
        assertEquals("test:next", catalog.displayName("test:next"));
        assertEquals("test:late", catalog.displayName("test:late"));
        catalog.receive(Map.of("test:valid", new ItemCargoPresentation("Valid", null)), true, true);
        assertEquals("Valid", catalog.displayName("test:valid"));
        assertEquals("test:stable", catalog.displayName("test:stable"));
    }

    @Test
    void totalLimitRejectsContinuationBeforePublishingOrRetainingTheDraft() {
        var catalog = new ItemCargoPresentationCatalog();
        catalog.receive(Map.of("test:stable", new ItemCargoPresentation("Stable", null)), true, true);
        var maximum = new java.util.LinkedHashMap<String, ItemCargoPresentation>();
        for (int index=0; index<ItemCargoPresentationCatalog.MAX_GOODS; index++)
            maximum.put("test:item_"+index, new ItemCargoPresentation("Item", null));
        catalog.receive(maximum, true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(
            Map.of("test:overflow",new ItemCargoPresentation("Overflow",null)),false,true));
        catalog.receive(Map.of(),false,true);
        assertEquals("Stable",catalog.displayName("test:stable"));
        assertEquals("test:item_0",catalog.displayName("test:item_0"));
    }

    @Test
    void publishesCompleteCatalogAndRemovesDeletedGoodsOnReload() {
        ItemCargoPresentationCatalog catalog = new ItemCargoPresentationCatalog();
        String a = "a:raw_resource/ore", b = "b:raw_resource/ore";
        catalog.receive(Map.of(a, new ItemCargoPresentation("A ore", null)), true, true);
        catalog.receive(Map.of(b, new ItemCargoPresentation("B ore", null)), true, false);
        assertEquals("A ore", catalog.displayName(a));
        assertEquals(b, catalog.displayName(b));
        catalog.receive(Map.of(), false, true);
        assertEquals(a, catalog.displayName(a));
        assertEquals("B ore", catalog.displayName(b));
        catalog.receive(Map.of(), true, true);
        assertEquals(b, catalog.displayName(b));
    }

    @Test
    void logoutDiscardsBothPublishedAndPendingData() {
        ItemCargoPresentationCatalog catalog = new ItemCargoPresentationCatalog();
        String id = "addon:agriculture/rice";
        catalog.receive(Map.of(id, new ItemCargoPresentation("Rice", null)), true, true);
        catalog.receive(Map.of(id, new ItemCargoPresentation("New Rice", null)), true, false);
        catalog.clear();
        catalog.receive(Map.of(id, new ItemCargoPresentation("Stale packet", null)), false, true);
        assertEquals(id, catalog.displayName(id));
    }

    @Test
    void publishesIconsAtomicallyAndDropsRemovedIconsAndPendingLogoutData() {
        var catalog = new ItemCargoPresentationCatalog();
        String id = "addon:agriculture/rice";
        var oldIcon = net.minecraft.resources.ResourceLocation.parse("addon:textures/gui/rice.png");
        var newIcon = net.minecraft.resources.ResourceLocation.parse("other:textures/gui/rice.png");
        catalog.receive(Map.of(id, new ItemCargoPresentation("Rice", oldIcon)), true, true);
        catalog.receive(Map.of(id, new ItemCargoPresentation("New rice", newIcon)), true, false);
        assertEquals(oldIcon, catalog.icon(id));
        assertEquals("Rice", catalog.displayName(id));
        catalog.receive(Map.of(), false, true);
        assertEquals(newIcon, catalog.icon(id));
        assertEquals("New rice", catalog.displayName(id));
        catalog.receive(Map.of(id, new ItemCargoPresentation("Rice without icon", null)), true, true);
        assertNull(catalog.icon(id));
        catalog.receive(Map.of(id, new ItemCargoPresentation("Rice", oldIcon)), true, true);
        catalog.receive(Map.of(), true, true);
        assertNull(catalog.icon(id));
        catalog.receive(Map.of(id, new ItemCargoPresentation("Pending rice", newIcon)), true, false);
        catalog.clear();
        catalog.receive(Map.of(), false, true);
        assertNull(catalog.icon(id));
        assertEquals(id, catalog.displayName(id));
    }
}
