package cn.or15.cargoverse.cargo.data;

import static org.junit.jupiter.api.Assertions.*;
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
        catalog.receive(chunk(CargoClass.GENERAL_SUPPLIES, Map.of(WHEAT, CargoClass.AGRICULTURE)), true, false);
        assertNull(catalog.resolve(WHEAT));
        catalog.receive(chunk(CargoClass.GENERAL_SUPPLIES, Map.of(BREAD, CargoClass.FOOD)), false, true);
        assertEquals(CargoClass.AGRICULTURE, catalog.resolve(WHEAT));
        assertEquals(CargoClass.FOOD, catalog.resolve(BREAD));
        assertEquals(CargoClass.GENERAL_SUPPLIES, catalog.resolve(ResourceLocation.parse("addon:new_item")));
    }

    @Test void reloadAtomicallyReplacesRemovedItemsAndChangedDefault() {
        var catalog = new ItemCargoClassificationCatalog();
        catalog.receive(chunk(CargoClass.GENERAL_SUPPLIES, Map.of(WHEAT, CargoClass.AGRICULTURE)), true, true);
        catalog.receive(chunk(CargoClass.RAW_RESOURCE, Map.of()), true, false);
        assertEquals(CargoClass.AGRICULTURE, catalog.resolve(WHEAT));
        catalog.receive(chunk(CargoClass.RAW_RESOURCE, Map.of(BREAD, CargoClass.FOOD)), false, true);
        assertEquals(CargoClass.RAW_RESOURCE, catalog.resolve(WHEAT));
        assertEquals(CargoClass.FOOD, catalog.resolve(BREAD));
    }

    @Test void interruptedOrOutOfOrderSnapshotCannotLeakAcrossServers() {
        var catalog = new ItemCargoClassificationCatalog();
        var data = chunk(CargoClass.GENERAL_SUPPLIES, Map.of(WHEAT, CargoClass.AGRICULTURE));
        catalog.receive(data, false, true);
        assertNull(catalog.resolve(WHEAT));
        catalog.receive(data, true, true);
        catalog.receive(data, true, false);
        catalog.clear();
        catalog.receive(data, false, true);
        assertNull(catalog.resolve(WHEAT));
        catalog.receive(chunk(CargoClass.FOOD, Map.of()), true, true);
        assertEquals(CargoClass.FOOD, catalog.resolve(WHEAT));
    }

    @Test void rejectsDuplicatesOrMixedDefaultsWithoutReplacingTheLastGoodSnapshot() {
        var catalog = new ItemCargoClassificationCatalog();
        var data = chunk(CargoClass.GENERAL_SUPPLIES, Map.of(WHEAT, CargoClass.AGRICULTURE));
        catalog.receive(data, true, true);
        catalog.receive(data, true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(data, false, true));
        assertEquals(CargoClass.AGRICULTURE, catalog.resolve(WHEAT));
        catalog.receive(data, true, false);
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(chunk(CargoClass.FOOD, Map.of()), false, true));
        assertEquals(CargoClass.AGRICULTURE, catalog.resolve(WHEAT));
    }

    @Test void classificationsAreImmutableAndRejectInvalidEntries() {
        var entries = new java.util.HashMap<ResourceLocation, CargoClass>();
        entries.put(WHEAT, CargoClass.AGRICULTURE);
        var data = chunk(CargoClass.GENERAL_SUPPLIES, entries);
        entries.clear();
        assertEquals(CargoClass.AGRICULTURE, data.resolve(WHEAT));
        assertThrows(UnsupportedOperationException.class, () -> data.overrides().clear());
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.NONE, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.FOOD, Map.of(WHEAT, CargoClass.NONE)));
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.FOOD,
            Map.of(ResourceLocation.parse("minecraft:air"), CargoClass.FOOD)));
        assertThrows(IllegalArgumentException.class, () -> chunk(CargoClass.FOOD,
            Map.of(ResourceLocation.parse("test:" + "a".repeat(256)), CargoClass.FOOD)));
    }

    @Test void boundsTheTotalSnapshotAcrossChunks() {
        var catalog = new ItemCargoClassificationCatalog();
        for (int offset = 0; offset < ItemCargoClassifications.MAX_ITEMS; offset += 256) {
            var entries = new java.util.HashMap<ResourceLocation, CargoClass>();
            for (int i = offset; i < offset + 256; i++)
                entries.put(ResourceLocation.parse("test:item_" + i), CargoClass.RAW_RESOURCE);
            catalog.receive(chunk(CargoClass.GENERAL_SUPPLIES, entries), offset == 0, false);
        }
        assertThrows(IllegalArgumentException.class, () -> catalog.receive(
            chunk(CargoClass.GENERAL_SUPPLIES, Map.of(WHEAT, CargoClass.AGRICULTURE)), false, true));
        assertNull(catalog.resolve(WHEAT));
    }
}
