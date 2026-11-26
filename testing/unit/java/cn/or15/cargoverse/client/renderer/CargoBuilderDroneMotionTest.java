package cn.or15.cargoverse.client.renderer;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;

class CargoBuilderDroneMotionTest {
    @Test
    void dronesHoldTheirWeldPointAndEaseBetweenRandomAltitudes() {
        var track = new CargoBuilderDroneMotion.Track(Vec3.ZERO, 7, 8, 15);
        var route = new CargoBuilderDroneMotion.WorkRoute(track, Direction.NORTH, 91);
        assertNotEquals(route.firstPosition(0), route.firstPosition(1));
        assertTrue(route.sample(2, 0).welding());
        assertFalse(route.sample(2, 1).welding());

        // Sample at half-tick intervals across several travel and weld cycles.
        var previous = route.sample(2, 0);
        assertEquals(route.firstPosition(0), previous.position());
        var weldAltitudes = new java.util.HashSet<Double>();
        for (double tick = 2.5; tick <= 350; tick += 0.5) {
            var current = route.sample(tick, 0);
            double movement = previous.position().distanceTo(current.position());
            assertTrue(movement < 0.2, "Discontinuity at tick " + tick);
            if (current.welding()) {
                weldAltitudes.add(current.position().y);
                if (previous.welding()) assertEquals(previous.position(), current.position());
            }
            if (current.welding() != previous.welding()) {
                assertTrue(movement < 0.02, "Travel must ease into and out of a weld");
            }
            previous = current;
        }
        assertTrue(weldAltitudes.size() >= 4);
    }

    @Test
    void bothDronesPatrolOppositeHalvesThroughRepeatedTurns() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var sideways = Vec3.atLowerCornerOf(facing.getClockWise().getNormal());
            for (int width : new int[] {1, 7}) {
                for (int depth : new int[] {1, 15}) {
                    var track = new CargoBuilderDroneMotion.Track(Vec3.ZERO, width, 8, depth);
                    var route = new CargoBuilderDroneMotion.WorkRoute(track, facing, 91);
                    var center = new Vec3(width / 2.0, 0, depth / 2.0);
                    for (int tick = 0; tick <= 1200; tick++) {
                        Vec3 left = route.sample(tick, 0).position();
                        Vec3 right = route.sample(tick, 1).position();
                        double leftSide = left.subtract(center).dot(sideways);
                        double rightSide = right.subtract(center).dot(sideways);
                        assertTrue(leftSide < -1 && rightSide > 1, "Clearance lost at tick " + tick);
                        assertEquals(-leftSide, rightSide, 1e-9);
                    }
                }
            }
        }
    }

    @Test
    void bothDronesSitOnSeparateSidePadsForEveryFacing() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var a = CargoBuilderDroneMotion.dock(facing, 0);
            var b = CargoBuilderDroneMotion.dock(facing, 1);
            assertEquals(2, a.distanceTo(b), 1e-9);
            assertEquals(0.5, a.y, 1e-9);
            assertEquals(0.5, b.y, 1e-9);
            assertTrue(a.add(b).scale(0.5).distanceTo(new Vec3(0.5, 0.5, 0.5)) < 1e-9);
        }
    }

    @Test
    void roundedTrackStaysClearOfTheCargoAndAimsTheToolInward() {
        var origin = new Vec3(-9, 3, 11);
        for (int width : new int[] {3, 7, 25})
            for (int depth : new int[] {3, 15, 30})
            {
                var track = new CargoBuilderDroneMotion.Track(origin, width, 8, depth);
                var previous = track.position(0, 4.45);
                for (int stop = 1; stop <= 360; stop++) {
                    var position = track.position(track.length() * stop / 360, 4.45);
                    var weld = track.weldPoint(position);
                    assertTrue(position.subtract(weld).horizontalDistance() >= 1);
                    assertTrue(weld.x > origin.x && weld.x < origin.x + width
                        && weld.z > origin.z && weld.z < origin.z + depth);
                    assertEquals(origin.y + 4, weld.y, 1e-9);
                    assertTrue(position.distanceTo(previous) <= track.length() / 360 + 1e-9);
                    previous = position;
                }
            }
    }

    @Test
    void returnFromTheFarSideClearsTheCargoBeforeDescending() {
        var track = new CargoBuilderDroneMotion.Track(Vec3.ZERO, 7, 8, 12);
        var dock = new Vec3(3.5, 0.5, -2);
        var far = new Vec3(3.5, 1, 13.1);
        var landing = track.landing(far, dock);
        assertTrue(landing.overCargo());
        assertEquals(far, landing.position(0));
        assertTrue(landing.position(28).y > 8);
        assertEquals(dock, landing.position(landing.duration()));
        assertFalse(track.landing(new Vec3(3.5, 1, -1.1), dock).overCargo());
    }

    @Test
    void sparkOriginFollowsTheNozzleThroughDeploymentAndYaw() {
        var drone = new Vec3(14, 8, -23);
        var stowed = CargoBuilderDroneMotion.weldingNozzle(drone, 0, 0);
        assertEquals(drone.add(0, 8 / 16.0, 2.5 / 16.0), stowed);

        double projectedTip = 7 / Math.sqrt(2);
        double forward = (2.5 + projectedTip) / 16;
        double height = (1 - projectedTip) / 16;
        assertEquals(0, drone.add(0, height, forward)
                .distanceTo(CargoBuilderDroneMotion.weldingNozzle(drone, 0, 135)), 1e-6);
        assertEquals(0, drone.add(forward, height, 0)
                .distanceTo(CargoBuilderDroneMotion.weldingNozzle(drone, 90, 135)), 1e-6);
    }

    @Test
    void travelClampsToDockAndDestinationWithoutAnEndpointJump() {
        var dock = new Vec3(-0.5, 0.5, 0.5);
        var flight = new Vec3(6, 4, -5);
        assertEquals(dock, CargoBuilderDroneMotion.travel(dock, flight, -1));
        assertTrue(flight.distanceTo(CargoBuilderDroneMotion.travel(dock, flight, 1)) < 1e-9);
        assertTrue(flight.distanceTo(CargoBuilderDroneMotion.travel(dock, flight, 2)) < 1e-9);
        assertTrue(CargoBuilderDroneMotion.travel(flight, dock, 0.999).distanceTo(dock) < 1e-4);
    }
}
