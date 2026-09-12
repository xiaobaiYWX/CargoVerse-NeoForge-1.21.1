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
            .withInventories(Map.of(FOOD, 8D), Map.of(ORE, 155D));
        var recovered = TradePointInventoryService.recover(state, 3);
        assertEquals(160D, recovered.outputs().get(ORE));
        assertEquals(0D, recovered.inputs().get(FOOD));
    }
    @Test void stocklessListingsCreateNoInventory() {
        var value = new TradePointResourceCatalog(
            List.of(new TradePointResourceCatalog.SaleEntry("wood", id(WOOD), false, 0, 0, 0)),
            List.of(new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD), false, 0, 0, 0, true)));
        var state = TradePointState.initial("port", 0, definition(), value);
        assertTrue(state.inputsCargoUnits().isEmpty());
        assertTrue(state.outputCargoUnits().isEmpty());
        assertEquals(Double.MAX_VALUE, TradePointInventoryService.availableSaleUnits(state, WOOD));
    }
    @Test void manufacturingConsumptionRemainsAtomicForTrackedAcquisitionStock() {
        var state = TradePointState.initial("port", 0, definition(), catalog())
            .withInventories(Map.of(FOOD, 10D), Map.of(ORE, 0D));
        assertEquals(7.5D, TradePointInventoryService.applyInputConsumption(state, Map.of(FOOD, 2.5D))
            .inputsCargoUnits().get(FOOD));
        assertNull(TradePointInventoryService.applyInputConsumption(state, Map.of(FOOD, 10.1D)));
    }
}
