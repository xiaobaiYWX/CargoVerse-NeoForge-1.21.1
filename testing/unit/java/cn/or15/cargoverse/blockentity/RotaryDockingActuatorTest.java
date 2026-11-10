package cn.or15.cargoverse.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RotaryDockingActuatorTest {
    @Test
    void integratesSignedRpmAsTurnsAndClampsTheStroke() {
        RotaryDockingActuator actuator = new RotaryDockingActuator(2.0D);

        for (int tick = 0; tick < 40; tick++) actuator.update(60.0F);
        assertTrue(actuator.fullyEngaged());
        assertEquals(1.0D, actuator.progress(), 1.0E-9D);

        actuator.update(120.0F);
        assertEquals(1.0D, actuator.progress(), 1.0E-9D);

        for (int tick = 0; tick < 20; tick++) actuator.update(-120.0F);
        assertTrue(actuator.fullyReleased());
        assertEquals(0.0D, actuator.progress(), 1.0E-9D);
    }

    @Test
    void zeroSpeedPausesAPartialStroke() {
        RotaryDockingActuator actuator = new RotaryDockingActuator(2.0D);
        for (int tick = 0; tick < 10; tick++) actuator.update(60.0F);
        double partial = actuator.progress();

        actuator.update(0.0F);

        assertEquals(partial, actuator.progress(), 1.0E-9D);
        assertFalse(actuator.fullyEngaged());
        assertFalse(actuator.fullyReleased());
    }

    @Test
    void defaultStrokeKeepsAUsefulSearchWindowAtMaximumRpm() {
        RotaryDockingActuator actuator = new RotaryDockingActuator();

        for (int tick = 0; tick < 12; tick++) actuator.update(256.0F);
        assertFalse(actuator.fullyEngaged(),
            "The search stroke must outlast the twelve-tick temporary alignment");

        for (int tick = 12; tick < 19; tick++) actuator.update(256.0F);
        assertTrue(actuator.fullyEngaged());
    }
}
