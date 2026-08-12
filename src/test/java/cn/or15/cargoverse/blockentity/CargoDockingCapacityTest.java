package cn.or15.cargoverse.blockentity;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDockingCapacityTest {
    @Test
    void capacityScalesLinearlyWithValidConnectorCount() {
        Vector3d linearImpulse = new Vector3d(100.0D, 0.0D, 0.0D);
        Vector3d angularImpulse = new Vector3d();
        CargoDockingCapacity.Load one = CargoDockingCapacity.evaluate(
            linearImpulse, angularImpulse, 0.01D, 1, 10_000.0D, 10_000.0D);
        CargoDockingCapacity.Load two = CargoDockingCapacity.evaluate(
            linearImpulse, angularImpulse, 0.01D, 2, 10_000.0D, 10_000.0D);
        assertEquals(1.0D, one.ratio(), 1.0E-9D);
        assertEquals(0.5D, two.ratio(), 1.0E-9D);
        assertTrue(one.overloaded());
        assertFalse(two.overloaded());
    }

    @Test
    void impulseNormalizationIsIndependentOfSubstepDuration() {
        CargoDockingCapacity.Load shortStep = CargoDockingCapacity.evaluate(
            new Vector3d(50.0D, 0.0D, 0.0D), new Vector3d(),
            0.005D, 1, 20_000.0D, 20_000.0D);
        CargoDockingCapacity.Load longStep = CargoDockingCapacity.evaluate(
            new Vector3d(100.0D, 0.0D, 0.0D), new Vector3d(),
            0.01D, 1, 20_000.0D, 20_000.0D);
        assertEquals(shortStep.ratio(), longStep.ratio(), 1.0E-9D);
    }

    @Test
    void linearAndAngularLoadsRemainSeparate() {
        CargoDockingCapacity.Load load = CargoDockingCapacity.evaluate(
            new Vector3d(20.0D, 0.0D, 0.0D), new Vector3d(0.0D, 80.0D, 0.0D),
            0.01D, 2, 10_000.0D, 5_000.0D);
        assertEquals(0.8D, load.ratio(), 1.0E-9D);
        assertFalse(load.overloaded());
    }

    @Test
    void invalidInputsNeverTriggerBreakage() {
        CargoDockingCapacity.Load load = CargoDockingCapacity.evaluate(
            new Vector3d(Double.NaN, 0.0D, 0.0D), new Vector3d(),
            0.01D, 1, 1.0D, 1.0D);
        assertFalse(load.valid());
        assertFalse(load.overloaded());
    }
}
