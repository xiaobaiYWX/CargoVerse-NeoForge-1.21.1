package cn.or15.cargoverse.cargo.data;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy;
import cn.or15.cargoverse.cargo.transport.ItemTransportMassTier;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemCargoClassificationCatalogTest {
    private static final ResourceLocation WHEAT = ResourceLocation.parse("minecraft:wheat");
    private static final ResourceLocation BREAD = ResourceLocation.parse("minecraft:bread");
    private static ItemCargoClassifications chunk(CargoClass fallback, Map<ResourceLocation, CargoClass> entries) {
        return new ItemCargoClassifications(fallback, entries);
    }

    @Test void waitsForACompleteServerSnapshotAndUsesItsDefault() {
        var catalog = new ItemCargoClassificationCatalog();
        assertNull(catalog.resolve(WHEAT));
        catalog.receive(chunk(CargoClass.SOLID, Map.of(WHEAT, CargoClass.LIVING)), true, false);
        assertNull(catalog.resolve(WHEAT));
        catalog.receive(chunk(CargoClass.SOLID, Map.of(BREAD, CargoClass.LIQUID)), false, true);
        assertEquals(CargoClass.LIVING, catalog.resolve(WHEAT));
        assertEquals(CargoClass.LIQUID, catalog.resolve(BREAD));
        assertEquals(CargoClass.SOLID, catalog.resolve(ResourceLocation.parse("addon:new_item")));
    }

    @Test void reloadAtomicallyReplacesRemovedItemsAndChangedDefault() {
        var catalog = new ItemCargoClassificationCatalog();
        catalog.receive(chunk(CargoClass.SOLID, Map.of(WHEAT, CargoClass.LIVING)), true, true);
        catalog.receive(chunk(CargoClass.LIVING, Map.of()), true, false);
        assertEquals(CargoClass.LIVING, catalog.resolve(WHEAT));
        catalog.receive(chunk(CargoClass.LIVING, Map.of(BREAD, CargoClass.LIQUID)), false, true);
        assertEquals(CargoClass.LIVING, catalog.resolve(WHEAT));
        assertEquals(CargoClass.LIQUID, catalog.resolve(BREAD));
    }

    @Test void replacedMassMetadataFallsBackOnlyAfterACompleteReload() {
        var catalog = new ItemCargoClassificationCatalog();
        var detail = new ItemCargoClassifications.Detail(ItemAdmissionPolicy.STANDARD, 0, ItemTransportMassTier.MEDIUM);
        assertNull(catalog.detail(WHEAT));
        catalog.receive(new ItemCargoClassifications(CargoClass.SOLID, Map.of(WHEAT, CargoClass.SOLID),
            Map.of(WHEAT, detail)), true, true);
        assertEquals(detail, catalog.detail(WHEAT));
        catalog.receive(chunk(CargoClass.SOLID, Map.of()), true, false);
        assertEquals(detail, catalog.detail(WHEAT));
        catalog.receive(chunk(CargoClass.SOLID, Map.of()), false, true);
        assertEquals(ItemCargoClassifications.Detail.DEFAULT, catalog.detail(WHEAT));
    }

    @Test void interruptedOrOutOfOrderSnapshotCannotLeakAcrossServers() {
        var catalog = new ItemCargoClassificationCatalog();
        var data = chunk(CargoClass.SOLID, Map.of(WHEAT, CargoClass.LIVING));
        catalog.receive(data, false, true);
        assertNull(catalog.resolve(WHEAT));
        catalog.receive(data, true, true);
        catalog.receive(data, true, false);
        catalog.clear();
        catalog.receive(data, false, true);
        assertNull(catalog.resolve(WHEAT));
        catalog.receive(chunk(CargoClass.LIQUID, Map.of()), true, true);
        assertEquals(CargoClass.LIQUID, catalog.resolve(WHEAT));
    }

    @Test void rejectsDuplicatesOrMixedDefaultsWithoutReplacingTheLastGoodSnapshot() {
        var catalog = new ItemCargoClassificationCatalog();
        var data = chunk(CargoClass.SOLID, Map.of(WHEAT, CargoClass.LIVING));
        catalog.receive(data, true, true);
        catalog.receive(data, true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(data, false, true));
        assertEquals(CargoClass.LIVING, catalog.resolve(WHEAT));
        catalog.receive(data, true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(chunk(CargoClass.LIQUID, Map.of()), false, true));
        assertEquals(CargoClass.LIVING, catalog.resolve(WHEAT));
    }

    @Test void classificationsAreImmutableAndRejectInvalidEntries() {
        var entries = new java.util.HashMap<ResourceLocation, CargoClass>();
        entries.put(WHEAT, CargoClass.LIVING);
        var data = chunk(CargoClass.SOLID, entries);
        entries.clear();
        assertEquals(CargoClass.LIVING, data.resolve(WHEAT));
        assertThrows(UnsupportedOperationException.class, () -> data.overrides().clear());
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.NONE, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.LIQUID, Map.of(WHEAT, CargoClass.NONE)));
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.LIQUID,
            Map.of(ResourceLocation.parse("minecraft:air"), CargoClass.LIQUID)));
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.LIQUID,
            Map.of(ResourceLocation.parse("test:" + "a".repeat(256)), CargoClass.LIQUID)));
    }

    @Test void boundsTheTotalSnapshotAcrossChunks() {
        var catalog = new ItemCargoClassificationCatalog();
        for (int offset = 0; offset < ItemCargoClassifications.MAX_ITEMS; offset += 256) {
            var entries = new java.util.HashMap<ResourceLocation, CargoClass>();
            for (int i = offset; i < offset + 256; i++)
                entries.put(ResourceLocation.parse("test:item_" + i), CargoClass.LIVING);
            catalog.receive(chunk(CargoClass.SOLID, entries), offset == 0, false);
        }
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(
            chunk(CargoClass.SOLID, Map.of(WHEAT, CargoClass.LIVING)), false, true));
        assertNull(catalog.resolve(WHEAT));
    }
}
