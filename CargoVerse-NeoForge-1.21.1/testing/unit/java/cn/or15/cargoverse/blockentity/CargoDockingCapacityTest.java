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
        CargoDockingCapacity.Sample one = evaluate(
            linearImpulse, angularImpulse, 0.01D, 1, 10_000.0D, 10_000.0D);
        CargoDockingCapacity.Sample two = evaluate(
            linearImpulse, angularImpulse, 0.01D, 2, 10_000.0D, 10_000.0D);
        assertEquals(1.0D, one.ratio(), 1.0E-9D);
        assertEquals(0.5D, two.ratio(), 1.0E-9D);
        assertTrue(one.valid());
        assertTrue(two.valid());
    }

    @Test
    void impulseNormalizationIsIndependentOfSubstepDuration() {
        CargoDockingCapacity.Sample shortStep = evaluate(
            new Vector3d(50.0D, 0.0D, 0.0D), new Vector3d(),
            0.005D, 1, 20_000.0D, 20_000.0D);
        CargoDockingCapacity.Sample longStep = evaluate(
            new Vector3d(100.0D, 0.0D, 0.0D), new Vector3d(),
            0.01D, 1, 20_000.0D, 20_000.0D);
        assertEquals(shortStep.ratio(), longStep.ratio(), 1.0E-9D);
    }

    @Test
    void linearAndAngularLoadsRemainSeparate() {
        CargoDockingCapacity.Sample load = evaluate(
            new Vector3d(20.0D, 0.0D, 0.0D), new Vector3d(0.0D, 80.0D, 0.0D),
            0.01D, 2, 10_000.0D, 5_000.0D);
        assertEquals(0.8D, load.ratio(), 1.0E-9D);
        assertEquals(2_000.0D, load.linearLoad(), 1.0E-9D);
        assertEquals(8_000.0D, load.angularLoad(), 1.0E-9D);
    }

    @Test
    void invalidSampleClearsPreviouslyReportedLoads() {
        CargoDockingCapacity.Sample load = evaluate(new Vector3d(100, 0, 0), new Vector3d(),
            0.01D, 1, 1.0D, 1.0D);
        assertTrue(load.valid());
        assertTrue(load.ratio() > 1.0D);
        CargoDockingCapacity.evaluateInto(
            new Vector3d(Double.NaN, 0.0D, 0.0D), new Vector3d(),
            0.01D, 1, 1.0D, 1.0D, load);
        assertFalse(load.valid());
        assertEquals(0.0D, load.linearLoad());
        assertEquals(0.0D, load.angularLoad());
        assertEquals(0.0D, load.ratio());
    }

    private static CargoDockingCapacity.Sample evaluate(Vector3d linearImpulse, Vector3d angularImpulse,
                                                        double timeStep, int connectorCount,
                                                        double linearCapacity, double angularCapacity) {
        var sample = new CargoDockingCapacity.Sample();
        CargoDockingCapacity.evaluateInto(linearImpulse, angularImpulse, timeStep, connectorCount,
            linearCapacity, angularCapacity, sample);
        return sample;
    }
}
