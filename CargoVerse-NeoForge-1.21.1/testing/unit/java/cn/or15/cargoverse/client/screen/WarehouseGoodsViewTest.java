package cn.or15.cargoverse.client.screen;

import net.minecraft.network.chat.Component;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import java.util.List;
import org.junit.jupiter.api.Test;

class WarehouseGoodsViewTest {
    private static final PlayerWarehouseRow WHEAT = row("minecraft:wheat", "小麦", 12, 8, 3);
    private static final PlayerWarehouseRow BREAD = row("minecraft:bread", "面包", 30, 2, 9);
    private static final PlayerWarehouseRow CARROT = row("minecraft:carrot", "胡萝卜", 0, 1, 1);
    private static PlayerWarehouseRow row(String id, String name, int units, int buy, int sell) {
        return new PlayerWarehouseRow(id, units, 128, buy, sell, true, true, Component.literal(name));
    }
    private static List<PlayerWarehouseRow> query(String text, WarehouseGoodsView.Sort sort, boolean desc, boolean sale) {
        return WarehouseGoodsView.rows(List.of(WHEAT, BREAD, CARROT), text, sort, desc, sale,
            WarehouseGoodsView::name, id -> id.endsWith("wheat") ? "agriculture 农业物资" : "food 食品与食材");
    }
    @Test void saleEditorKeepsSoldOutOffersUntilDelisted() {
        assertEquals(3, query("", WarehouseGoodsView.Sort.NAME, false, true).size());
        assertEquals(List.of(CARROT), query("carrot", WarehouseGoodsView.Sort.NAME, false, true));
        var delisted = new PlayerWarehouseRow(CARROT.cargoGoodId(), 0, 128, 1, 0, true, false, CARROT.displayName());
        assertTrue(WarehouseGoodsView.rows(List.of(delisted), "", WarehouseGoodsView.Sort.NAME, false, true,
            WarehouseGoodsView::name, id -> "").isEmpty());
        assertEquals(2, query("", WarehouseGoodsView.Sort.NAME, false, false).size());
        assertTrue(query("carrot", WarehouseGoodsView.Sort.NAME, false, false).isEmpty());
    }
    @Test void searchesNamesIdsAndLocalizedOrRawClassWithCaseInsensitiveCombinedTerms() {
        for (String text : List.of("小麦", "MINECRAFT:WHEAT", "农业", "agriculture", "minecraft 农业"))
            assertEquals(List.of(WHEAT), query(text, WarehouseGoodsView.Sort.NAME, false, true), text);
        assertEquals(List.of(BREAD), query("FOOD", WarehouseGoodsView.Sort.NAME, false, false));
        assertTrue(query("面包 wheat", WarehouseGoodsView.Sort.NAME, false, true).isEmpty());
    }
    @Test void sortsByQuantityOrThePriceOfTheActiveMode() {
        assertEquals(List.of(BREAD, WHEAT, CARROT), query("", WarehouseGoodsView.Sort.QUANTITY, true, true));
        assertEquals(List.of(CARROT, WHEAT, BREAD), query("", WarehouseGoodsView.Sort.PRICE, false, true));
        assertEquals(List.of(BREAD, WHEAT), query("", WarehouseGoodsView.Sort.PRICE, false, false));
    }
    @Test void equalSortValuesUseStableIdentityTieBreakAndResultsAreImmutable() {
        var a = row("test:a", "Same", 1, 1, 1);
        var b = row("test:b", "Same", 1, 1, 1);
        var sorted = WarehouseGoodsView.rows(List.of(b, a), "", WarehouseGoodsView.Sort.NAME, true, true,
            WarehouseGoodsView::name, id -> "");
        assertEquals(List.of(a, b), sorted);
        assertThrows(UnsupportedOperationException.class, () -> sorted.clear());
    }
    @Test void gridHitTargetsExcludeGapsAndScrollingNeverExceedsTheLastRow() {
        for (int i = 0; i < 10; i++) {
            assertEquals(i, WarehouseInventoryLayout.hitCell(WarehouseInventoryLayout.x(i) + 1, WarehouseInventoryLayout.y(i) + 1));
            assertEquals(-1, WarehouseInventoryLayout.hitCell(WarehouseInventoryLayout.x(i) + 41, WarehouseInventoryLayout.y(i) + 1));
            assertEquals(i, WarehouseInventoryLayout.hitCell(WarehouseInventoryLayout.x(i) + 1, WarehouseInventoryLayout.y(i) + 47));
            assertEquals(-1, WarehouseInventoryLayout.hitCell(WarehouseInventoryLayout.x(i) + 1, WarehouseInventoryLayout.y(i) + 48));
        }
        assertEquals(0, WarehouseInventoryLayout.maxScrollRow(0));
        assertEquals(0, WarehouseInventoryLayout.maxScrollRow(10));
        assertEquals(1, WarehouseInventoryLayout.maxScrollRow(11));
        assertEquals(101, WarehouseInventoryLayout.maxScrollRow(512));
        for (String value : List.of("", "0", "123", "2147483647")) assertTrue(PlayerTradeInventoryScreen.validPrice(value));
        for (String value : List.of("-1", "1.2", "2147483648", "99999999999999999999", "１")) assertFalse(PlayerTradeInventoryScreen.validPrice(value));
    }
}
