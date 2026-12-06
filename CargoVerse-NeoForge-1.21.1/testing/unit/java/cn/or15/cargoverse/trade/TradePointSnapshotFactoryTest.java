package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointSnapshotFactoryTest {
    @Test void snapshotListsAcquisitionsAndBothFiniteAndUnlimitedSales() {
        var catalog = new TradePointResourceCatalog(List.of(
            new TradePointResourceCatalog.SaleEntry("ore", id(ORE), true, 50, 100, 2),
            new TradePointResourceCatalog.SaleEntry("wood", id(WOOD), false, 0, 0, 0)),
            List.of(new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD))));
        var state = TradePointState.initial("port", 0, definition(), catalog)
            .withOutputInventory(Map.of(ORE, 17D));
        var snapshot = TradePointSnapshotFactory.create(definition(), state, 100);
        assertEquals(List.of(FOOD), snapshot.acquisitionGoods());
        assertEquals(2, snapshot.outputCargoUnitsEntries().size());
        var ore = snapshot.outputCargoUnitsEntries().get(0);
        assertFalse(ore.unlimited());
        assertEquals(17, ore.supply());
        assertEquals(100, ore.maxSupply());
        assertTrue(snapshot.outputCargoUnitsEntries().get(1).unlimited());
    }
}
