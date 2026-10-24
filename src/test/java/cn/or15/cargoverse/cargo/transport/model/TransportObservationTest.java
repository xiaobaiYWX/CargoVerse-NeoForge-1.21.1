package cn.or15.cargoverse.cargo.transport.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportImpactSampler.*;

class TransportObservationTest {
    private static final TransportCalibration K = TransportCalibration.V0;
    private static final Vector G = new Vector(0, -9.81, 0);
    private static Sample at(long tick, double vy) { return new Sample(tick, tick, "parent:body-1", new Vector(0, vy, 0), G); }
    @Test void candidateEnvironmentMappingUsesExplicitBranches() {
        var e = K.environment();
        assertEquals(40, e.temperature(1, 0, false, false, false, null));
        assertEquals(50, e.temperature(1, 15, false, false, false, null));
        assertEquals(45, e.temperature(1, 15, true, false, false, null));
        assertEquals(40, e.temperature(1, 15, true, true, false, null));
        assertEquals(100, e.temperature(1, 15, true, true, true, null));
        assertEquals(20, e.temperature(0, 0, false, false, false, null));
        assertEquals(80, e.temperature(0, 15, false, true, false, 80.0));
        assertEquals(60, e.temperature(99, 0, false, false, false, null));
    }
    @Test void ordinaryLightIsNotAutomaticallyAHeatSourceAndUnknownInputsRemainUnknown() {
        var raw = new TransportEnvironmentSampler.Raw(0, "test:dimension", 1, 2, 3, 1.0, 0, false, false, false, 15, 0.0);
        assertEquals(40, raw.temperature(K)); assertEquals(0, raw.observation("carrier", K, false, null).pressure());
        var missingNeighbor = new TransportEnvironmentSampler.Raw(0, "test:dimension", 1, 2, 3, 1.0, 15, false, null, null, 15, 1.0);
        assertNull(missingNeighbor.temperature(K)); assertEquals(15, missingNeighbor.brightness());
        assertNull(missingNeighbor.observation("carrier", K, null, null).waterContact());
    }
    @Test void staticSupportConstantVelocityAndFreeFallAreNotImpactEvents() {
        var staticBaseline = sample(State.INITIAL, at(0, 0), K.impulse());
        var rest = sample(staticBaseline.state(), at(1, 0), K.impulse()); assertEquals(0, rest.strength());
        assertEquals(0, rest.event().sequence());
        var falling = sample(staticBaseline.state(), at(1, -9.81 / 20), K.impulse()); assertEquals(0, falling.strength(), 1e-12);
        var cruise0 = new Sample(0, 0, "body", new Vector(10, 0, 0), G);
        var cruise1 = new Sample(1, 1, "body", new Vector(10, 0, 0), G);
        assertEquals(0, sample(sample(State.INITIAL, cruise0, K.impulse()).state(), cruise1, K.impulse()).strength());
    }
    @Test void landingStartsOneEventAndQuietWindowRearmsAnother() {
        var baseline = sample(State.INITIAL, at(0, -1), K.impulse());
        var hit = sample(baseline.state(), at(1, 0), K.impulse()); assertEquals(1, hit.event().sequence());
        var quiet1 = sample(hit.state(), at(2, 0), K.impulse()); assertEquals(1, quiet1.event().sequence());
        var quiet2 = sample(quiet1.state(), at(3, 0), K.impulse()); assertEquals(1, quiet2.event().sequence());
        var quiet3 = sample(quiet2.state(), at(4, 0), K.impulse()); assertEquals(0, quiet3.event().sequence());
        var second = sample(quiet3.state(), at(5, 1), K.impulse()); assertEquals(2, second.event().sequence());
    }
    @Test void ongoingHighAccelerationDoesNotStartANewEventByTimeout() {
        var state = sample(State.INITIAL, at(0, 0), K.impulse()).state();
        for (int tick = 1; tick <= 100; tick++) {
            var result = sample(state, at(tick, tick), K.impulse()); state = result.state(); assertEquals(1, result.event().sequence());
        }
    }
    @Test void repeatedCachedProviderSamplesDoNotGenerateNewEvents() {
        var baseline = sample(State.INITIAL, at(0, 0), K.impulse());
        var repeat = sample(baseline.state(), at(0, 0), K.impulse()); assertNull(repeat.strength()); assertEquals(baseline.state(), repeat.state());
        var staleProvider = sample(baseline.state(), new Sample(1, 0, "parent:body-1", new Vector(0, 100, 0), G), K.impulse());
        assertNull(staleProvider.event()); assertFalse(staleProvider.state().armed());
    }
    @Test void pauseRestartAndCarrierSwitchRequireQuietBeforeRearming() {
        var initial = sample(State.INITIAL, at(0, -1), K.impulse());
        var hit = sample(initial.state(), at(1, 0), K.impulse());
        var restored = TransportJson.restoreImpactState(TransportJson.writeImpactState(hit.state()), "event");
        assertFalse(restored.quarantined()); assertEquals(1, restored.value().eventSequence()); assertFalse(restored.value().armed());
        var baseline = sample(restored.value(), at(1000, 0), K.impulse()); assertNull(baseline.event());
        var spike = sample(baseline.state(), at(1001, 100), K.impulse()); assertNull(spike.event());
        var s = spike.state();
        for (int t = 1002; t <= 1004; t++) s = sample(s, at(t, 100), K.impulse()).state();
        assertTrue(s.armed());
        var next = sample(s, at(1005, 101), K.impulse()); assertEquals(2, next.event().sequence());
        var switched = sample(next.state(), new Sample(1006, 1006, "other-body", new Vector(0, 500, 0), G), K.impulse());
        assertNull(switched.event()); assertFalse(switched.state().armed());
    }
    @Test void pointVelocityAppliesRotationOnlyWhenCallerProvidesCenterVelocity() {
        assertEquals(new Vector(10, 0, -1), Vector.pointVelocity(new Vector(10, 0, 0), new Vector(0, 1, 0), new Vector(1, 0, 0)));
    }
}
