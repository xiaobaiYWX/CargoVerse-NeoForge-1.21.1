package cn.or15.cargoverse.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationPidControllerTest {
    private static float output(NavigationPidController controller, double angle, NavigationPidSettings settings) {
        return controller.outputSpeed(64, true, angle, 0.05, settings);
    }

    @Test void proportionalGainReplacesTheFixedFifteenDegreeRamp() {
        assertEquals(32, output(new NavigationPidController(), 10, new NavigationPidSettings(0.05, 0, 0, 0.5)));
        assertEquals(64, output(new NavigationPidController(), 10, new NavigationPidSettings(0.1, 0, 0, 0.5)));
        assertEquals(9.6F, output(new NavigationPidController(), 15, new NavigationPidSettings(0.01, 0, 0, 0.5)), 0.00001F);
        assertEquals(0, output(new NavigationPidController(), 90, new NavigationPidSettings(0, 0, 0, 0.5)));
    }

    @Test void configurableDeadZoneClearsHistoryAndDefaultsToOneAndAHalfDegrees() {
        var settings = new NavigationPidSettings(0.05, 0.1, 0.01, 0.5);
        var controller = new NavigationPidController();
        for (int tick = 0; tick < 10; tick++) output(controller, 3, settings);
        assertEquals(0, output(controller, 0.5, settings));
        assertEquals(output(new NavigationPidController(), 3, settings), output(controller, 3, settings));
        assertEquals(0, output(controller, -0.5, settings));
        assertEquals(0, output(controller, 1.5, NavigationPidSettings.DEFAULT));
        assertTrue(output(controller, 1.51, NavigationPidSettings.DEFAULT) > 0);
        assertEquals(0, output(controller, 9, new NavigationPidSettings(0.05, 0, 0, 10)));
    }

    @Test void integralAccumulatesBySecondsAndStopsAtSaturation() {
        var settings = new NavigationPidSettings(0, 0.1, 0, 0.5);
        var controller = new NavigationPidController();
        assertEquals(3.2F, output(controller, 10, settings), 0.00001F);
        assertEquals(6.4F, output(controller, 10, settings), 0.00001F);
        for (int tick = 0; tick < 10000; tick++) {
            assertTrue(output(controller, 10, settings) <= 64);
        }
        // Excess error was not stored, so opposite error immediately unwinds the integral.
        float unwinding = output(controller, -10, settings);
        assertTrue(unwinding >= 57 && unwinding <= 60.8F);
    }

    @Test void derivativeDampsApproachingTargetWithoutInitialKick() {
        var settings = new NavigationPidSettings(0.05, 0, 0.01, 0.5);
        var controller = new NavigationPidController();
        assertEquals(32, output(controller, 10, settings));
        float slowing = output(controller, 9, settings);
        assertTrue(slowing > 0 && slowing < 28.8F);
        float previous = slowing;
        for (int tick = 0; tick < 30; tick++) {
            float next = output(controller, 9, settings);
            assertTrue(next >= previous);
            previous = next;
        }
        assertEquals(28.8F, previous, 0.001F);
    }

    @Test void derivativeCanReverseToBrakeAndWrapsAtTheRear() {
        var settings = new NavigationPidSettings(0, 0, 0.01, 0.5);
        var controller = new NavigationPidController();
        assertEquals(0, output(controller, 10, settings));
        assertTrue(output(controller, 9, settings) < 0);
        controller.reset();
        output(controller, 179, settings);
        float crossing = output(controller, -179, settings);
        assertTrue(crossing > 0 && crossing < 10, "Rear crossing must use 2°, not -358°");
    }

    @Test void outputIsBoundedAndIndependentOfInputSignExceptExactRear() {
        var settings = new NavigationPidSettings(100, 100, 100, 0.5);
        for (double angle : new double[]{-179.999, -90, 90, 179.999}) {
            float positive = output(new NavigationPidController(), angle, settings);
            assertEquals(positive, new NavigationPidController().outputSpeed(-64, true, angle, 0.05, settings));
            assertTrue(Math.abs(positive) <= 64);
        }
        for (double angle : new double[]{-180, 180}) {
            assertEquals(-64, new NavigationPidController().outputSpeed(-64, true, angle, 0.05, settings));
            assertEquals(64, output(new NavigationPidController(), angle, settings));
        }
    }

    @Test void targetLossInputLossAndExplicitResetDiscardAccumulation() {
        var settings = new NavigationPidSettings(0.01, 0.1, 0.01, 0.5);
        var controller = new NavigationPidController();
        for (int mode = 0; mode < 3; mode++) {
            for (int tick = 0; tick < 5; tick++) output(controller, 3, settings);
            if (mode == 0) assertEquals(0, controller.outputSpeed(64, false, 3, 0.05, settings));
            if (mode == 1) assertEquals(0, controller.outputSpeed(0, true, 3, 0.05, settings));
            if (mode == 2) controller.reset();
            assertEquals(output(new NavigationPidController(), 3, settings), output(controller, 3, settings));
        }
    }

    @Test void invalidNumbersNeverReachTheOutput() {
        var controller = new NavigationPidController();
        assertEquals(0, controller.outputSpeed(Float.NaN, true, 90, 0.05, NavigationPidSettings.DEFAULT));
        assertEquals(0, controller.outputSpeed(64, true, Double.NaN, 0.05, NavigationPidSettings.DEFAULT));
        assertEquals(0, controller.outputSpeed(64, true, 90, 0, NavigationPidSettings.DEFAULT));
        assertEquals(0, controller.outputSpeed(64, true, 90, Double.POSITIVE_INFINITY, NavigationPidSettings.DEFAULT));
    }

    @Test void highInputIntegralSaturatesAtTheActual256RpmActuatorLimit() {
        var controller = new NavigationPidController();
        var settings = new NavigationPidSettings(0, 0.1, 0, 0.5);
        for (int tick = 0; tick < 100; tick++) {
            assertTrue(controller.outputSpeed(1024, true, 10, 0.05, settings) <= 256);
        }
        assertEquals(204.8F, controller.outputSpeed(1024, true, -10, 0.05, settings), 0.0001F);
    }

    @Test void settingsValidateFiniteGainsAndMinimumDeadZone() {
        assertThrows(IllegalArgumentException.class, () -> new NavigationPidSettings(0.1, 0, 0, 0.49));
        assertThrows(IllegalArgumentException.class, () -> new NavigationPidSettings(-0.1, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new NavigationPidSettings(0, Double.NaN, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new NavigationPidSettings(0, 0, Double.POSITIVE_INFINITY, 1));
        assertThrows(IllegalArgumentException.class, () -> new NavigationPidSettings(0, 0, 0, 181));
        assertThrows(IllegalArgumentException.class, () -> new NavigationPidSettings(101, 0, 0, 1));
        assertDoesNotThrow(() -> new NavigationPidSettings(100, 100, 100, 0.5));
    }

    @Test void settingsRoundTripAndOldOrCorruptStorageGetsDefaults() {
        var settings = new NavigationPidSettings(0.06, 0.005, 0.02, 0.5);
        assertEquals(settings, NavigationPidSettings.fromTag(settings.toTag()));
        assertEquals(NavigationPidSettings.DEFAULT, NavigationPidSettings.fromTag(new net.minecraft.nbt.CompoundTag()));
        var malformed = settings.toTag();
        malformed.putDouble("DeadZone", Double.NaN);
        assertEquals(NavigationPidSettings.DEFAULT, NavigationPidSettings.fromTag(malformed));
        malformed = settings.toTag();
        malformed.remove("I");
        assertEquals(NavigationPidSettings.DEFAULT, NavigationPidSettings.fromTag(malformed));
    }
}
