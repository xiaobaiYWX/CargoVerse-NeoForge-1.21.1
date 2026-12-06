package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointInventoryServiceTest {
    @Test void dailyChangesAreIndependentAndCapacityBounded() {
        var state = TradePointState.initial("port", 0, definition(), catalog())
            .withOutputInventory(Map.of(ORE, 155D));
        var recovered = TradePointInventoryService.recover(state, 3);
        assertEquals(160D, recovered.get(ORE));
    }
    @Test void stocklessListingsCreateNoInventory() {
        var value = new TradePointResourceCatalog(
            List.of(new TradePointResourceCatalog.SaleEntry("wood", id(WOOD), false, 0, 0, 0)),
            List.of(new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD))));
        var state = TradePointState.initial("port", 0, definition(), value);
        assertEquals(java.util.Set.of(FOOD), state.resourceCatalog().acquisitionGoods());
        assertTrue(state.outputCargoUnits().isEmpty());
        assertEquals(Double.MAX_VALUE, TradePointInventoryService.availableSaleUnits(state, WOOD));
    }
    @Test void repeatedAcquisitionsPreserveSalesAndAwardThroughput() {
        var state = TradePointState.initial("port", 0, definition(), catalog())
            .withOutputInventory(Map.of(ORE, 10D));
        for (int i = 0; i < 10; i++) {
            state = TradePointTransactionService.applyCargoTrade(state, definition(),
                FOOD, 975, 1_000, true, i + 1);
        }
        assertEquals(Map.of(ORE, 10D), state.outputCargoUnits());
        assertEquals(10_000, state.totalCargoBought());
        assertEquals(9_750, state.totalTradeValue());
        assertEquals(9_750, state.currentDayTradeValue());
        assertEquals(10_000, state.cargoGoodEconomy().get(FOOD).boughtCount());
        assertEquals(0, state.prosperityLevel());
        assertEquals(TradePointSupplyProgress.EMPTY, state.supply());
        assertTrue(state.resourceCatalog().acquisition(FOOD).isPresent());
        assertTrue(state.resourceCatalog().acquisition(WOOD).isEmpty());
        var settled = TradePointDayProcessor.recover(state, definition().ticksPerDay(), definition());
        assertEquals(0L, settled.currentDayTradeValue());
        assertEquals(9_750L, settled.totalTradeValue());
    }

    @Test void depletedOneOffSaleNeverRestocks() {
        var catalogue = new TradePointResourceCatalog(List.of(
            new TradePointResourceCatalog.SaleEntry("ore", id(ORE), true, 1, 1, 0)),
            List.of(new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD))));
        var state = TradePointState.initial("port", 0, definition(), catalogue)
            .withOutputInventory(Map.of(ORE, 0D));
        assertEquals(0D, TradePointInventoryService.recover(state, 100_000).get(ORE));
    }
}
