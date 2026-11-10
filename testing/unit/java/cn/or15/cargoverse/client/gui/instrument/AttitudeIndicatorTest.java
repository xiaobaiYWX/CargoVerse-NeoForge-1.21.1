package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AttitudeIndicatorTest {
    @Test void horizonAndTickStripsHaveTheirOwnDepthBetweenFillAndTextureLayers() {
        double base = cn.or15.cargoverse.client.worldui.WorldUiRenderLayers.CONTENT;
        assertTrue(AttitudeIndicator.MARK_LAYER > 0);
        assertTrue(AttitudeIndicator.MARK_LAYER < AttitudeIndicator.SCALE_LAYER);
        assertTrue(AttitudeIndicator.SCALE_LAYER < AttitudeIndicator.FRAME_LAYER);
        assertTrue(AttitudeIndicator.FRAME_LAYER < AttitudeIndicator.POINTER_LAYER);
        for (int roll : new int[] {-180, -90, -30, 0, 45, 179}) {
            var mesh = AttitudeIndicatorGeometry.mesh(roll, 10);
            assertTrue(mesh.stream().anyMatch(q -> q.color() == AttitudeIndicatorGeometry.MARK));
            for (var quad : mesh) assertEquals(base + (quad.color() == AttitudeIndicatorGeometry.MARK
                ? AttitudeIndicator.MARK_LAYER : 0), AttitudeIndicator.fillOutward(base, quad.color()));
        }
        assertEquals(base, AttitudeIndicator.fillOutward(base, AttitudeIndicatorGeometry.EMPTY));
    }

    @Test void tickDepthSeparationFollowsTheSurfaceNormalAtAnyMountingAngle() {
        for (double angle : new double[] {0, .7, Math.PI, -1.2}) {
            var normal = new net.minecraft.world.phys.Vec3(0, Math.sin(angle), Math.cos(angle));
            var right = new net.minecraft.world.phys.Vec3(1, 0, 0);
            var down = right.cross(normal);
            var anchor = new cn.or15.cargoverse.worldui.SurfaceAnchor(net.minecraft.core.BlockPos.ZERO, "attitude",
                new net.minecraft.world.phys.Vec3(100, 70, -30), right, down, normal,
                1, 1, 128, 122, net.minecraft.core.Direction.SOUTH);
            double base = .002;
            var background = anchor.point(64, 61, base);
            var tick = anchor.point(64, 61, AttitudeIndicator.fillOutward(base, AttitudeIndicatorGeometry.MARK));
            var delta = tick.subtract(background);
            assertEquals(AttitudeIndicator.MARK_LAYER, delta.dot(normal), 1e-12);
            assertEquals(0, delta.dot(right), 1e-12);
            assertEquals(0, delta.dot(down), 1e-12);
        }
    }

    @Test void completedAttitudeAnimationReusesTheSettledValueWithoutLosingWrapContinuity() {
        var state = new AttitudeIndicator().createAnimationState();
        state.sample(179, 0, 0);
        state.sample(-179, 20, 0);
        var settled = state.sample(-179, 20, AttitudeIndicator.TRANSITION_NANOS);
        assertEquals(181, settled.roll());
        for (int i = 0; i < 1000; i++)
            assertSame(settled, state.sample(-179, 20, AttitudeIndicator.TRANSITION_NANOS * 2));
        assertSame(state.sample(Double.NaN, 0, 0), state.sample(0, Double.NaN, 0));
    }

    @Test void denseStableInstancesKeepTheirMeshesAfterSharedLruEviction() {
        var instrument = new AttitudeIndicator();
        var states = new AttitudeIndicator.RenderState[1024];
        var meshes = new java.util.ArrayList<java.util.List<AttitudeIndicatorGeometry.Quad>>();
        for (int i = 0; i < states.length; i++) {
            states[i] = instrument.createRenderState();
            meshes.add(states[i].mesh(i % 360 - 180, i / 360 - 1));
        }
        for (int frame = 0; frame < 120; frame++) for (int i = 0; i < states.length; i++)
            assertSame(meshes.get(i), states[i].mesh(i % 360 - 180, i / 360 - 1));
    }

    @Test void instanceMeshChangesOnlyWithQuantizedPoseAndMissingInputDoesNotRetainOldGeometry() {
        var instrument = new AttitudeIndicator();
        var first = instrument.createRenderState();
        var second = instrument.createRenderState();
        var level = first.mesh(30, 10);
        assertSame(level, second.mesh(390, 10));
        assertSame(level, first.mesh(30.2, 10.2));
        assertNotSame(level, first.mesh(31, 10));
        assertSame(level, second.mesh(30, 10));
        assertTrue(first.mesh(Double.NaN, 10).stream().allMatch(q -> q.color() == AttitudeIndicatorGeometry.EMPTY));
        assertEquals(AttitudeIndicatorGeometry.mesh(30, 10), first.mesh(30, 10));
        assertEquals(AttitudeIndicatorGeometry.key(180, 200), AttitudeIndicatorGeometry.key(-180, 90));
    }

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
    void everyPolygonStaysInsideTheCircleAndMissingInputHasNoFalseLevelHorizon() {
        for (double roll : new double[]{0, 45, 90, 180}) {
            for (var quad : AttitudeIndicatorGeometry.mesh(roll, 20)) {
                for (var vertex : java.util.List.of(quad.a(), quad.b(), quad.c(), quad.d())) {
                    double dx = vertex.x() - AttitudeIndicatorGeometry.CENTER_X;
                    double dy = vertex.y() - AttitudeIndicatorGeometry.CENTER_Y;
                    assertTrue(dx * dx + dy * dy <= AttitudeIndicatorGeometry.RADIUS
                        * AttitudeIndicatorGeometry.RADIUS + 1.0e-9D);
                }
            }
        }
        var empty = AttitudeIndicatorGeometry.mesh(Double.NaN, 0);
        assertFalse(empty.isEmpty());
        assertTrue(empty.stream().allMatch(quad -> quad.color() == AttitudeIndicatorGeometry.EMPTY));
        assertEquals(31, empty.size());
    }

    @Test
    void analyticPolygonsMatchTheOriginalHorizonAndTickRules() {
        for (int roll : new int[]{-180, -120, -90, -45, 0, 30, 90, 179}) {
            for (int pitch : new int[]{-90, -30, 0, 20, 90}) {
                var mesh = AttitudeIndicatorGeometry.mesh(roll, pitch);
                assertTrue(mesh.size() < 120, "Excess geometry at " + roll + "/" + pitch + ": " + mesh.size());
                double radians = Math.toRadians(roll);
                for (double y = 10.5; y < 112; y += 4) {
                    for (double x = 13.5; x < 116; x += 4) {
                        double dx = x - 64, dy = y - 61;
                        if (dx * dx + dy * dy > 54.9 * 54.9) continue;
                        int expected = originalColorAt(Math.cos(radians) * dx - Math.sin(radians) * dy,
                            Math.sin(radians) * dx + Math.cos(radians) * dy - pitch * 1.5);
                        int actual = colorAt(mesh, x, y);
                        assertEquals(expected, actual, "roll/pitch=" + roll + "/" + pitch + " x/y=" + x + "/" + y);
                    }
                }
            }
        }
    }

    @Test
    void interleavedInstrumentsReuseIndependentImmutableMeshes() {
        var first = AttitudeIndicatorGeometry.mesh(0, 0);
        var second = AttitudeIndicatorGeometry.mesh(90, 20);
        for (int i = 0; i < 1000; i++) {
            assertSame(first, AttitudeIndicatorGeometry.mesh(360, 0));
            assertSame(second, AttitudeIndicatorGeometry.mesh(90, 20));
        }
        assertSame(second, AttitudeIndicatorGeometry.mesh(90.2, 20.2));
        assertSame(AttitudeIndicatorGeometry.mesh(Double.NaN, 0), AttitudeIndicatorGeometry.mesh(0, Double.NaN));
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
        return colorAt(AttitudeIndicatorGeometry.mesh(roll, pitch), x + 0.5, y + 0.5);
    }

    private static int colorAt(java.util.List<AttitudeIndicatorGeometry.Quad> mesh, double x, double y) {
        int color = 0;
        for (var quad : mesh) {
            if (triangle(quad.a(), quad.b(), quad.c(), x, y) || triangle(quad.a(), quad.c(), quad.d(), x, y)) color = quad.color();
        }
        return color;
    }

    private static boolean triangle(AttitudeIndicatorGeometry.Point a, AttitudeIndicatorGeometry.Point b,
                                     AttitudeIndicatorGeometry.Point c, double x, double y) {
        double area = cross(a, b, c.x(), c.y());
        if (Math.abs(area) < 1e-10) return false;
        double s1 = cross(a, b, x, y), s2 = cross(b, c, x, y), s3 = cross(c, a, x, y);
        return area < 0 ? s1 <= 1e-8 && s2 <= 1e-8 && s3 <= 1e-8 : s1 >= -1e-8 && s2 >= -1e-8 && s3 >= -1e-8;
    }

    private static double cross(AttitudeIndicatorGeometry.Point a, AttitudeIndicatorGeometry.Point b, double x, double y) {
        return (b.x() - a.x()) * (y - a.y()) - (b.y() - a.y()) * (x - a.x());
    }

    /** Independent oracle from the removed per-pixel implementation. */
    private static int originalColorAt(double horizontal, double vertical) {
        if (Math.abs(vertical) < 0.75D) return AttitudeIndicatorGeometry.MARK;
        long step = Math.round(vertical / 7.5D);
        if (step != 0 && Math.abs(vertical - step * 7.5D) < 0.6D
            && Math.abs(horizontal) < (step % 2 == 0 ? 18.0D : 4.0D)) return AttitudeIndicatorGeometry.MARK;
        return vertical < 0.0D ? AttitudeIndicatorGeometry.SKY : AttitudeIndicatorGeometry.GROUND;
    }
}
