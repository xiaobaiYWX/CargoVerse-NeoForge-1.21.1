package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.shop.ShopDefinition;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopTerminalPricingTest {
    @Test
    void returnsBasePriceWithoutServerAndChecksProsperity() {
        ShopDefinition.Commodity commodity = new ShopDefinition.Commodity("cargoverse:raw_resource/ore", "minecraft:stone", "cargoverse:raw_resource/ore",
            "cargoverse:raw_resource/ore", 1, 2, 15, "minecraft:emerald", "S", 3, 1);
        ShopDefinition definition = new ShopDefinition(
            ResourceLocation.fromNamespaceAndPath("cargoverse", "test"), new int[]{3, 5}, List.of(commodity));
        ShopTerminalPricing pricing = new ShopTerminalPricing();

        assertEquals(15, pricing.resolvedPrice(null, "test:point", 0, definition));
        assertEquals(0, pricing.resolvedPrice(null, "test:point", 2, definition));
        assertFalse(ShopTerminalPricing.isProsperityUnlocked(commodity, 2));
        assertTrue(ShopTerminalPricing.isProsperityUnlocked(commodity, 3));
    }
}
