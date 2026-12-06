package cn.or15.cargoverse.cargo.transport.model;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

class TransportEvaluatorTest {
    @Test void ordinaryStoneDoesNotNeedThermalPressureOrUselessTimers() {
        var r = snapshot(TransportProperties.NONE);
        var first = observation(0, null, null, null, null, null);
        var state = TransportEvaluator.initialize(r, first);
        var result = TransportEvaluator.observe(r, OFF, state, observation(20, null, null, null, null, null), 50);
        assertEquals(0, result.lostAmount());
        assertTrue(result.state().violationTimers().isEmpty()); assertTrue(result.risks().isEmpty());
    }
    @Test void firstLossWaitsForGraceAndFullInterval() {
        var rule = new TransportProperties.Loss(10, 20, 3);
        var counter = TransportState.ViolationTimer.start(rule);
        var first = counter.advance(29, rule, 100); assertEquals(0, first.lost());
        var next = first.timer().advance(1, rule, 100); assertEquals(3, next.lost());
        assertEquals(0, next.timer().remainderTicks());
        assertEquals(3, next.timer().advance(20, rule, 97).lost());
    }
    @Test void aCompliantObservationResetsGraceAndTheNextLossInterval() {
        var rule=new TransportProperties.Loss(10,20,1);
        var p=new TransportProperties(null,null,null,rule,null,null,null,null);
        var r=snapshot(p);
        var wet=observation(0,null,null,true,0,false);
        var state=TransportEvaluator.initialize(r,wet);
        var beforeRecovery=TransportEvaluator.observe(r,OFF,state,observation(20,null,null,true,0,false),100);
        assertEquals(new TransportState.ViolationTimer(0,10),beforeRecovery.state().violationTimers().get(WATER));
        var recovered=TransportEvaluator.observe(r,OFF,beforeRecovery.state(),observation(30,null,null,false,0,false),100);
        assertEquals(0,recovered.lostAmount());
        assertFalse(recovered.state().violationTimers().containsKey(WATER));
        var interrupted=TransportEvaluator.observe(r,OFF,recovered.state(),observation(40,null,null,true,0,false),100);
        var dryAgain=TransportEvaluator.observe(r,OFF,interrupted.state(),observation(50,null,null,false,0,false),100);
        assertEquals(0,dryAgain.lostAmount());
        var nextViolation=TransportEvaluator.observe(r,OFF,dryAgain.state(),observation(60,null,null,true,0,false),100);
        var graceUsed=TransportEvaluator.observe(r,OFF,nextViolation.state(),observation(70,null,null,true,0,false),100);
        assertEquals(new TransportState.ViolationTimer(0,0),graceUsed.state().violationTimers().get(WATER));
        assertEquals(0,graceUsed.lostAmount());
        var loss=TransportEvaluator.observe(r,OFF,graceUsed.state(),observation(90,null,null,true,0,false),100);
        assertEquals(1,loss.lostAmount());
    }
    @Test void higherContainmentCoversBothLevelsWithoutRemovingProperties() {
        for (int required = 1; required <= 2; required++) {
            var p = new TransportProperties(new TransportProperties.LevelLoss(required, loss(1, 1)), null, null, null, null, null, null, null);
            var r = snapshot(p, new TransportCapabilities(2, 0, 0, 0, 0, 0));
            var first = observation(0, null, null, false, 0, true);
            assertEquals(0, TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, null, null, false, 0, true), 100).lostAmount());
            assertEquals(required, r.properties().containment().requiredLevel());
        }
    }
    @Test void liquidTightnessBlocksRainButLackOfItDoesNotDamageDryCargo() {
        var p = new TransportProperties(null, null, null, loss(20, 10), null, null, null, null);
        for (boolean wet : new boolean[]{false, true}) for (int seal = 0; seal <= 2; seal++) {
            var r = snapshot(p, new TransportCapabilities(0, seal, 0, 0, 0, 0));
            var first = observation(0, null, null, wet, 0, false);
            var result = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, null, null, wet, 0, false), 100);
            assertEquals(wet && seal == 0 ? 10 : 0, result.lostAmount());
        }
    }
    @Test void independentLossesAreCappedToNativeAmountAndZeroStopsTheState() {
        var p = new TransportProperties(null, new TransportProperties.LevelLoss(2, loss(1, 500)), null, loss(1, 500),
            new TransportProperties.Light(0, loss(1, 500)), null, null, null);
        var r = snapshot(p); var first = observation(0, null, null, true, 15, false);
        var result = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, null, null, true, 15, false), 1300);
        assertEquals(1300, result.lostAmount()); assertEquals(TransportState.EMPTY, result.state());
        assertEquals(result.lostAmount(), result.losses().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(0, TransportEvaluator.observe(r, OFF, result.state(), at(40), 0).lostAmount());
    }
    @Test void nativeLossDoesNotRoundToLiquidTradeBuckets() {
        var p = new TransportProperties(null, new TransportProperties.LevelLoss(2, loss(20, 1)), null, null, null, null, null, null);
        var r = snapshot(p); var result = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, at(0)), at(20), 1300);
        assertEquals(1, result.lostAmount());
    }
    @Test void brightnessEqualityIsSafeAndHigherShadeIsMonotone() {
        var p = new TransportProperties(null, null, null, null, new TransportProperties.Light(5, loss(20, 1)), null, null, null);
        for (int shade = 0; shade < 4; shade++) {
            var r = snapshot(p, new TransportCapabilities(0, 0, 0, 0, 0, shade));
            var first = observation(0, null, null, false, 15, false);
            assertEquals(shade < 2 ? 1 : 0, TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, null, null, false, 15, false), 100).lostAmount());
        }
    }
    @Test void missingClimatePausesOnlyItsCondition() {
        var p = new TransportProperties(null, null, null, null, new TransportProperties.Light(0, loss(20, 1)),
            new TransportProperties.Range(10.0, 60.0, loss(20, 1)), null,
            new TransportProperties.Aging(100, new TransportProperties.Rates(List.of(), List.of(1.0)), loss(20, 1)));
        var r = snapshot(p); var first = observation(0, 40.0, null, false, 15, false);
        var result = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, first), observation(20, null, null, false, 15, false), 100);
        assertEquals(1, result.lostAmount()); assertEquals(20, result.state().effectiveAgeTicks());
        assertEquals(TransportEvaluator.Risk.UNKNOWN, result.risks().get(TEMPERATURE)); assertEquals(TransportEvaluator.Risk.SAFE, result.risks().get(AGING));
    }
    @Test void missingEndpointAndLongGapsDoNotInventOfflineExposure() {
        var p = new TransportProperties(null, null, null, null, new TransportProperties.Light(0, loss(20, 1)), null, null, null);
        var r = snapshot(p); var first = observation(0, null, null, null, 15, null);
        var baseline = TransportEvaluator.initialize(r, first);
        var gap = TransportEvaluator.observe(r, OFF, baseline, observation(1_000_000, null, null, null, 15, null), 100);
        assertEquals(0, gap.lostAmount());
        var resume = TransportEvaluator.observe(r, OFF, gap.state(), observation(1_000_020, null, null, null, 15, null), 100);
        assertEquals(1, resume.lostAmount());
        assertEquals(0, TransportEvaluator.observe(r, OFF, resume.state().paused(), observation(1_000_040, null, null, null, 15, null), 99).lostAmount());
    }
    @Test void duplicateQueriesAndChangedCarrierCannotBillAgain() {
        var p = new TransportProperties(null, new TransportProperties.LevelLoss(2, loss(20, 1)), null, null, null, null, null, null);
        var r = snapshot(p); var a = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, at(0)), at(20), 100);
        assertEquals(1, a.lostAmount());
        assertEquals(0, TransportEvaluator.observe(r, OFF, a.state(), at(20), 99).lostAmount());
        var switched = new TransportObservation(40, "other-carrier", 40.0, 1.0, false, 0, null, null, null, null);
        assertEquals(0, TransportEvaluator.observe(r, OFF, a.state(), switched, 99).lostAmount());
    }
    @Test void appendAndPartialWithdrawalPreserveTheExactState() {
        var s = new TransportState(TransportInteriorState.UNKNOWN, 1234.5, Map.of(AGING, new TransportState.ViolationTimer(0, 12.3)), 0, false, null);
        assertSame(s, s.afterAppend()); assertSame(s, s.afterPartialWithdrawal());
    }
    @Test void largeExposureUsesBoundedArithmeticBeforeMultiplication() {
        var l = loss(1, Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, TransportState.ViolationTimer.start(l).advance(TransportProperties.MAX_TICKS, l, Integer.MAX_VALUE).lost());
    }
    @Test void impactPeakMayGrowButEachEventDamagesAtMostOnce() {
        var p = new TransportProperties(null, null, new TransportProperties.Impact(3, 10), null, null, null, null, null);
        var r = snapshot(p, new TransportCapabilities(0, 0, 3, 0, 0, 0));
        var s = TransportEvaluator.initialize(r, at(0));
        var a = TransportEvaluator.observe(r, OFF, s, impact(1, 1, 10), 100); assertEquals(0, a.lostAmount());
        var b = TransportEvaluator.observe(r, OFF, a.state(), impact(2, 1, 20), 100); assertEquals(10, b.lostAmount());
        var c = TransportEvaluator.observe(r, OFF, b.state(), impact(3, 1, 100), 90); assertEquals(0, c.lostAmount());
        var d = TransportEvaluator.observe(r, OFF, c.state(), impact(4, 2, 20), 90); assertEquals(10, d.lostAmount());
    }
    private static TransportObservation impact(long tick, long sequence, double peak) {
        return new TransportObservation(tick, "test-world:vehicle-1", 40.0, 1.0, false, 0, new TransportObservation.ImpactEvent(sequence, peak), null, null, null);
    }
    @Test void perTickImpactCallsNeverConsumeTheSeparateEnvironmentWindow() {
        var p = new TransportProperties(null, null, new TransportProperties.Impact(3, 1), null, null, null, null,
            new TransportProperties.Aging(1000, new TransportProperties.Rates(List.of(), List.of(1.0)), loss(20, 1)));
        var r = snapshot(p); var state = TransportEvaluator.initialize(r, at(0));
        for (int tick = 1; tick <= 19; tick++) {
            var next = TransportEvaluator.observeImpact(r, state, new TransportObservation.ImpactEvent(0, 0), 100);
            state = next.state(); assertEquals(0, state.previous().tick()); assertEquals(0, state.effectiveAgeTicks());
        }
        var result = TransportEvaluator.observe(r, OFF, state, at(20), 100);
        assertEquals(20, result.state().effectiveAgeTicks());
    }
}
