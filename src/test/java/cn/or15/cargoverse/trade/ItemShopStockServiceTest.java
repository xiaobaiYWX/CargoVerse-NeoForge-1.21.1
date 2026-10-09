package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.shop.ItemShopDefinition;
import cn.or15.cargoverse.shop.ItemShopStockService;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemShopStockServiceTest {
    @Test
    void finiteStockIsSharedStateAndResetsOnNextTradeDay() {
        var offer = offer(ItemShopDefinition.Stock.limitedStock(10));
        TradePointState state = TradePointState.initial("port", 0,
            TradePointTestData.definition(), TradePointTestData.catalog())
            .withCurrentDayShopSales(Map.of(offer.id(), 7));

        assertEquals(3, ItemShopStockService.remaining(state, offer));
        assertTrue(ItemShopStockService.canPurchase(state, offer, 3));
        assertFalse(ItemShopStockService.canPurchase(state, offer, 4));

        TradePointState nextDay = TradePointDayProcessor.recover(state, 24_000,
            TradePointTestData.definition());
        assertTrue(nextDay.currentDayShopSales().isEmpty());
        assertEquals(10, ItemShopStockService.remaining(nextDay, offer));
    }

    @Test
    void unlimitedStockNeverCreatesAQuantityLimit() {
        var offer = offer(ItemShopDefinition.Stock.unlimitedStock());
        assertEquals(Integer.MAX_VALUE, ItemShopStockService.remaining(
            TradePointState.initial("port", 0, TradePointTestData.definition(),
                TradePointTestData.catalog()), offer));
    }

    private static ItemShopDefinition.Offer offer(
        ItemShopDefinition.Stock stock) {
        return new ItemShopDefinition.Offer("test_offer", 1.0D, 0,
            new ItemShopDefinition.Result(
                ResourceLocation.parse("minecraft:stone"), 1), 10.0D, stock);
    }
}
