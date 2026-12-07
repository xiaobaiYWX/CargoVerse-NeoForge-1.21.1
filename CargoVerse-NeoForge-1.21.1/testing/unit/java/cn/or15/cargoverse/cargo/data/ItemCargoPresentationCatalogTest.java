package cn.or15.cargoverse.cargo.data;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ItemCargoPresentationCatalogTest {
    @Test
    void duplicateChunkAbortsPendingSnapshotAndKeepsLastCompleteCatalog() {
        var catalog = new ItemCargoPresentationCatalog();
        catalog.receive(Map.of("test:stable", new ItemCargoPresentation(Component.literal("Stable"), null)), true, true);
        catalog.receive(Map.of("test:next", new ItemCargoPresentation(Component.literal("Next"), null)), true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(
            Map.of("test:next", new ItemCargoPresentation(Component.literal("Overwrite"), null)), false, true));
        catalog.receive(Map.of("test:late", new ItemCargoPresentation(Component.literal("Late"), null)), false, true);
        assertEquals(Component.literal("Stable"), catalog.displayName("test:stable"));
        assertNull(catalog.displayName("test:next"));
        assertNull(catalog.displayName("test:late"));
        catalog.receive(Map.of("test:valid", new ItemCargoPresentation(Component.literal("Valid"), null)), true, true);
        assertEquals(Component.literal("Valid"), catalog.displayName("test:valid"));
        assertNull(catalog.displayName("test:stable"));
    }

    @Test
    void totalLimitRejectsContinuationBeforePublishingOrRetainingTheDraft() {
        var catalog = new ItemCargoPresentationCatalog();
        catalog.receive(Map.of("test:stable", new ItemCargoPresentation(Component.literal("Stable"), null)), true, true);
        var maximum = new java.util.LinkedHashMap<String, ItemCargoPresentation>();
        for (int index=0; index<ItemCargoPresentationCatalog.MAX_GOODS; index++)
            maximum.put("test:item_"+index, new ItemCargoPresentation(Component.literal("Item"), null));
        catalog.receive(maximum, true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(
            Map.of("test:overflow",new ItemCargoPresentation(Component.literal("Overflow"),null)),false,true));
        catalog.receive(Map.of(),false,true);
        assertEquals(Component.literal("Stable"),catalog.displayName("test:stable"));
        assertNull(catalog.displayName("test:item_0"));
    }

    @Test
    void publishesCompleteCatalogAndRemovesDeletedGoodsOnReload() {
        ItemCargoPresentationCatalog catalog = new ItemCargoPresentationCatalog();
        String a = "a:raw_resource/ore", b = "b:raw_resource/ore";
        catalog.receive(Map.of(a, new ItemCargoPresentation(Component.literal("A ore"), null)), true, true);
        catalog.receive(Map.of(b, new ItemCargoPresentation(Component.literal("B ore"), null)), true, false);
        assertEquals(Component.literal("A ore"), catalog.displayName(a));
        assertNull(catalog.displayName(b));
        catalog.receive(Map.of(), false, true);
        assertNull(catalog.displayName(a));
        assertEquals(Component.literal("B ore"), catalog.displayName(b));
        catalog.receive(Map.of(), true, true);
        assertNull(catalog.displayName(b));
    }

    @Test
    void logoutDiscardsBothPublishedAndPendingData() {
        ItemCargoPresentationCatalog catalog = new ItemCargoPresentationCatalog();
        String id = "addon:agriculture/rice";
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("Rice"), null)), true, true);
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("New Rice"), null)), true, false);
        catalog.clear();
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("Stale packet"), null)), false, true);
        assertNull(catalog.displayName(id));
    }

    @Test
    void publishesIconsAtomicallyAndDropsRemovedIconsAndPendingLogoutData() {
        var catalog = new ItemCargoPresentationCatalog();
        String id = "addon:agriculture/rice";
        var oldIcon = net.minecraft.resources.ResourceLocation.parse("addon:textures/gui/rice.png");
        var newIcon = net.minecraft.resources.ResourceLocation.parse("other:textures/gui/rice.png");
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("Rice"), oldIcon)), true, true);
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("New rice"), newIcon)), true, false);
        assertEquals(oldIcon, catalog.icon(id));
        assertEquals(Component.literal("Rice"), catalog.displayName(id));
        catalog.receive(Map.of(), false, true);
        assertEquals(newIcon, catalog.icon(id));
        assertEquals(Component.literal("New rice"), catalog.displayName(id));
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("Rice without icon"), null)), true, true);
        assertNull(catalog.icon(id));
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("Rice"), oldIcon)), true, true);
        catalog.receive(Map.of(), true, true);
        assertNull(catalog.icon(id));
        catalog.receive(Map.of(id, new ItemCargoPresentation(Component.literal("Pending rice"), newIcon)), true, false);
        catalog.clear();
        catalog.receive(Map.of(), false, true);
        assertNull(catalog.icon(id));
        assertNull(catalog.displayName(id));
    }
}
