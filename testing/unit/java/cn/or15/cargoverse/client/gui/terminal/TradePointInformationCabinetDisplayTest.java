package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.client.gui.instrument.StatusLight;
import cn.or15.cargoverse.client.worldui.terminal.TradePointInformationCabinetViewState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointInformationCabinetDisplayTest {
    @Test
    void prosperityGridShowsReachedIconsAndOnlyLightsCurrentLevel() {
        for (int level = 0;
             level < TradePointInformationCabinetDisplay.PROSPERITY_LEVEL_COUNT;
             level++) {
            assertEquals(level <= 2,
                TradePointInformationCabinetDisplay.prosperityIconVisible(level, 2));
            assertEquals(level == 2 ? StatusLight.State.GREEN : StatusLight.State.OFF,
                TradePointInformationCabinetDisplay.prosperityLightState(level, 2));
        }
    }

    @Test
    void tradeValueFitsTheSixFlapReadout() {
        assertEquals("0", TradePointInformationCabinetDisplay.tradeValueText(-1L));
        assertEquals("9,876", TradePointInformationCabinetDisplay.tradeValueText(9_876L));
        assertEquals("99999+", TradePointInformationCabinetDisplay.tradeValueText(100_000L));
        assertEquals(TradePointInformationCabinetDisplay.TRADE_VALUE_SLOTS,
            TradePointInformationCabinetDisplay.tradeValueText(100_000L).length());
    }

    @Test
    void viewStateClampsTradeValueAndCountdown() {
        TradePointInformationCabinetViewState state =
            new TradePointInformationCabinetViewState(3L, true,
                " 云端农场 ", 9,
                -4L, -20L, 42L);

        assertEquals("云端农场", state.displayName());
        assertEquals(5, state.prosperityLevel());
        assertEquals(0L, state.currentDayTradeValue());
        assertEquals(0L, state.remainingTicks());
        assertEquals(42L, state.animationKey());
        assertTrue(TradePointInformationCabinetDisplay.prosperityIconVisible(5, 9));
        assertFalse(TradePointInformationCabinetDisplay.prosperityIconVisible(6, 9));
    }
}
