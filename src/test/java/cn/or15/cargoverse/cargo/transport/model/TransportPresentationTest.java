package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportEvaluator.Risk.*;

class TransportPresentationTest {
    @Test void intrinsicTraitsStayPresentWhenAContainerCoversTheRequirement() {
        var p=new TransportProperties(new TransportProperties.LevelLoss(2,loss(20,1)),
            new TransportProperties.LevelLoss(2,loss(20,1)),new TransportProperties.Impact(3,1),
            loss(20,1),new TransportProperties.Light(5,loss(20,1)),
            new TransportProperties.Range(10.0,60.0,loss(20,1)),
            new TransportProperties.Range(.5,1.5,loss(20,1)),
            new TransportProperties.Aging(100,new TransportProperties.Rates(List.of(20.0,40.0),List.of(.2,.5,1.0)),loss(20,1)));
        int mask=TransportPresentation.traits(p);
        assertEquals(4095 ^ TransportPresentation.Trait.FRAGMENTS.bit(),mask);
        var rules=snapshot(p,new TransportCapabilities(2,2,3,3,2,3,3));
        var state=TransportEvaluator.initialize(rules,at(0));
        var result=TransportEvaluator.observe(rules,OFF,state,at(20),100);
        assertEquals(SAFE,result.risks().get(CONTAINMENT));
        assertEquals(mask,TransportPresentation.traits(rules.properties()));
        var compact=TransportPresentation.compactTraitKeys(p);
        assertTrue(compact.contains(TransportPresentation.PREFIX+"property.temperature_sensitive"));
        assertTrue(compact.contains(TransportPresentation.PREFIX+"property.pressure_sensitive"));
        assertTrue(compact.contains(TransportPresentation.PREFIX+"property.perishable_refrigerate"));
        assertEquals(8,compact.size());
    }
    @Test void refrigerationRequiresARealSlowerSectionInsideTheSafeTemperatureBand() {
        var aging=new TransportProperties.Aging(100,new TransportProperties.Rates(List.of(20.0),List.of(.2,1.0)),loss(20,1));
        var unsafeCold=new TransportProperties(null,null,null,null,null,new TransportProperties.Range(20.0,60.0,loss(20,1)),null,aging);
        assertEquals(0,TransportPresentation.traits(unsafeCold)&TransportPresentation.Trait.REFRIGERATE.bit());
        var sameRates=new TransportProperties(null,null,null,null,null,null,null,
            new TransportProperties.Aging(100,new TransportProperties.Rates(List.of(20.0),List.of(.5,.5)),loss(20,1)));
        assertEquals(0,TransportPresentation.traits(sameRates)&TransportPresentation.Trait.REFRIGERATE.bit());
    }
    @Test void reportsSeparateMotionAndEnvironmentAndNeverRefreshEmptyOrUnrelatedReadings() {
        var state=TransportState.EMPTY;
        var env=new TransportEvaluator.Evaluation(state,1,Map.of(WATER,LOSS,IMPACT,UNKNOWN),Map.of(WATER,1));
        var report=TransportReport.EMPTY.update(20,env,false);
        assertNull(report.current(IMPACT,20));
        assertEquals(1,report.current(WATER,20).lostAmount());
        var impact=new TransportEvaluator.Evaluation(state,2,Map.of(IMPACT,LOSS),Map.of(IMPACT,2));
        report=report.update(21,impact,true);
        assertEquals(20,report.current(WATER,21).tick());
        assertEquals(2,report.current(IMPACT,21).lostAmount());
        report=report.update(30,new TransportEvaluator.Evaluation(state,0,Map.of(),Map.of()),false);
        assertNull(report.current(IMPACT,24));
        assertNull(report.current(WATER,41));
        assertNull(report.current(WATER,19));
    }
    @Test void pausedRestoredAndStaleReportsCannotPromiseSafetyOrReplayLoss() {
        var p=new TransportProperties(null,null,new TransportProperties.Impact(3,1),loss(20,1),null,null,null,null);
        var env=new TransportEvaluator.Evaluation(TransportState.EMPTY,0,Map.of(WATER,SAFE),Map.of());
        var impact=new TransportEvaluator.Evaluation(TransportState.EMPTY,1,Map.of(IMPACT,LOSS),Map.of(IMPACT,1));
        var session=new TransportSession(snapshot(p),OFF,TransportState.EMPTY,TransportImpactSampler.State.INITIAL,
            TransportReport.EMPTY.update(20,env,false).update(20,impact,true));
        var current=TransportPresentation.statuses(session,20,true);
        assertEquals(IMPACT,current.getFirst().factor()); assertEquals(LOSS,current.getFirst().risk());
        assertEquals(1,current.getFirst().lostAmount());
        assertTrue(TransportPresentation.statuses(session,20,false).stream().allMatch(s->s.risk()==UNKNOWN));
        assertTrue(TransportPresentation.statuses(session,41,true).stream().allMatch(s->s.risk()==UNKNOWN));
        assertEquals(TransportReport.EMPTY,session.paused().report());
        assertEquals(TransportReport.EMPTY,TransportJson.restoreSession(TransportJson.writeSession(session),"saved").value().report());
        assertEquals(session.rules(),session.paused().rules());
    }
    @Test void capabilitiesHaveSevenNeutralDimensionsAndFormattingCannotLeakPrecisionTails() {
        var names=TransportPresentation.capabilities(TransportCapabilities.NONE);
        assertEquals(7,names.size());
        assertEquals(List.of("0"),names.get(2).arguments());
        assertTrue(names.stream().noneMatch(l->l.key().contains("defect")));
        assertEquals("0.3",TransportPresentation.number(.1+.2));
        assertEquals("0",TransportPresentation.number(1.42e-14));
        assertThrows(IllegalArgumentException.class,()->TransportPresentation.number(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->TransportPresentation.traitKeys(TransportPresentation.ALL_TRAITS+1));
    }
    @Test void mechanicalReadingsUseFinalToleranceAndExpireIndependently() {
        var p=TransportConfiguration.conditions(com.google.gson.JsonParser.parseString("""
            {"cargoverse:fragile":{"max_velocity_change":10,"damage_amount":1},
             "cargoverse:keep_upright":{"max_tilt_degrees":15,
                 "loss":{"grace_ticks":60,"interval_ticks":100,"amount":2}}}
            """),"cargo").compile();
        var rules=snapshot(p,new TransportCapabilities(0,0,3,0,0,0,0));
        var state=TransportState.EMPTY.withStructure(new TransportInteriorState.Structure(12.04,16.06));
        var report=TransportReport.EMPTY
            .update(20,new TransportEvaluator.Evaluation(state,0,Map.of(TILT,EXPOSED),Map.of()),false)
            .update(20,new TransportEvaluator.Evaluation(state,0,Map.of(IMPACT,SAFE),Map.of()),true);
        var session=new TransportSession(rules,OFF,state,TransportImpactSampler.State.INITIAL,report);
        var current=TransportPresentation.mechanicalReadings(session,20,true);
        assertEquals(List.of("12","18"),current.getFirst().arguments());
        assertEquals(List.of("16.1","15"),current.getLast().arguments());
        var staleMotion=TransportPresentation.mechanicalReadings(session,23,true);
        assertEquals("---",staleMotion.getFirst().arguments().getFirst());
        assertEquals("16.1",staleMotion.getLast().arguments().getFirst());
        assertTrue(TransportPresentation.mechanicalReadings(session,41,true).stream()
            .allMatch(line->line.arguments().getFirst().equals("---")));
        assertTrue(TransportPresentation.mechanicalReadings(session,20,false).stream()
            .allMatch(line->line.arguments().getFirst().equals("---")));
        assertTrue(TransportPresentation.mechanicalReadings(session.paused(),20,true).stream()
            .allMatch(line->line.arguments().getFirst().equals("---")));
    }
    @Test void ordinaryCargoHasNoInventedTraitsOrStatuses() {
        assertEquals(0,TransportPresentation.traits(TransportProperties.NONE));
        assertTrue(TransportPresentation.compactTraitKeys(TransportProperties.NONE).isEmpty());
        assertTrue(TransportPresentation.statuses(TransportSession.draft(TransportProperties.NONE),0,true).isEmpty());
    }
    @Test void previewDistinguishesStructuralGapsFromObservedImpactOrWaterDamage() {
        var p=new TransportProperties(new TransportProperties.LevelLoss(2,loss(20,1)),
            new TransportProperties.LevelLoss(2,loss(20,1)),new TransportProperties.Impact(3,1),loss(20,1),null,null,null,null);
        var gaps=TransportPresentation.loadingGaps(p,TransportCapabilities.NONE);
        assertEquals(3,gaps.size());
        assertEquals(List.of("2","0"),gaps.getFirst().arguments());
        assertTrue(gaps.stream().noneMatch(line->line.key().contains("impact") || line.key().contains("loss")));
        assertTrue(TransportPresentation.loadingGaps(p,new TransportCapabilities(2,2,0,0,0,0,0)).isEmpty());
    }
}
