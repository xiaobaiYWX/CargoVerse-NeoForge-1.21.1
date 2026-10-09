package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import org.junit.jupiter.api.Test;

import java.util.List;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointAcquisitionLimitTest {
    @Test
    void limitedAcquisitionAccumulatesPerGoodAndResetsNextDay() {
        var catalog = new TradePointResourceCatalog(List.of(), List.of(
            new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD),
                true, 10)));
        var state = TradePointState.initial("port", 0, definition(), catalog);

        assertEquals(10, TradePointAcquisitionLimit.remaining(state, FOOD));
        state = TradePointTransactionService.applyCargoTrade(state,
            definition(), FOOD, 10, 60, 0, 6, true, 1);
        assertEquals(6, TradePointAcquisitionLimit.acquiredToday(state, FOOD));
        assertEquals(4, TradePointAcquisitionLimit.remaining(state, FOOD));
        assertTrue(TradePointAcquisitionLimit.accepts(state, FOOD, 4));
        assertFalse(TradePointAcquisitionLimit.accepts(state, FOOD, 5));

        TradePointState beforeRejectedTrade = state;
        assertThrows(IllegalStateException.class, () ->
            TradePointTransactionService.applyCargoTrade(beforeRejectedTrade,
                definition(), FOOD, 10, 50, 0, 5, true, 2));

        var nextDay = TradePointDayProcessor.recover(state, 24_000,
            definition());
        assertTrue(nextDay.currentDayAcquisitionUnits().isEmpty());
        assertEquals(10,
            TradePointAcquisitionLimit.remaining(nextDay, FOOD));
    }

    @Test
    void disabledAcquisitionLimitDoesNotCreateDailyState() {
        var state = TradePointState.initial("port", 0, definition(), catalog());
        assertEquals(Integer.MAX_VALUE,
            TradePointAcquisitionLimit.remaining(state, FOOD));
        state = TradePointTransactionService.applyCargoTrade(state,
            definition(), FOOD, 10, 10_000, 0, 1_000, true, 1);
        assertTrue(state.currentDayAcquisitionUnits().isEmpty());
    }
}
