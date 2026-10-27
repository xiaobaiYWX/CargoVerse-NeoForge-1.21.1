package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;

class TransportArchitectureTest {
    @Test void directProtectionAndStateResponsesHaveSeparateResponsibilities() {
        var capabilities = new TransportCapabilities(2, 2, 2, 3, 1, 2, 3);
        var rules = snapshot(TransportProperties.NONE, capabilities);
        assertEquals(new TransportAbilityResponse.DirectProtection(2,2),TransportAbilityResponse.direct(capabilities));
        assertEquals(new TransportAbilityResponse.Thermal(9600,.1),TransportAbilityResponse.thermal(capabilities,rules.calibration()));
        assertTrue(TransportAbilityResponse.pressure(capabilities,rules.calibration()).holdsPressure());
        assertEquals(TransportProperties.NONE, rules.properties());
        assertTrue(TransportPresentation.factors(rules.properties()).isEmpty());
    }

    @Test void zeroCapabilitiesStillHavePassiveHeatExchangeButNoActiveProtection() {
        var c=TransportCapabilities.NONE; var k=TransportCalibration.DEFAULT;
        assertEquals(new TransportAbilityResponse.Thermal(1200,0),TransportAbilityResponse.thermal(c,k));
        assertEquals(0,TransportAbilityResponse.velocityToleranceBonus(c,k));
        assertEquals(15,TransportAbilityResponse.internalLight(c,k,15));
        assertFalse(TransportAbilityResponse.pressure(c,k).holdsPressure());
    }

    @Test void conversionUsesTheFrozenCalibrationAndSurvivesSaveRoundTrip() {
        var defaults = TransportCalibration.DEFAULT;
        var custom = new TransportCalibration("test_scale", List.of(0.0,2.0,4.0,6.0),
            List.of(600.0, 1200.0, 2400.0, 4800.0), List.of(0.0, .2, .4, .8),
            List.of(0, 3, 6, 12), List.of(0.0, .1, .3, .8),
            defaults.pressureReleaseTauTicks(), defaults.resealRatio(), defaults.environment(), defaults.motion());
        var rules = new TransportSnapshot(1, TransportProperties.NONE,
            new TransportCapabilities(1, 2, 3, 2, 0, 2, 2), null, custom);
        var restored = TransportJson.snapshot(TransportJson.writeSnapshot(rules), "test");
        assertEquals(6,TransportAbilityResponse.velocityToleranceBonus(restored.capabilities(),restored.calibration()));
        assertEquals(new TransportAbilityResponse.Thermal(2400,0),TransportAbilityResponse.thermal(restored.capabilities(),restored.calibration()));
        assertEquals(.3,TransportAbilityResponse.pressure(restored.capabilities(),restored.calibration()).maximumDifference());
    }

    @Test void cushioningIncreasesToleranceNotTheMeasuredVelocityOrAnImmunityFlag() {
        var properties = new TransportProperties(null, null, new TransportProperties.Impact(3, 1),
            null, null, null, null, null);
        for (int level : new int[]{2, 3}) {
            var rules = snapshot(properties, new TransportCapabilities(0, 0, level, 0, 0, 0, 0));
            var result = TransportEvaluator.observeImpact(rules, TransportState.EMPTY,
                new TransportObservation.ImpactEvent(1, 10), 100);
            assertEquals(level == 2 ? 1 : 0, result.lostAmount());
            assertEquals(properties, rules.properties());
        }
        var strongest = snapshot(properties, new TransportCapabilities(0, 0, 3, 0, 0, 0, 0));
        assertEquals(1, TransportEvaluator.observeImpact(strongest, TransportState.EMPTY,
            new TransportObservation.ImpactEvent(1, 20), 100).lostAmount());
    }

    @Test void finePowderUsesContainmentTwoNotAContainerSeriesOrItemName() {
        var properties = new TransportProperties(new TransportProperties.LevelLoss(2, loss(20, 1)),
            null, null, null, null, null, null, null);
        for (int level : new int[]{1, 2}) {
            var rules = snapshot(properties, new TransportCapabilities(level, 0, 0, 0, 0, 0, 0));
            var first = observation(0, null, null, false, 0, true);
            var result = TransportEvaluator.observe(rules, OFF, TransportEvaluator.initialize(rules, first),
                observation(20, null, null, false, 0, true), 100);
            assertEquals(level == 1 ? 1 : 0, result.lostAmount());
        }
    }

    @Test void coldLoadingAndInsulationSlowAgingWithoutRefrigerationButDoNotFreezeTime() {
        var properties = new TransportProperties(null, null, null, null, null,
            new TransportProperties.Range(10.0, 60.0, loss(20, 1)), null,
            new TransportProperties.Aging(1000, new TransportProperties.Rates(List.of(20.0), List.of(.2, 1.0)), loss(20, 1)));
        var cold = observation(0, 15.0, null, false, 0, false);
        var rules = snapshot(properties, new TransportCapabilities(0, 0, 0, 3, 0, 0, 0));
        var state = TransportEvaluator.initialize(rules, cold);
        var next = TransportEvaluator.observe(rules, OFF, state, observation(20, 40.0, null, false, 0, false), 100);
        var warm = TransportEvaluator.observe(rules, OFF, next.state(), observation(40, 40.0, null, false, 0, false), 100);
        assertEquals(0, TransportAbilityResponse.thermal(rules.capabilities(),rules.calibration()).activeSpeedPerSecond());
        assertTrue(warm.state().internalTemperature() > 15);
        assertTrue(warm.state().internalTemperature() < 20);
        assertEquals(8, warm.state().effectiveAgeTicks(), 1e-9);
        assertEquals(properties, rules.properties());
    }

    @Test void requirementsAreGroupedWithoutDuplicatingRules() {
        var p=properties("{\"containment\":{\"required_level\":2,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}},\"temperature\":{\"min\":0,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}}}");
        assertSame(p.containment(),p.direct().containment());
        assertSame(p.temperature(),p.conditions().temperature());
        assertNull(p.conditions().impact());
        assertEquals(p,TransportJson.properties(TransportJson.writeProperties(p),"copy"));
    }

    @Test void fiveInteriorGroupsDoNotConfuseUnknownWithZero() {
        var unknown=TransportInteriorState.UNKNOWN;
        assertNull(unknown.humidity()); assertNull(unknown.light());
        assertNull(unknown.structure().velocityChange()); assertNull(unknown.structure().tiltDegrees());
        var known=new TransportInteriorState(0.0,0.0,0.0,0,new TransportInteriorState.Structure(0.0,0.0));
        assertNotEquals(unknown,known);
        assertThrows(IllegalArgumentException.class,()->new TransportInteriorState(null,null,101.0,null,TransportInteriorState.Structure.UNKNOWN));
        assertThrows(IllegalArgumentException.class,()->new TransportInteriorState.Structure(-1.0,0.0));
        assertThrows(IllegalArgumentException.class,()->new TransportInteriorState.Structure(0.0,181.0));
    }

    @Test void persistentInteriorSurvivesButInstantaneousReadingsCannotSurviveRestart() {
        var p=new TransportProperties(null,null,null,null,null,new TransportProperties.Range(0.0,60.0,loss(20,1)),null,null);
        var r=snapshot(p,new TransportCapabilities(0,2,0,1,0,1,1));
        var interior=new TransportInteriorState(20.0,1.0,35.0,5,new TransportInteriorState.Structure(4.0,30.0));
        var s=new TransportState(interior,false,0,java.util.Map.of(),0,false,at(0));
        var raw=TransportJson.writeState(s);
        assertEquals(2,raw.get("format_version").getAsInt());
        var restored=TransportJson.restoreState(raw,r,"interior");
        assertFalse(restored.quarantined()); assertEquals(s.paused(),restored.value());
        assertEquals(35,restored.value().interior().humidity());
        assertNull(restored.value().interior().light());
        assertEquals(TransportInteriorState.Structure.UNKNOWN,restored.value().interior().structure());
        raw.addProperty("format_version",1);
        var old=TransportJson.restoreState(raw,r,"old");
        assertTrue(old.quarantined()); assertEquals(raw,old.raw());
    }

    @Test void actualLightIsResolvedBeforeTheCargoConditionIsApplied() {
        var p=new TransportProperties(null,null,null,null,new TransportProperties.Light(5,loss(20,1)),null,null,null);
        var r=snapshot(p,new TransportCapabilities(0,0,0,0,0,2,0));
        var initial=observation(0,null,null,false,15,false);
        var result=TransportEvaluator.observe(r,OFF,TransportEvaluator.initialize(r,initial),observation(20,null,null,false,15,false),100);
        assertEquals(5,result.state().interior().light()); assertEquals(0,result.lostAmount());
        assertNull(result.state().interior().humidity());
    }

    @Test void velocityChangeAndTiltAreIndependent() {
        var zero=new TransportMechanics.Vector(0,0,0);
        var g=new TransportMechanics.Vector(0,-10,0);
        assertEquals(0,TransportMechanics.tilt(new TransportMechanics.Vector(0,1,0),g),1e-9);
        assertEquals(90,TransportMechanics.tilt(new TransportMechanics.Vector(1,0,0),g),1e-9);
        assertEquals(180,TransportMechanics.tilt(new TransportMechanics.Vector(0,-1,0),g),1e-9);
        assertNull(TransportMechanics.tilt(new TransportMechanics.Vector(0,1,0),zero));
        var k=TransportCalibration.DEFAULT.motion();
        var motion=new TransportImpactSampler.Window(TransportImpactSampler.State.INITIAL,k,10);
        motion.sample(0,0,"body",0,0,0); assertNull(motion.velocityChange());
        motion.sample(1,1,"body",1,0,0);
        assertEquals(1,motion.velocityChange()); assertEquals(0,motion.event().sequence());
    }

    @Test void currentLightAndPastExposureUseTheirOwnEndpoints() {
        var p=new TransportProperties(null,null,null,null,new TransportProperties.Light(5,loss(20,1)),null,null,null);
        var r=snapshot(p);
        var first=observation(0,null,null,false,15,false);
        var initial=TransportEvaluator.initialize(r,first);
        assertEquals(15,initial.interior().light());
        var result=TransportEvaluator.observe(r,OFF,initial,observation(20,null,null,false,0,false),100);
        assertEquals(0,result.state().interior().light());
        assertEquals(1,result.lostAmount());
        var resumed=TransportEvaluator.observe(r,OFF,result.state().paused(),observation(40,null,null,false,0,false),99);
        assertEquals(0,resumed.lostAmount()); assertEquals(0,resumed.state().interior().light());
    }
}
