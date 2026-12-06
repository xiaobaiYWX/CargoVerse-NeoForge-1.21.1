package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;

class TransportArchitectureTest {
    @Test void directProtectionAndStateResponsesHaveSeparateResponsibilities() {
        var capabilities = new TransportCapabilities(2, 2, 2, 3, 1, 2);
        var rules = snapshot(TransportProperties.NONE, capabilities);
        assertEquals(new TransportAbilityResponse.DirectProtection(2,2),TransportAbilityResponse.direct(capabilities));
        assertEquals(TransportProperties.NONE, rules.properties());
        assertTrue(TransportPresentation.factors(rules.properties()).isEmpty());
    }

    @Test void zeroCapabilitiesDoNotChangeCushioningOrLight() {
        var c=TransportCapabilities.NONE; var k=TransportCalibration.DEFAULT;
        assertEquals(0,TransportAbilityResponse.velocityToleranceBonus(c,k));
        assertEquals(15,TransportAbilityResponse.internalLight(c,k,15));
    }

    @Test void conversionUsesTheFrozenCalibrationAndSurvivesSaveRoundTrip() {
        var defaults = TransportCalibration.DEFAULT;
        var custom = new TransportCalibration("test_scale", List.of(0.0,2.0,4.0,6.0),
            List.of(600.0, 1200.0, 2400.0, 4800.0), List.of(0.0, .2, .4, .8),
            List.of(0, 3, 6, 12), defaults.environment(), defaults.motion());
        var abilities = TransportConfiguration.abilities(com.google.gson.JsonParser.parseString(
            "{\"cargoverse:cushioning\":{\"level\":3,\"velocity_change_bonus\":6}}"), "current").compile();
        var rules = new TransportSnapshot(1, TransportProperties.NONE, abilities.capabilities(), null, custom);
        var restored = TransportJson.snapshot(TransportJson.writeSnapshot(rules), "test");
        assertEquals(custom, restored.calibration());
        assertEquals(6,TransportAbilityResponse.velocityToleranceBonus(restored.capabilities(),restored.calibration()));
    }

    @Test void cushioningIncreasesToleranceNotTheMeasuredVelocityOrAnImmunityFlag() {
        var properties = new TransportProperties(null, null, new TransportProperties.Impact(3, 1),
            null, null, null, null, null);
        for (int level : new int[]{2, 3}) {
            var rules = snapshot(properties, new TransportCapabilities(0, 0, level, 0, 0, 0));
            var result = TransportEvaluator.observeImpact(rules, TransportState.EMPTY,
                new TransportObservation.ImpactEvent(1, 10), 100);
            assertEquals(level == 2 ? 1 : 0, result.lostAmount());
            assertEquals(properties, rules.properties());
        }
        var strongest = snapshot(properties, new TransportCapabilities(0, 0, 3, 0, 0, 0));
        assertEquals(1, TransportEvaluator.observeImpact(strongest, TransportState.EMPTY,
            new TransportObservation.ImpactEvent(1, 20), 100).lostAmount());
    }

    @Test void finePowderUsesBinaryContainment() {
        var properties = new TransportProperties(new TransportProperties.LevelLoss(1, loss(20, 1)),
            null, null, null, null, null, null, null);
        for (int level : new int[]{0, 1}) {
            var rules = snapshot(properties, new TransportCapabilities(level, 0, 0, 0, 0, 0));
            var first = observation(0, null, null, false, 0, true);
            var result = TransportEvaluator.observe(rules, OFF, TransportEvaluator.initialize(rules, first),
                observation(20, null, null, false, 0, true), 100);
            assertEquals(level == 0 ? 1 : 0, result.lostAmount());
        }
    }

    @Test void requirementsAreGroupedWithoutDuplicatingRules() {
        var p=properties("{\"containment\":{\"required_level\":2,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}},\"temperature\":{\"min\":0,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}}}");
        assertSame(p.containment(),p.direct().containment());
        assertSame(p.temperature(),p.conditions().temperature());
        assertNull(p.conditions().impact());
        assertEquals(p,TransportJson.properties(TransportJson.writeProperties(p),"copy"));
    }

    @Test void interiorReadingsDistinguishUnknownFromZero() {
        var unknown=TransportInteriorState.UNKNOWN;
        assertNull(unknown.light());
        assertNull(unknown.tiltDegrees());
        var known=new TransportInteriorState(0,0.0);
        assertNotEquals(unknown,known);
        assertThrows(IllegalArgumentException.class,()->new TransportInteriorState(16,null));
        assertThrows(IllegalArgumentException.class,()->new TransportInteriorState(0,-1.0));
        assertThrows(IllegalArgumentException.class,()->new TransportInteriorState(0,181.0));
    }

    @Test void previousClimateAndInstantaneousReadingsAreNotPersisted() {
        var p=new TransportProperties(null,null,null,null,null,new TransportProperties.Range(0.0,60.0,loss(20,1)),new TransportProperties.Range(.5,1.5,loss(20,1)),null);
        var r=snapshot(p,new TransportCapabilities(0,2,0,1,0,1));
        var interior=new TransportInteriorState(5,30.0);
        var s=new TransportState(interior,0,java.util.Map.of(),0,false,at(0));
        var raw=TransportJson.writeState(s);
        assertEquals(6,raw.get("format_version").getAsInt());
        var restored=TransportJson.restoreState(raw,r,"interior");
        assertFalse(restored.quarantined()); assertNull(restored.value().previous());
        assertFalse(raw.has("internal_humidity"));
        assertNull(restored.value().interior().light());
        assertNull(restored.value().interior().tiltDegrees());
        raw.addProperty("format_version",1);
        var old=TransportJson.restoreState(raw,r,"old");
        assertTrue(old.quarantined()); assertEquals(raw,old.raw());
    }

    @Test void actualLightIsResolvedBeforeTheCargoConditionIsApplied() {
        var p=new TransportProperties(null,null,null,null,new TransportProperties.Light(5,loss(20,1)),null,null,null);
        var r=snapshot(p,new TransportCapabilities(0,0,0,0,0,2));
        var initial=observation(0,null,null,false,15,false);
        var result=TransportEvaluator.observe(r,OFF,TransportEvaluator.initialize(r,initial),observation(20,null,null,false,15,false),100);
        assertEquals(5,result.state().interior().light()); assertEquals(0,result.lostAmount());
    }

    @Test void velocityChangeAndTiltAreIndependent() {
        var zero=new TransportMechanics.Vector(0,0,0);
        var g=new TransportMechanics.Vector(0,-10,0);
        assertEquals(0,TransportMechanics.tilt(new TransportMechanics.Vector(0,1,0),g),1e-9);
        assertEquals(90,TransportMechanics.tilt(new TransportMechanics.Vector(1,0,0),g),1e-9);
        assertEquals(180,TransportMechanics.tilt(new TransportMechanics.Vector(0,-1,0),g),1e-9);
        assertNull(TransportMechanics.tilt(new TransportMechanics.Vector(0,1,0),zero));
        var k=TransportCalibration.DEFAULT.motion();
        var motion=new TransportImpactSampler.Samples(TransportImpactSampler.State.INITIAL,k,10);
        motion.sample(0,0,"body",0,0,0); assertNull(motion.velocityChange());
        motion.sample(10,10,"body",1,0,0);
        assertEquals(1,motion.velocityChange()); assertEquals(0,motion.event().sequence());
    }

    @Test void aCompliantLightReadingCancelsThePendingLossWindow() {
        var p=new TransportProperties(null,null,null,null,new TransportProperties.Light(5,loss(20,1)),null,null,null);
        var r=snapshot(p);
        var first=observation(0,null,null,false,15,false);
        var initial=TransportEvaluator.initialize(r,first);
        assertEquals(15,initial.interior().light());
        var result=TransportEvaluator.observe(r,OFF,initial,observation(20,null,null,false,0,false),100);
        assertEquals(0,result.state().interior().light());
        assertEquals(0,result.lostAmount());
        var tooBright=TransportEvaluator.observe(r,OFF,result.state(),observation(40,null,null,false,15,false),100);
        assertEquals(0,tooBright.lostAmount());
        var sustained=TransportEvaluator.observe(r,OFF,tooBright.state(),observation(60,null,null,false,15,false),100);
        assertEquals(1,sustained.lostAmount());
    }
}
