package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import org.junit.jupiter.api.Test;

import java.util.List;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TradePointPricingServiceTest {
    @Test void resourceRuleMultiplierReplacesStationWideMultiplier() {
        var catalog = new TradePointResourceCatalog(List.of(
            new TradePointResourceCatalog.SaleEntry("ore", id(ORE), false,
                0, 0, 0, 0.8D)), List.of(
            new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD),
                false, 0, 1.2D)));
        var state = TradePointState.initial("port", 0, definition(), catalog);

        assertEquals(0.8D, TradePointPricingService.buyModifier(state,
            definition(), ORE));
        assertEquals(1.2D, TradePointPricingService.sellModifier(state,
            definition(), FOOD));
    }
}
