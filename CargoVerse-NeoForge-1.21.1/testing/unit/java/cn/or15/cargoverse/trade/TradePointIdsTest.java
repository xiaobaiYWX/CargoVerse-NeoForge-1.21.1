package cn.or15.cargoverse.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradePointIdsTest {
    @Test
    void blankIdentifiersRemainUnboundInsteadOfFallingBackToDefault() {
        assertEquals("", TradePointIds.effective(null));
        assertEquals("", TradePointIds.effective("   "));
        assertEquals("station-uuid", TradePointIds.effective(" station-uuid "));
    }
}
