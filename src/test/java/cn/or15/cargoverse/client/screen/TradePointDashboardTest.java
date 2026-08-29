package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.ClientTerminalClock;
import cn.or15.cargoverse.client.gui.SegmentedTextureProgressBar;
import org.junit.jupiter.api.Test;

import static cn.or15.cargoverse.client.screen.TradePointScreenLayout.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointDashboardTest {
    @Test
    void metricsFormatRealValuesWithoutHardCodedExamples() {
        assertEquals("73%", TradePointDashboardValues.activityPercent(0.73));
        assertEquals("100%", TradePointDashboardValues.activityPercent(2));
        assertEquals("0%", TradePointDashboardValues.activityPercent(-2));
        assertEquals("0%", TradePointDashboardValues.activityPercent(Double.NaN));
        assertEquals("12,480", TradePointDashboardValues.tradeValue(12480));
        assertEquals("1,234.56", TradePointDashboardValues.tradeValue(1234.56));
        assertEquals("20.5", TradePointDashboardValues.tradeValue(20.5));
        assertEquals("0", TradePointDashboardValues.tradeValue(-1));
        assertEquals("0", TradePointDashboardValues.tradeValue(Double.NaN));
        assertEquals("0", TradePointDashboardValues.tradeValue(Double.POSITIVE_INFINITY));
    }

    @Test
    void countdownIsMinutesAndSecondsAndStopsAtZero() {
        assertEquals("21:03", ClientTerminalClock.formatTicks((21 * 60 + 3) * 20L));
        assertEquals("00:00", ClientTerminalClock.formatTicks(0));
        assertEquals("00:00", ClientTerminalClock.formatTicks(-1));
        assertEquals("60:00", ClientTerminalClock.formatTicks(72000));
    }

    @Test
    void fixedPanelsAlignAndStayInsideCanvas() {
        assertEquals(413, WIDTH);
        assertEquals(233, HEIGHT);
        assertEquals(TOP_X, COUNTDOWN_X);
        assertEquals(TOP_X + TOP_W, ACTIVITY_X + ACTIVITY_W);
        assertEquals(ACTIVITY_X, TRADE_VALUE_X);
        assertEquals(ACTIVITY_W, TRADE_VALUE_W);
        assertEquals(COUNTDOWN_Y + COUNTDOWN_H, TRADE_VALUE_Y + TRADE_VALUE_H);
        assertTrue(COUNTDOWN_X + COUNTDOWN_W < ACTIVITY_X);
        assertTrue(ACTIVITY_Y + ACTIVITY_H < TRADE_VALUE_Y);
        assertTrue(TOP_Y + TOP_H < COUNTDOWN_Y);
        assertTrue(COUNTDOWN_Y + COUNTDOWN_H < FOOTER_Y);
        assertTrue(FOOTER_Y + 18 < HEIGHT);
        assertTrue(70 + new SegmentedTextureProgressBar(20, 6, 11, 1).width() <= ACTIVITY_W - 10);
    }
}
