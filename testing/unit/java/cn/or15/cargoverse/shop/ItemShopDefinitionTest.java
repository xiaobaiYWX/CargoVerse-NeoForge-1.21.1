package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.trade.TradePointTestData;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemShopDefinitionTest {
    private static final ResourceLocation ID =
        ResourceLocation.parse("test:resource/general/shop");

    @Test
    void parsesDirectVoidBytePriceAndFiniteStock() {
        var shop = ItemShopDefinition.fromJson(ID, shopWithOffer(
            "42", "{\"type\":\"limited\",\"maximum\":12}"));

        var offer = shop.offers().getFirst();
        assertEquals(42.0D, offer.price());
        assertEquals(12, offer.stock().maximum());
        assertEquals(7, offer.stock().remaining(5));
    }

    @Test
    void parsesUnlimitedStock() {
        var shop = ItemShopDefinition.fromJson(ID, shopWithOffer(
            "1", "{\"type\":\"unlimited\"}"));

        assertTrue(shop.offers().getFirst().stock().unlimited());
        assertEquals(Integer.MAX_VALUE,
            shop.offers().getFirst().stock().remaining(Integer.MAX_VALUE));
    }

    @Test
    void rejectsLegacyCargoCostsAndCurrencyObject() {
        var legacy = shopWithOffer("1", "{\"type\":\"unlimited\"}");
        legacy.getAsJsonArray("offers").get(0).getAsJsonObject()
            .add("output_costs", TradePointTestData.json("{\"x\":[]}")
                .getAsJsonArray("x"));
        assertThrows(IllegalArgumentException.class,
            () -> ItemShopDefinition.fromJson(ID, legacy));

        assertThrows(IllegalArgumentException.class, () ->
            ItemShopDefinition.fromJson(ID, shopWithOffer(
                "{\"currency\":\"cargoverse:void_byte\",\"amount\":1}",
                "{\"type\":\"unlimited\"}")));
    }

    @Test
    void validatesStockShape() {
        assertThrows(IllegalArgumentException.class, () ->
            ItemShopDefinition.fromJson(ID, shopWithOffer("1",
                "{\"type\":\"limited\",\"maximum\":0}")));
        assertThrows(IllegalArgumentException.class, () ->
            ItemShopDefinition.fromJson(ID, shopWithOffer("1",
                "{\"type\":\"unlimited\",\"maximum\":1}")));
    }

    private static com.google.gson.JsonObject shopWithOffer(String price,
                                                             String stock) {
        return TradePointTestData.json("""
            {
              "schema_version":3,
              "display_name":"测试商店",
              "catalog":{"draw_count":1,"allow_duplicates":false},
              "offers":[{
                "id":"test_offer",
                "weight":1,
                "unlock_prosperity_level":0,
                "result":{"type":"item","item":"minecraft:stone","count":1},
                "price":%s,
                "stock":%s
              }]
            }
            """.formatted(price, stock));
    }
}
