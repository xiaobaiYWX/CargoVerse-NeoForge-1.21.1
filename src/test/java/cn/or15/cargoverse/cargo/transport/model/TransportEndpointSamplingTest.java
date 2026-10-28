package cn.or15.cargoverse.cargo.transport.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TransportEndpointSamplingTest {
    private static TransportImpactSampler.Samples samples() {
        return new TransportImpactSampler.Samples(TransportImpactSampler.State.INITIAL,TransportCalibration.DEFAULT.motion(),10);
    }
    private static void sample(TransportImpactSampler.Samples s,long tick,double velocity) { s.sample(tick,tick,"body",velocity,0,0); }
    @Test void onlyTenTickEndpointsAreReadAndAHiddenRoundTripIsAnAcceptedMiss() {
        var s=samples(); sample(s,0,0);
        for(int tick=1;tick<10;tick++) {
            assertFalse(s.due(tick)); assertFalse(s.sample(tick,tick,"body",100,0,0));
            assertEquals(1,s.sampleCount()); assertNull(s.velocityChange());
        }
        sample(s,10,0); assertEquals(0,s.velocityChange()); assertEquals(0,s.event().sequence());
        assertEquals(1,s.comparisonCount()); assertEquals(2,s.sampleCount());
    }
    @Test void thresholdIsStrictAndVectorsIncludeTurnsAtConstantSpeed() {
        var s=samples(); sample(s,0,0); sample(s,10,10); assertEquals(0,s.event().sequence());
        sample(s,20,-10); assertEquals(20,s.velocityChange()); assertEquals(1,s.event().sequence());
    }
    @Test void oneSafeComparisonEndsAnEventAndContinuousExceedanceDoesNotRepeatIt() {
        var s=samples(); sample(s,0,0); sample(s,10,11); sample(s,20,30); sample(s,30,50);
        assertEquals(1,s.eventSequence()); assertEquals(20,s.peak());
        sample(s,40,50); assertFalse(s.active()); sample(s,50,61); assertEquals(2,s.eventSequence());
    }
    @Test void discontinuityAndRestartNeedANewBaselineAndSafePairBeforeRearming() {
        var s=samples(); sample(s,0,0); sample(s,10,20); sample(s,100,1000);
        assertFalse(s.armed()); assertNull(s.event()); sample(s,110,1000); assertTrue(s.armed());
        s.sample(120,120,"other-body",5000,0,0); assertFalse(s.armed()); assertNull(s.event());
        var resumed=new TransportImpactSampler.Samples(s.checkpoint().paused(),TransportCalibration.DEFAULT.motion(),10);
        sample(resumed,1000,1000); assertNull(resumed.event()); sample(resumed,1010,1000); assertTrue(resumed.armed());
        sample(resumed,1020,1020); assertEquals(2,resumed.eventSequence());
    }
    @Test void steadyTravelHasConstantSpaceAndOnlyOneComparisonPerAcceptedSample() {
        var s=samples();
        for(int tick=0;tick<=1000;tick+=10) { sample(s,tick,100); assertTrue(s.sampleCount()<=2); assertTrue(s.comparisonCount()<=1); }
        assertEquals(0,s.eventSequence()); assertEquals(0,s.velocityChange());
        assertThrows(IllegalArgumentException.class,()->sample(s,999,100));
    }
}
