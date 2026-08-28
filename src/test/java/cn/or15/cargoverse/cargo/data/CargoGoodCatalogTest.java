package cn.or15.cargoverse.cargo.data;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CargoGoodCatalogTest {
    @Test
    void publishesCompleteCatalogAndRemovesDeletedGoodsOnReload() {
        CargoGoodCatalog catalog = new CargoGoodCatalog();
        String a = "a:raw_resource/ore", b = "b:raw_resource/ore";
        catalog.receive(Map.of(a, "A ore"), true, true);
        catalog.receive(Map.of(b, "B ore"), true, false);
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
        catalog.receive(Map.of(id, "Rice"), true, true);
        catalog.receive(Map.of(id, "New Rice"), true, false);
        catalog.clear();
        catalog.receive(Map.of(id, "Stale packet"), false, true);
        assertEquals(id, catalog.displayName(id));
    }
}
