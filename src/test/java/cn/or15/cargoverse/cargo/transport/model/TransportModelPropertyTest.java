package cn.or15.cargoverse.cargo.transport.model;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;

class TransportModelPropertyTest {
    @Test void deterministicThermalWindowSplittingPreservesStateAndNativeLoss() {
        var random = new Random(20261024L);
        for (int trial = 0; trial < 500; trial++) {
            var p = new TransportProperties(null, null, null, null, null, new TransportProperties.Range(-5.0, 65.0, loss(3, 1)), null,
                new TransportProperties.Aging(10, new TransportProperties.Rates(List.of(0.0, 20.0, 40.0, 60.0), List.of(.2, .5, 1.0, 2.0, 3.0)), loss(3, 1)));
            var r = snapshot(p, new TransportCapabilities(0, 0, 0, random.nextInt(4), 1 + random.nextInt(3), 0, 0));
            var modes = TransportCapabilities.Mode.values();
            var settings = new TransportCapabilities.Settings(modes[random.nextInt(modes.length)], random.nextDouble(0, 80));
            double outside = random.nextDouble(-20, 120), initial = random.nextDouble(-10, 90);
            var baseline = observation(0, outside, null, false, 0, false);
            var state = internal(baseline, initial, null);
            var whole = TransportEvaluator.observe(r, settings, state, observation(20, outside, null, false, 0, false), 1_000_000);
            int lost = 0;
            for (int tick = 1; tick <= 20; tick++) {
                var next = TransportEvaluator.observe(r, settings, state, observation(tick, outside, null, false, 0, false), 1_000_000 - lost);
                state = next.state(); lost += next.lostAmount();
            }
            assertEquals(whole.state().internalTemperature(), state.internalTemperature(), 1e-8, "temperature trial " + trial);
            assertEquals(whole.state().effectiveAgeTicks(), state.effectiveAgeTicks(), 1e-7, "aging trial " + trial);
            assertEquals(whole.lostAmount(), lost, "native loss trial " + trial);
        }
    }
    @Test void pressureSplittingPreservesReleaseBoundaryAndNativeLoss() {
        var random = new Random(71);
        for (int trial = 0; trial < 100; trial++) {
            var p = new TransportProperties(null, new TransportProperties.LevelLoss(2, loss(3, 1)), null, loss(3, 1), null, null,
                new TransportProperties.Range(.8, 1.2, loss(3, 1)), null);
            var r = snapshot(p, new TransportCapabilities(0, 2, 0, 0, 0, 0, 1 + random.nextInt(3)));
            double outside = random.nextDouble(0, 1.5), inside = random.nextDouble(0, 1.5);
            var baseline = observation(0, null, outside, true, 0, false);
            var initial = new TransportState(null, inside, false, 0, Map.of(), 0, false, baseline);
            var whole = TransportEvaluator.observe(r, OFF, initial, observation(20, null, outside, true, 0, false), 1_000_000);
            var state = initial; int lost = 0;
            for (int tick = 1; tick <= 20; tick++) {
                var next = TransportEvaluator.observe(r, OFF, state, observation(tick, null, outside, true, 0, false), 1_000_000 - lost);
                state = next.state(); lost += next.lostAmount();
            }
            assertEquals(whole.state().internalPressure(), state.internalPressure(), 1e-9, "pressure trial " + trial);
            assertEquals(whole.state().pressureReleasing(), state.pressureReleasing());
            assertEquals(whole.lostAmount(), lost, "pressure native loss trial " + trial);
        }
    }
}
