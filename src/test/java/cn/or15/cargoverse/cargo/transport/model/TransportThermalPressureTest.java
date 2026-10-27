package cn.or15.cargoverse.cargo.transport.model;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

class TransportThermalPressureTest {
    private static TransportProperties thermal() {
        return new TransportProperties(null, null, null, null, null,
            new TransportProperties.Range(-100.0, 200.0, loss(20, 1)), null, null);
    }
    @Test void thermalEvolutionMatchesAnalyticPassiveModelAndInsulationDoesNotCool() {
        for (int level = 0; level < 4; level++) {
            var r = snapshot(thermal(), new TransportCapabilities(0, 0, 0, level, 0, 0, 0));
            var outside = observation(0, 100.0, null, false, 0, false);
            var result = TransportEvaluator.observe(r, OFF, internal(outside, 20, null), observation(20, 100.0, null, false, 0, false), 100);
            double expected = 100 + (20 - 100) * Math.exp(-20 / r.calibration().thermalTauTicks().get(level));
            assertEquals(expected, result.state().internalTemperature(), 1e-10);
            assertTrue(result.state().internalTemperature() > 20);
        }
    }
    @Test void coolingChangesTemperatureGraduallyAndCannotOvershootTarget() {
        var r = snapshot(thermal(), new TransportCapabilities(0, 0, 0, 2, 3, 0, 0));
        var target = new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING, 20);
        var first = observation(0, 20.0, null, false, 0, false);
        var a = TransportEvaluator.observe(r, target, internal(first, 20.1, null), observation(20, 20.0, null, false, 0, false), 100);
        assertEquals(20, a.state().internalTemperature(), 1e-10);
        var warm = TransportEvaluator.observe(r, new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING, 0), internal(first, 40, null),
            observation(20, 20.0, null, false, 0, false), 100);
        assertTrue(warm.state().internalTemperature() > 39); // Not instant pre-cooling.
    }
    @Test void insufficientCoolingCannotGuaranteeItsTargetAndOffRetainsState() {
        var r = snapshot(thermal(), new TransportCapabilities(0, 0, 0, 0, 1, 0, 0));
        var first = observation(0, 100.0, null, false, 0, false);
        var atTarget = internal(first, 20, null);
        var cooling = TransportEvaluator.observe(r, new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING, 20), atTarget, observation(20, 100.0, null, false, 0, false), 100);
        var off = TransportEvaluator.observe(r, OFF, atTarget, observation(20, 100.0, null, false, 0, false), 100);
        assertTrue(cooling.state().internalTemperature() > 20);
        assertTrue(cooling.state().internalTemperature() < off.state().internalTemperature());
    }
    @Test void crossingAgingCurveUsesBothSegmentsInsteadOfEndpointRate() {
        var p = new TransportProperties(null, null, null, null, null, null, null,
            new TransportProperties.Aging(1000, new TransportProperties.Rates(List.of(20.0), List.of(.5, 1.0)), loss(20, 1)));
        var r = snapshot(p); var first = observation(0, 100.0, null, false, 0, false);
        var result = TransportEvaluator.observe(r, OFF, internal(first, 19.9, null), observation(20, 100.0, null, false, 0, false), 100);
        double crossing = -1200 * Math.log((20 - 100) / (19.9 - 100));
        assertEquals(crossing * .5 + (20 - crossing), result.state().effectiveAgeTicks(), 1e-9);
    }
    @Test void temperatureDamageSuppressesSameCauseAgingOutsideTheSafetyBand() {
        var p = new TransportProperties(null, null, null, null, null, new TransportProperties.Range(10.0, 60.0, loss(20, 3)), null,
            new TransportProperties.Aging(1, new TransportProperties.Rates(List.of(), List.of(1.0)), loss(1, 9)));
        var r = snapshot(p); var first = observation(0, 5.0, null, false, 0, false);
        var result = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, 5.0, null, false, 0, false), 100);
        assertEquals(3, result.lostAmount()); assertEquals(0, result.state().effectiveAgeTicks()); assertFalse(result.losses().containsKey(AGING));
    }
    @Test void splitAndSingleWindowAgreeAtThermalAndAgingBoundaries() {
        var p = new TransportProperties(null, null, null, null, null, new TransportProperties.Range(19.95, 20.6, loss(3, 1)), null,
            new TransportProperties.Aging(1, new TransportProperties.Rates(List.of(20.0, 20.3), List.of(.2, .5, 1.0)), loss(2, 1)));
        var r = snapshot(p, new TransportCapabilities(0, 0, 0, 0, 2, 0, 0));
        var settings = new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING, 20.4);
        var initial = internal(observation(0, 100.0, null, false, 0, false), 19.9, null);
        var whole = TransportEvaluator.observe(r, settings, initial, observation(20, 100.0, null, false, 0, false), 1000);
        var split = initial; int lost = 0;
        for (int tick = 1; tick <= 20; tick++) {
            var next = TransportEvaluator.observe(r, settings, split, observation(tick, 100.0, null, false, 0, false), 1000 - lost);
            split = next.state(); lost += next.lostAmount();
        }
        assertEquals(whole.state().internalTemperature(), split.internalTemperature(), 1e-9);
        assertEquals(whole.state().effectiveAgeTicks(), split.effectiveAgeTicks(), 1e-9);
        assertEquals(whole.lostAmount(), lost);
    }
    @Test void closedBandBoundariesAreSafeForTheEntireConstantWindow() {
        var p = new TransportProperties(null, null, null, null, null, new TransportProperties.Range(10.0, 60.0, loss(1, 1)), null, null);
        var r = snapshot(p);
        for (double temperature : new double[]{10, 60}) {
            var first = observation(0, temperature, null, false, 0, false);
            assertEquals(0, TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, temperature, null, false, 0, false), 100).lostAmount());
        }
    }
    @Test void initialValuesAreRealNotIdealAndUnknownInitialsReject() {
        var p = new TransportProperties(null, null, null, null, null, new TransportProperties.Range(10.0, 60.0, loss(20, 1)),
            new TransportProperties.Range(.8, 1.2, loss(20, 1)), null);
        var r = snapshot(p, new TransportCapabilities(0, 2, 0, 0, 0, 0, 3));
        var state = TransportEvaluator.initialize(r, observation(0, 80.0, .4, false, 0, false));
        assertEquals(80, state.internalTemperature()); assertEquals(.4, state.internalPressure());
        assertThrows(IllegalArgumentException.class, () -> TransportEvaluator.initialize(r, observation(0, null, .4, false, 0, false)));
        assertThrows(IllegalArgumentException.class, () -> TransportEvaluator.initialize(r, observation(0, 40.0, null, false, 0, false)));
    }
    @Test void gasTightnessAndPressureStrengthAreIndependent() {
        var p = new TransportProperties(null, null, null, null, null, null, new TransportProperties.Range(.8, null, loss(20, 1)), null);
        for (int seal : new int[]{1, 2}) for (int resistance : new int[]{0, 3}) {
            var r = snapshot(p, new TransportCapabilities(0, seal, 0, 0, 0, 0, resistance));
            var state = new TransportState(null, 1.0, false, 0, Map.of(), 0, false, observation(0, null, .3, false, 0, false));
            var result = TransportEvaluator.observe(r, OFF, state, observation(20, null, .3, false, 0, false), 100);
            assertEquals(0,result.lostAmount());
            double halfLife=r.calibration().exchange().pressureHalfLifeTicks().get(seal);
            assertEquals(.3+.7*Math.pow(2,-20/halfLife),result.state().internalPressure(),1e-12);
        }
    }
    @Test void pressureReleaseOpensTheEffectiveBarrierThenResealsWithHysteresis() {
        var p = new TransportProperties(null, new TransportProperties.LevelLoss(2, loss(1, 1)), null, loss(1, 1), null, null, null, null);
        var r = snapshot(p, new TransportCapabilities(0, 2, 0, 0, 0, 0, 2));
        var state = new TransportState(null, 1.0, false, 0, Map.of(), 0, false, observation(0, null, .3, true, 0, false));
        int totalLost = 0;
        for (int tick = 20; tick <= 100; tick += 20) {
            var result = TransportEvaluator.observe(r, OFF, state, observation(tick, null, .3, true, 0, false), 1000 - totalLost);
            state = result.state(); totalLost += result.lostAmount();
            if (tick <= 80) assertTrue(state.pressureReleasing());
        }
        assertFalse(state.pressureReleasing());
        assertTrue(state.internalPressure()<.7 && state.internalPressure()>.699);
        assertTrue(totalLost > 0);
        var safe = TransportEvaluator.observe(r, OFF, state, observation(120, null, .3, true, 0, false), 1000 - totalLost);
        assertEquals(0, safe.lostAmount());
    }
    @Test void actualZeroPressureIsValidButUnknownPressureDoesNotBecomeVacuum() {
        var p = new TransportProperties(null, null, null, null, null, null, new TransportProperties.Range(.5, null, loss(20, 1)), null);
        var r = snapshot(p); var first = observation(0, null, 0.0, false, 0, false);
        var zero = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, null, 0.0, false, 0, false), 100);
        assertEquals(1, zero.lostAmount());
        var unknown = TransportEvaluator.observe(r, OFF, zero.state(), observation(40, null, null, false, 0, false), 99);
        assertEquals(0, unknown.lostAmount()); assertEquals(TransportEvaluator.Risk.UNKNOWN, unknown.risks().get(PRESSURE));
    }
}
