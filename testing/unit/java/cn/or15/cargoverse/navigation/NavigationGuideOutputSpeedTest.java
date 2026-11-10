package cn.or15.cargoverse.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationGuideOutputSpeedTest {
    @Test void signedIntegerStepsAreSymmetricAndLimitedTo256AndAvailableInput() {
        for (float demand : new float[]{0, 0.1F, 0.49F, 0.5F, 1, 12.1F, 63.9F, 255.9F, 400}) {
            int output = NavigationGuideOutputSpeed.quantize(demand, 400);
            assertTrue(output >= 0 && output <= 256);
            assertEquals(-output, NavigationGuideOutputSpeed.quantize(-demand, -400));
        }
        assertEquals(64, NavigationGuideOutputSpeed.quantize(256, -64));
        assertEquals(64, NavigationGuideOutputSpeed.quantize(64.8F, 64.8F));
        assertEquals(0, NavigationGuideOutputSpeed.quantize(0.8F, 0.8F));
    }

    @Test void floatNoiseInOneRpmStepDoesNotChangeTheCreateTransmissionRatio() {
        float ratio = 10.0F / 64;
        for (float demand : new float[]{9.99F, 10.00001F, 10.1F, 10.49F}) {
            assertEquals(ratio, NavigationGuideOutputSpeed.quantize(demand, 64) / 64.0F);
        }
        assertEquals(11, NavigationGuideOutputSpeed.quantize(10.5F, 64));
        assertEquals(0, NavigationGuideOutputSpeed.quantize(0, 64));
        assertEquals(-10, NavigationGuideOutputSpeed.quantize(-10, 64));
    }

    @Test void invalidSpeedsStopAndMinimumDeadZoneStillTakesPriority() {
        assertEquals(0, NavigationGuideOutputSpeed.quantize(Float.NaN, 64));
        assertEquals(0, NavigationGuideOutputSpeed.quantize(64, Float.POSITIVE_INFINITY));
        var controller = new NavigationPidController();
        var settings = new NavigationPidSettings(100, 0, 0, 0.5);
        assertEquals(0, NavigationGuideOutputSpeed.quantize(controller.outputSpeed(64, true, 0.5, 0.05, settings), 64));
        assertEquals(64, NavigationGuideOutputSpeed.quantize(controller.outputSpeed(64, true, 0.51, 0.05, settings), 64));
    }
}
