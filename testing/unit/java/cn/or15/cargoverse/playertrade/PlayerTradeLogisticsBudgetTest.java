package cn.or15.cargoverse.playertrade;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeLogisticsBudgetTest {
    @Test void repeatedCallsAndConfigurationChangesCannotResetTheCurrentTick() {
        var budget = new PlayerTradeLogisticsBudget();
        budget.beginTick(10, 16);
        for (int i = 0; i < 16; i++) assertTrue(budget.take());
        budget.beginTick(10, 65536);
        assertFalse(budget.take());
        assertEquals(16, budget.used());
        assertEquals(0, budget.remaining());
        budget.beginTick(11, 32);
        assertEquals(16, budget.lastUsed());
        assertEquals(32, budget.remaining());
        assertTrue(budget.take());
        assertEquals(1, budget.used());
    }

    @Test void differentConsumersShareTheSameAllowance() {
        var budget = new PlayerTradeLogisticsBudget();
        budget.beginTick(20, 64);
        for (int i = 0; i < 40; i++) assertTrue(budget.take());
        budget.beginTick(20, 64);
        for (int i = 0; i < 24; i++) assertTrue(budget.take());
        assertFalse(budget.take());
        assertEquals(64, budget.used());
    }

    @Test void timingAggregatesAcrossSlicesButQueriesNeverResetIt() {
        var budget = new PlayerTradeLogisticsBudget();
        budget.beginTick(1, 64);
        budget.recordTime(100);
        budget.beginTick(1, 64);
        budget.recordTime(200);
        assertEquals(300, budget.tickNanos());
        budget.beginTick(2, 64);
        assertEquals(0, budget.tickNanos());
        assertEquals(300, budget.lastNanos());
        assertEquals(300, budget.peakNanos());
    }
}
