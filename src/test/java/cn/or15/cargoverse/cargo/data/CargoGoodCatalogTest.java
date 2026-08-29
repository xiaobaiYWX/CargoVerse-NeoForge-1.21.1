package cn.or15.cargoverse.cargo.data;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CargoGoodCatalogTest {
    @Test
    void publishesCompleteCatalogAndRemovesDeletedGoodsOnReload() {
        CargoGoodCatalog catalog = new CargoGoodCatalog();
        String a = "a:raw_resource/ore", b = "b:raw_resource/ore";
        catalog.receive(Map.of(a, new CargoGoodPresentation("A ore", null)), true, true);
        catalog.receive(Map.of(b, new CargoGoodPresentation("B ore", null)), true, false);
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
        CargoGoodCatalog catalog = new CargoGoodCatalog();
        String id = "addon:agriculture/rice";
        catalog.receive(Map.of(id, new CargoGoodPresentation("Rice", null)), true, true);
        catalog.receive(Map.of(id, new CargoGoodPresentation("New Rice", null)), true, false);
        catalog.clear();
        catalog.receive(Map.of(id, new CargoGoodPresentation("Stale packet", null)), false, true);
        assertEquals(id, catalog.displayName(id));
    }

    @Test
    void publishesIconsAtomicallyAndDropsRemovedIconsAndPendingLogoutData() {
        var catalog = new CargoGoodCatalog();
        String id = "addon:agriculture/rice";
        var oldIcon = net.minecraft.resources.ResourceLocation.parse("addon:textures/gui/rice.png");
        var newIcon = net.minecraft.resources.ResourceLocation.parse("other:textures/gui/rice.png");
        catalog.receive(Map.of(id, new CargoGoodPresentation("Rice", oldIcon)), true, true);
        catalog.receive(Map.of(id, new CargoGoodPresentation("New rice", newIcon)), true, false);
        assertEquals(oldIcon, catalog.icon(id));
        assertEquals("Rice", catalog.displayName(id));
        catalog.receive(Map.of(), false, true);
        assertEquals(newIcon, catalog.icon(id));
        assertEquals("New rice", catalog.displayName(id));
        catalog.receive(Map.of(id, new CargoGoodPresentation("Rice without icon", null)), true, true);
        assertNull(catalog.icon(id));
        catalog.receive(Map.of(id, new CargoGoodPresentation("Rice", oldIcon)), true, true);
        catalog.receive(Map.of(), true, true);
        assertNull(catalog.icon(id));
        catalog.receive(Map.of(id, new CargoGoodPresentation("Pending rice", newIcon)), true, false);
        catalog.clear();
        catalog.receive(Map.of(), false, true);
        assertNull(catalog.icon(id));
        assertEquals(id, catalog.displayName(id));
    }
}
