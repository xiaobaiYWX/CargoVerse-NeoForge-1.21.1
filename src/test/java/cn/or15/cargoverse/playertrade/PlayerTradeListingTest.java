package cn.or15.cargoverse.playertrade;
import cn.or15.cargoverse.playertrade.item.ItemTradeOffer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeListingTest {
    @Test void tradingIsLimitedByActualStockAndPhysicalCapacityOnly() {
        var row = new PlayerTradeListing("minecraft:iron_ingot", 800, 30000, 8000, 9000, true, true);
        assertEquals(800, row.sellableUnits());
        assertEquals(29200, row.purchasableUnits());
        assertEquals(9000, row.salePrice());
        assertEquals(8000, row.purchasePrice());
        assertEquals(0, new ItemTradeOffer(3, 7, true, true).purchasable(80, 0));
        assertEquals(9000, new ItemTradeOffer(3, 7, true, true).purchasable(80, 9000));
    }
    @Test void delistingOneModeClearsOnlyItsPriceAndPreservesOtherModeAndStock() {
        var row = new PlayerTradeListing("minecraft:iron_ingot", 20, 64, 3, 7, true, true);
        var sale = row.withSaleOffer(999, false);
        assertFalse(sale.salesEnabled()); assertEquals(0, sale.salePrice());
        assertTrue(sale.purchasesEnabled()); assertEquals(3, sale.purchasePrice());
        assertEquals(20, sale.units()); assertEquals(44, sale.purchasableUnits());
        var purchase = row.withPurchaseOffer(999, false);
        assertFalse(purchase.purchasesEnabled()); assertEquals(0, purchase.purchasePrice());
        assertTrue(purchase.salesEnabled()); assertEquals(7, purchase.salePrice());
        assertEquals(20, purchase.sellableUnits());
    }
    @Test void zeroPriceIsNotTheSameAsDisabledAndStockCannotGoNegative() {
        var row = PlayerTradeListing.defaults("minecraft:stone").withSaleOffer(0, true).withPurchaseOffer(0, true);
        assertTrue(row.salesEnabled()); assertTrue(row.purchasesEnabled());
        assertEquals(5001, row.deposit(5001).sellableUnits());
        assertThrows(IllegalArgumentException.class, () -> row.withdraw(1));
        assertThrows(IllegalArgumentException.class, () -> new ItemTradeOffer(-1, 0, true, true));
    }
    @Test void unconfiguredItemsHaveNoImplicitPriceOrEnabledTrade() {
        var row = PlayerTradeListing.defaults("minecraft:iron_ingot");
        assertEquals(0, row.purchasePrice()); assertEquals(0, row.salePrice());
        assertFalse(row.purchasesEnabled()); assertFalse(row.salesEnabled());
    }
}
