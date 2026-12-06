package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.client.effect.animation.ContinuousRotationPhase;
import cn.or15.cargoverse.client.effect.animation.NavigationGuideCogAnimation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContinuousRotationPhaseTest {
    @Test void lowSpeedChangePreservesAngleInsteadOfReevaluatingElapsedTime() {
        var phase = new ContinuousRotationPhase();
        double time = 200000;
        float before = phase.angleDegrees(time, 0.1F, 22.5F);
        phase.changeSpeed(time, 0.1F, 0.12F);
        assertSameAngle(before, phase.angleDegrees(time, 0.12F, 22.5F));
        assertSameAngle(before + 0.036F, phase.angleDegrees(time + 1, 0.12F, 22.5F));
        // The old formula jumps by 120 degrees despite this being a tiny RPM change.
        assertTrue(Math.abs(wrap(NavigationGuideCogAnimation.angleDegrees((float) time, 0.12F, 22.5F)
            - before)) > 100);
    }

    @Test void manyRampUpdatesStopsAndReversalsKeepTheAngleContinuous() {
        var phase = new ContinuousRotationPhase();
        float speed = 64;
        double time = 50000;
        for (float next : new float[]{60, 32, 10, 0.1F, 0.12F, 0.09F, 0, -0.1F, -32, -64, 0, 64}) {
            float before = phase.angleDegrees(time, speed, 0);
            phase.changeSpeed(time, speed, next);
            assertSameAngle(before, phase.angleDegrees(time, next, 0));
            assertSameAngle(before + next * 0.3F, phase.angleDegrees(time + 1, next, 0));
            speed = next;
            time += 1;
        }
    }

    @Test void meshingCogsRetainTheirHalfToothPhaseDuringVariableSpeed() {
        var guide = new ContinuousRotationPhase();
        var neighbour = new ContinuousRotationPhase();
        float speed = 0;
        double time = 10000;
        for (float next : new float[]{64, 32, 0.1F, 0.12F, 0, -0.1F, -32, -64}) {
            guide.changeSpeed(time, speed, next);
            neighbour.changeSpeed(time, -speed, -next);
            for (double partial : new double[]{0, 0.25, 0.5, 0.75, 1}) {
                assertSameAngle(22.5F, guide.angleDegrees(time + partial, next, 22.5F)
                    + neighbour.angleDegrees(time + partial, -next, 0));
            }
            speed = next;
            time += 3;
        }
    }

    @Test void flywheelOffsetProducesTheSameContinuousAngleAsTheFallbackRenderer() {
        var phase = new ContinuousRotationPhase();
        phase.changeSpeed(90000, 64, 0.1F);
        assertSameAngle(phase.angleDegrees(90000.5, 0.1F, 22.5F),
            (float) (90000.5 * 0.1F * 0.3) + phase.offsetDegrees() + 22.5F);
    }

    @Test void flywheelWithADifferentClockEpochStillMatchesTheFallbackRenderer() {
        var phase = new ContinuousRotationPhase();
        phase.changeSpeed(10000, 64, 0.12F);
        double catnipTime = 10000.5;
        double flywheelTime = 37.5;
        float offset = phase.offsetForClock(catnipTime, flywheelTime, 0.12F, 0.12F);
        assertSameAngle(phase.angleDegrees(catnipTime, 0.12F, 22.5F),
            (float) (flywheelTime * 0.12F * 0.3) + offset + 22.5F);
        assertSameAngle(phase.angleDegrees(catnipTime + 1, 0.12F, 22.5F),
            (float) ((flywheelTime + 1) * 0.12F * 0.3) + offset + 22.5F);
    }

    private static void assertSameAngle(float expected, float actual) {
        assertEquals(0, wrap(actual - expected), 0.001F);
    }
    private static float wrap(float angle) { return ((angle + 180) % 360 + 360) % 360 - 180; }
}
