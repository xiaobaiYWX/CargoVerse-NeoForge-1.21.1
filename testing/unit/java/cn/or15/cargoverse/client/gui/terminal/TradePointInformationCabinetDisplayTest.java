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
        assertEquals("0", TradePointInformationCabinetDisplay.tradeValueText(-1.0D));
        assertEquals("9,876", TradePointInformationCabinetDisplay.tradeValueText(9_876.0D));
        assertEquals("99999+", TradePointInformationCabinetDisplay.tradeValueText(100_000.0D));
        assertEquals(TradePointInformationCabinetDisplay.TRADE_VALUE_SLOTS,
            TradePointInformationCabinetDisplay.tradeValueText(100_000.0D).length());
    }

    @Test
    void viewStateClampsActivityAndItsSignedChangeIndependently() {
        TradePointInformationCabinetViewState state =
            new TradePointInformationCabinetViewState(3L, true,
                " 云端农场 ", 9, 2.0D,
                -2.0D, -4.0D, -20L, 42L);

        assertEquals("云端农场", state.displayName());
        assertEquals(5, state.prosperityLevel());
        assertEquals(1.0D, state.activity());
        assertEquals(-1.0D, state.activityDelta());
        assertEquals(0.0D, state.currentDayTradeValue());
        assertEquals(0L, state.remainingTicks());
        assertEquals(42L, state.animationKey());
        assertTrue(TradePointInformationCabinetDisplay.prosperityIconVisible(5, 9));
        assertFalse(TradePointInformationCabinetDisplay.prosperityIconVisible(6, 9));
    }
}
