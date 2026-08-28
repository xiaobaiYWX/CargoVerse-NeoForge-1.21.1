package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.shop.ShopDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopTerminalCatalogTest {
    @Test
    void growsOnlyWhenCapacityOrProsperityAllowsIt() {
        ShopTerminalCatalog catalog = new ShopTerminalCatalog();
        ShopDefinition definition = definition(
            commodity("grain", 0, 2),
            commodity("cargoverse:raw_resource/ore", 0, 1),
            commodity("cargoverse:machinery/machinery", 3, 1)
        );

        assertTrue(catalog.synchronize(definition, true, 0, 2, BlockPos.ZERO));
        assertEquals(2, catalog.visibleCommodityIds().size());
        assertFalse(catalog.visibleCommodityIds().contains("cargoverse:machinery/machinery"));
        assertFalse(catalog.synchronize(definition, true, 10, 2, BlockPos.ZERO));
        assertTrue(catalog.synchronize(definition, true, 10, 3, BlockPos.ZERO));
        assertTrue(catalog.visibleCommodityIds().contains("cargoverse:machinery/machinery"));
    }

    @Test
    void removesEntriesNoLongerPresentInDefinition() {
        ShopTerminalCatalog catalog = new ShopTerminalCatalog();
        ShopDefinition original = definition(commodity("grain", 0, 1), commodity("cargoverse:raw_resource/ore", 0, 1));
        catalog.synchronize(original, true, 0, 2, BlockPos.ZERO);

        assertTrue(catalog.synchronize(definition(commodity("grain", 0, 1)), true, 0, 2, BlockPos.ZERO));
        assertEquals(List.of("grain"), catalog.visibleCommodityIds());
    }

    private static ShopDefinition definition(ShopDefinition.Commodity... commodities) {
        return new ShopDefinition(ResourceLocation.fromNamespaceAndPath("cargoverse", "test"),
            new int[]{2, 3}, List.of(commodities));
    }

    private static ShopDefinition.Commodity commodity(String id, double prosperity, int weight) {
        return new ShopDefinition.Commodity(id, "minecraft:stone", "cargoverse:raw_resource/ore", id, 1, 1,
            10, "minecraft:emerald", "S", prosperity, weight);
    }
}
