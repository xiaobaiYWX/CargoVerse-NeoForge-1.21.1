package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.JsonParser;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

class TransportMechanicalTest {
    private static TransportSnapshot rules(String conditions,String abilities) {
        var p=TransportConfiguration.conditions(JsonParser.parseString(conditions),"cargo").compile();
        var c=TransportConfiguration.abilities(JsonParser.parseString(abilities),"container").compile();
        return new TransportSnapshot(1,p,c.capabilities(),c.thermalControl(),TransportCalibration.DEFAULT);
    }
    private static final String FRAGILE="\"cargoverse:fragile\":{\"max_velocity_change\":10,\"damage_amount\":1}";
    private static final String UPRIGHT="\"cargoverse:keep_upright\":{\"max_tilt_degrees\":15,\"loss\":{\"grace_ticks\":60,\"interval_ticks\":100,\"amount\":2}}";
    private static TransportObservation tilt(long tick,Double angle) {
        return new TransportObservation(tick,"body",null,null,false,0,null,angle,null,null);
    }
    private static void velocity(TransportImpactSampler.Samples w,long tick,double x) { w.sample(tick,tick,"body",x,0,0); }
    @Test void cushioningAddsTwoOrEightToTheCargoTenWithoutChangingItsIntrinsicRule() {
        for(int bonus:new int[]{0,2,8}) {
            var r=rules("{"+FRAGILE+"}","{\"cargoverse:cushioning\":{\"velocity_change_bonus\":"+bonus+"}}");
            assertEquals(10,r.properties().impact().tolerance()); assertEquals(10+bonus,TransportAbilityResponse.impactTolerance(r));
            var equal=TransportEvaluator.observeImpact(r,TransportState.EMPTY,new TransportObservation.ImpactEvent(1,10+bonus),100);
            assertEquals(0,equal.lostAmount());
            var larger=TransportEvaluator.observeImpact(r,equal.state(),new TransportObservation.ImpactEvent(1,10+bonus+.01),100);
            assertEquals(1,larger.lostAmount());
            assertEquals(0,TransportEvaluator.observeImpact(r,larger.state(),new TransportObservation.ImpactEvent(1,1000),99).lostAmount());
        }
    }
    @Test void sustainedAccelerationBillsOnlyOneEventEvenAcrossSeveralSeconds() {
        var r=rules("{"+FRAGILE+"}","{}");
        var sampler=new TransportImpactSampler.Samples(TransportImpactSampler.State.INITIAL,r.calibration().motion(),TransportAbilityResponse.impactTolerance(r)); var state=TransportState.EMPTY; int lost=0;
        for(int tick=0;tick<=200;tick+=10) {
            velocity(sampler,tick,tick*3.0);
            var result=TransportEvaluator.observeImpact(r,state,sampler.event(),100-lost);
            state=result.state(); lost+=result.lostAmount();
        }
        assertEquals(1,lost); assertEquals(1,sampler.eventSequence()); assertTrue(state.impactSettled());
    }
    @Test void quietRecoveryAllowsANewHitButPausingNeverRebillsTheOldOne() {
        var r=rules("{"+FRAGILE+"}","{}"); var sampler=new TransportImpactSampler.Samples(TransportImpactSampler.State.INITIAL,r.calibration().motion(),10);
        var state=TransportState.EMPTY; int lost=0;
        for(int tick=0;tick<=30;tick+=10) {
            double speed=tick==0?0:tick<30?12:24;
            velocity(sampler,tick,speed);
            var result=TransportEvaluator.observeImpact(r,state,sampler.event(),100-lost);
            state=result.state(); lost+=result.lostAmount();
        }
        assertEquals(2,lost);
        var session=new TransportSession(r,OFF,state,sampler.checkpoint());
        var saved=TransportJson.writeSession(session);
        assertFalse(saved.getAsJsonObject("impact_sampler").has("history"));
        var restored=TransportJson.restoreSession(saved,"load"); assertFalse(restored.quarantined());
        assertTrue(restored.value().state().impactSettled()); assertFalse(restored.value().impactSampler().armed());
        var resumed=new TransportImpactSampler.Samples(restored.value().impactSampler(),r.calibration().motion(),10);
        velocity(resumed,1000,1000);
        assertNull(resumed.event());
        assertEquals(0,TransportEvaluator.observeImpact(r,restored.value().state(),resumed.event(),98).lostAmount());
    }
    @Test void tiltRequiresSustainedExcessAngleAndHasNoImpactDependency() {
        var r=rules("{"+UPRIGHT+"}","{}"); var state=TransportEvaluator.initialize(r,tilt(0,16.0));
        int lost=0;
        for(int tick=20;tick<=160;tick+=20) {
            var result=TransportEvaluator.observe(r,OFF,state,tilt(tick,16.0),100-lost);
            state=result.state(); lost+=result.lostAmount();
            if(tick<160) assertEquals(0,lost);
        }
        assertEquals(2,lost); assertFalse(state.violationTimers().containsKey(IMPACT));
        var equal=TransportEvaluator.observe(r,OFF,TransportEvaluator.initialize(r,tilt(0,15.0)),tilt(20,15.0),100);
        assertEquals(0,equal.lostAmount()); assertFalse(equal.state().violationTimers().containsKey(TILT));
    }
    @Test void unknownTiltAndPauseDoNotSpendOrResetItsBudget() {
        var r=rules("{"+UPRIGHT+"}","{}");
        var first=TransportEvaluator.observe(r,OFF,TransportEvaluator.initialize(r,tilt(0,90.0)),tilt(20,90.0),100);
        assertEquals(40,first.state().violationTimers().get(TILT).graceRemaining());
        var unknown=TransportEvaluator.observe(r,OFF,first.state(),tilt(40,null),100);
        assertEquals(TransportEvaluator.Risk.UNKNOWN,unknown.risks().get(TILT));
        assertEquals(first.state().violationTimers(),unknown.state().violationTimers());
        var raw=TransportJson.writeState(unknown.state()); var restored=TransportJson.restoreState(raw,r,"tilt");
        assertFalse(restored.quarantined()); assertEquals(unknown.state().paused(),restored.value());
        var resume=TransportEvaluator.observe(r,OFF,restored.value(),tilt(1000,90.0),100);
        assertEquals(0,resume.lostAmount()); assertEquals(unknown.state().violationTimers(),resume.state().violationTimers());
    }
    @Test void orientationControlOnlyCorrectsInternalTiltAndDoesNotCushionTheHit() {
        var r=rules("{"+FRAGILE+","+UPRIGHT+"}","{\"cargoverse:orientation_control\":{}}");
        var auto=r.defaultSettings(); var initial=TransportEvaluator.initialize(r,auto,tilt(0,90.0));
        assertEquals(0,initial.interior().tiltDegrees());
        var safe=TransportEvaluator.observe(r,auto,initial,tilt(20,90.0),100);
        assertEquals(0,safe.lostAmount()); assertFalse(safe.state().violationTimers().containsKey(TILT));
        assertEquals(1,TransportEvaluator.observeImpact(r,safe.state(),new TransportObservation.ImpactEvent(1,12),100).lostAmount());
        var off=TransportEvaluator.observe(r,OFF,safe.state(),tilt(40,90.0),100);
        assertEquals(90,off.state().interior().tiltDegrees());
        assertFalse(off.state().violationTimers().containsKey(TILT));
        var stillOff=TransportEvaluator.observe(r,OFF,off.state(),tilt(60,90.0),100);
        assertEquals(40,stillOff.state().violationTimers().get(TILT).graceRemaining());
        var unknown=TransportEvaluator.observe(r,auto,safe.state(),tilt(40,null),100);
        assertNull(unknown.state().interior().tiltDegrees());
        assertEquals(TransportEvaluator.Risk.UNKNOWN,unknown.risks().get(TILT));
        var labels=TransportLabels.capabilities(r.capabilities(),false);
        assertEquals(labels,TransportLabels.parse(String.join(",",labels)));
    }
    @Test void unrestrictedTiltIsInactiveAndZeroTiltIsARealBoundary() {
        var loss="\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}";
        assertEquals(TransportProperties.NONE,rules("{\"cargoverse:keep_upright\":{\"max_tilt_degrees\":180,"+loss+"}}","{}").properties());
        var r=rules("{\"cargoverse:keep_upright\":{\"max_tilt_degrees\":0,"+loss+"}}","{}");
        var result=TransportEvaluator.observe(r,OFF,TransportEvaluator.initialize(r,tilt(0,.1)),tilt(20,.1),100);
        assertEquals(1,result.lostAmount()); assertEquals(Map.of(TILT,1),result.losses());
    }
    @Test void obsoleteMechanicalUnitsAreRejectedInsteadOfReinterpreted() {
        assertThrows(IllegalArgumentException.class,()->rules("{\"cargoverse:fragile\":{\"max_acceleration\":40,\"damage_amount\":1}}","{}"));
        assertThrows(IllegalArgumentException.class,()->rules("{}","{\"cargoverse:cushioning\":{\"transmission_ratio\":0.4}}"));
        assertThrows(IllegalArgumentException.class,()->TransportJson.properties(JsonParser.parseString("{\"impact\":{\"tolerance\":3,\"damage_amount\":1}}").getAsJsonObject(),"old_j"));
        var r=rules("{"+FRAGILE+"}","{}"); var raw=TransportJson.writeSnapshot(r); raw.addProperty("format_version",2);
        var old=TransportJson.restoreSnapshot(raw,"old"); assertTrue(old.quarantined()); assertEquals(raw,old.raw());
        var sampler=TransportJson.writeImpactState(TransportImpactSampler.State.INITIAL); sampler.addProperty("format_version",1);
        assertTrue(TransportJson.restoreImpactState(sampler,"old_motion").quarantined());
    }
}
