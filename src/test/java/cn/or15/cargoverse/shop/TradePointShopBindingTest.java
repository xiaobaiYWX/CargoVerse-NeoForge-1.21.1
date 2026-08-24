package cn.or15.cargoverse.shop;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TradePointShopBindingTest {
    private static final ResourceLocation TRADE_POINT =
        ResourceLocation.fromNamespaceAndPath("cargoverse", "resource/test");

    @Test
    void parsesMirroredDefinitionPoolAndSelectsOnlyLoadableDefinitions() {
        TradePointShopBinding binding = TradePointShopBinding.fromJson(TRADE_POINT,
            JsonParser.parseString("""
                {
                  "definition_pool": [
                    {"id": "cargoverse:missing", "weight": 100},
                    {"id": "cargoverse:available", "weight": 1}
                  ]
                }
                """).getAsJsonObject());

        assertEquals(ResourceLocation.fromNamespaceAndPath("cargoverse", "available"),
            binding.select(42L, id -> id.getPath().equals("available")));
        assertNull(binding.select(42L, ignored -> false));
    }
}
