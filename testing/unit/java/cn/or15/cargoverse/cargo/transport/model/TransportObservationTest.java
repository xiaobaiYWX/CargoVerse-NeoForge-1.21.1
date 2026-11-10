package cn.or15.cargoverse.cargo.transport.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportImpactSampler.*;

class TransportObservationTest {
    private static final TransportCalibration K=TransportCalibration.DEFAULT;
    @Test void candidateEnvironmentMappingUsesExplicitBranches() {
        var e = K.environment();
        assertEquals(40, e.temperature(1, 0, false, false, null));
        assertEquals(50, e.temperature(1, 15, false, false, null));
        assertEquals(40, e.temperature(1, 15, true, false, null));
        assertEquals(100, e.temperature(1, 15, true, true, null));
        assertEquals(20, e.temperature(0, 0, false, false, null));
        assertEquals(80, e.temperature(0, 15, true, false, 80.0));
        assertEquals(60, e.temperature(99, 0, false, false, null));
    }
    @Test void ordinaryLightIsNotAutomaticallyAHeatSourceAndUnknownInputsRemainUnknown() {
        var raw = new TransportEnvironmentSampler.Raw(0, "test:dimension", 1, 2, 3, 1.0, 0, false, false, 15, 0.0);
        assertEquals(40, raw.temperature(K)); assertEquals(0, raw.observation("carrier", K, false, null).pressure());
        var missingNeighbor = new TransportEnvironmentSampler.Raw(0, "test:dimension", 1, 2, 3, 1.0, 15, null, null, 15, 1.0);
        assertNull(missingNeighbor.temperature(K)); assertEquals(15, missingNeighbor.brightness());
        assertNull(missingNeighbor.observation("carrier", K, null, null).waterContact());
    }

}
