package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class StatusLightTest {
    @Test
    void labelWidthOnlyAddsSpacingWhenTextIsPresent() {
        assertEquals(8.0D, StatusLight.nativeWidth(0.0D));
        assertEquals(30.0D, StatusLight.nativeWidth(20.0D));
    }

    @Test
    void onlyActiveLightsUseTheSharedFlicker() {
        long firstFrame = 0L;
        long secondFrame = 33_333_333L;

        assertEquals(0xFFFFFFFF,
            StatusLight.lightTint(StatusLight.State.OFF, firstFrame));
        assertEquals(0xFFFFFFFF,
            StatusLight.lightTint(StatusLight.State.OFF, secondFrame));
        for (StatusLight.State state : new StatusLight.State[]{
            StatusLight.State.GREEN, StatusLight.State.YELLOW, StatusLight.State.RED}) {
            assertNotEquals(StatusLight.lightTint(state, firstFrame),
                StatusLight.lightTint(state, secondFrame));
        }
    }
}
