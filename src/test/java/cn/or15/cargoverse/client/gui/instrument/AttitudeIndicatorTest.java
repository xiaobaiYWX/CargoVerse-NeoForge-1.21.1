package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AttitudeIndicatorTest {
    @Test
    void noseUpLowersTheHorizonAndRightBankRotatesItCounterclockwise() {
        assertEquals(AttitudeIndicatorGeometry.SKY, colorAt(0, 0, 90, 30));
        assertEquals(AttitudeIndicatorGeometry.GROUND, colorAt(0, 0, 90, 90));
        assertEquals(AttitudeIndicatorGeometry.SKY, colorAt(0, 30, 90, 90));
        assertEquals(AttitudeIndicatorGeometry.GROUND, colorAt(90, 0, 90, 30));
        assertEquals(AttitudeIndicatorGeometry.SKY, colorAt(-90, 0, 90, 30));
        assertEquals(AttitudeIndicatorGeometry.GROUND, colorAt(180, 0, 90, 30));
    }

    @Test
    void circleMaskContainsEveryFillPixelAndMissingInputHasNoFalseLevelHorizon() {
        for (double roll : new double[]{0, 45, 90, 180}) {
            for (var span : AttitudeIndicatorGeometry.spans(roll, 20)) {
                assertTrue(span.width() > 0);
                for (int x = span.x(); x < span.x() + span.width(); x++) {
                    double dx = x + 0.5D - AttitudeIndicatorGeometry.CENTER_X;
                    double dy = span.y() + 0.5D - AttitudeIndicatorGeometry.CENTER_Y;
                    assertTrue(dx * dx + dy * dy <= AttitudeIndicatorGeometry.RADIUS
                        * AttitudeIndicatorGeometry.RADIUS + 1.0e-9D);
                }
            }
        }
        var empty = AttitudeIndicatorGeometry.spans(Double.NaN, 0);
        assertFalse(empty.isEmpty());
        assertTrue(empty.stream().allMatch(span -> span.color() == AttitudeIndicatorGeometry.EMPTY));
    }

    @Test
    void wrapCrossingTakesTheShortPathAndInterruptedAnimationContinues() {
        var state = new AttitudeIndicator().createAnimationState();
        long duration = AttitudeIndicator.TRANSITION_NANOS;
        assertEquals(179, state.sample(179, 0, 0).roll());
        assertEquals(179, state.sample(-179, 20, 0).roll());
        var halfway = state.sample(-179, 20, duration / 2);
        assertEquals(180, halfway.roll(), 1.0e-9D);
        assertEquals(10, halfway.pitch(), 1.0e-9D);
        assertEquals(180, state.sample(170, -20, duration / 2).roll(), 1.0e-9D);
        assertEquals(175, state.sample(170, -20, duration).roll(), 1.0e-9D);
        assertFalse(state.sample(0, Double.NaN, duration).available());
        assertEquals(0, state.sample(0, 0, duration).roll());
        assertEquals(90, AttitudeIndicatorGeometry.clampPitch(200));
    }

    private static int colorAt(double roll, double pitch, int x, int y) {
        return AttitudeIndicatorGeometry.spans(roll, pitch).stream()
            .filter(span -> span.y() == y && x >= span.x() && x < span.x() + span.width())
            .findFirst().orElseThrow().color();
    }
}
