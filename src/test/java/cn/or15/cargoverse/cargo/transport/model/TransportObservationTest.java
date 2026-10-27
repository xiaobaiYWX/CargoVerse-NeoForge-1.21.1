package cn.or15.cargoverse.cargo.transport.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportImpactSampler.*;

class TransportObservationTest {
    private static final TransportCalibration K=TransportCalibration.DEFAULT;
    private static Window window() { return new Window(State.INITIAL,K.motion(),10); }
    private static void observe(Window w,long tick,double velocity) { w.sample(tick,tick,"body",velocity,0,0); }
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

    @Test void restAndConstantVectorVelocityHaveNoImpactRegardlessOfSpeed() {
        var w=window(); observe(w,0,100);
        for(int tick=1;tick<60;tick++) {
            observe(w,tick,100);
            assertEquals(0,w.velocityChange()); assertEquals(0,w.event().sequence());
            assertTrue(w.sampleCount()<=5); assertTrue(w.comparisonCount()<=4);
        }
    }
    @Test void exactToleranceIsSafeButStrictlyGreaterStartsOneEvent() {
        var w=window(); observe(w,0,0); observe(w,1,10);
        assertEquals(0,w.event().sequence()); observe(w,2,10.01);
        assertEquals(1,w.event().sequence()); assertEquals(10.01,w.event().peak(),1e-12);
    }
    @Test void equalSpeedTurnaroundIsARealVectorChange() {
        var w=window(); observe(w,0,10); observe(w,1,-10);
        assertEquals(20,w.velocityChange()); assertEquals(1,w.event().sequence());
    }
    @Test void returningToTheInitialSpeedDoesNotHideOrDuplicateTheHit() {
        var w=window(); observe(w,0,0); observe(w,1,12);
        for(int tick=2;tick<=4;tick++) { observe(w,tick,0); assertEquals(1,w.event().sequence()); }
        for(int tick=5;tick<=10;tick++) observe(w,tick,0);
        assertFalse(w.active()); observe(w,11,12); assertEquals(2,w.event().sequence());
    }
    @Test void diameterIncludesOlderPairsAndDropsTheirMaximumExactlyWhenTheyExpire() {
        var w=window(); observe(w,0,0); observe(w,1,20);
        for(int tick=2;tick<=4;tick++) { observe(w,tick,10); assertEquals(20,w.velocityChange()); }
        observe(w,5,10); assertEquals(10,w.velocityChange());
        observe(w,6,10); assertEquals(0,w.velocityChange());
    }
    @Test void shortWindowIgnoresSlowChangesButCapturesChangesSpreadOverFourTicks() {
        var slow=window(); var fast=window(); observe(slow,0,0); observe(fast,0,0);
        for(int tick=1;tick<=100;tick++) {
            observe(slow,tick,tick*.6); observe(fast,tick,tick*3.0);
            assertEquals(0,slow.eventSequence());
            assertEquals(tick<4?0:1,fast.eventSequence());
            if(tick>=4) { assertEquals(2.4,slow.velocityChange(),1e-10); assertEquals(12,fast.velocityChange(),1e-10); }
        }
    }
    @Test void cachedOrStaleProviderSamplesCannotGenerateNewEvents() {
        var w=window(); observe(w,0,0);
        assertFalse(w.sample(0,0,"body",100,0,0)); assertNull(w.velocityChange());
        assertTrue(w.sample(1,0,"body",100,0,0)); assertNull(w.event()); assertFalse(w.armed());
    }
    @Test void restartAndCarrierChangeClearHistoryAndWaitForAFreshQuietWindow() {
        var w=window(); observe(w,0,0); observe(w,1,12);
        var restored=TransportJson.restoreImpactState(TransportJson.writeImpactState(w.checkpoint()),"event");
        assertFalse(restored.quarantined()); assertEquals(1,restored.value().eventSequence());
        w=new Window(restored.value(),K.motion(),10); assertEquals(0,w.sampleCount());
        observe(w,1000,100);
        for(int tick=1001;tick<1008;tick++) { observe(w,tick,100); assertNull(w.event()); }
        observe(w,1008,100); assertTrue(w.armed());
        observe(w,1009,112); assertEquals(2,w.event().sequence());
        w.sample(1010,1010,"other-body",500,0,0); assertNull(w.event()); assertFalse(w.armed());
        observe(w,2000,-1000); assertNull(w.event()); assertFalse(w.armed());
    }
    @Test void incrementalWindowMatchesBruteForceAcrossExpiryAndResetsForFrozenWindowSizes() {
        var random=new java.util.Random(20261026); int checked=0;
        for(int size:new int[]{1,4,20,100}) {
            var w=new Window(State.INITIAL,new TransportCalibration.Motion(size,5),10);
            var reference=new java.util.ArrayList<double[]>();
            for(int tick=0;tick<3000;tick++) {
                String key="body-"+tick/143;
                if(tick%143==0) reference.clear();
                long now=tick;
                reference.removeIf(v->now-v[0]>size);
                double x=random.nextDouble()*40-20,y=random.nextDouble()*40-20,z=random.nextDouble()*40-20;
                w.sample(tick,tick,key,x,y,z); reference.add(new double[]{tick,x,y,z});
                double expected=0;
                for(int i=0;i<reference.size();i++) for(int j=i+1;j<reference.size();j++) {
                    var a=reference.get(i); var b=reference.get(j);
                    double dx=a[1]-b[1],dy=a[2]-b[2],dz=a[3]-b[3];
                    expected=Math.max(expected,dx*dx+dy*dy+dz*dz);
                }
                if(reference.size()>1) assertEquals(Math.sqrt(expected),w.velocityChange(),0);
                else assertNull(w.velocityChange());
                assertTrue(w.sampleCount()<=size+1); assertTrue(w.comparisonCount()<=size); checked++;
            }
        }
        assertEquals(12000,checked);
    }
}
