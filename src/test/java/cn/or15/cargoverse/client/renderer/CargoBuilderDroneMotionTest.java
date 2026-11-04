package cn.or15.cargoverse.client.renderer;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;

class CargoBuilderDroneMotionTest {
    @Test
    void travelDeceleratesIntoAStationaryWeldAndNextCycleIsContinuous() {
        for (int drone = 0; drone < 2; drone++) {
            double shift = drone * 22;
            var slow = CargoBuilderDroneMotion.workCycle(38 - shift + 64, drone);
            var arrival = CargoBuilderDroneMotion.workCycle(40 - shift + 64, drone);
            var hold = CargoBuilderDroneMotion.workCycle(60 - shift + 64, drone);
            assertFalse(slow.welding());
            assertTrue(arrival.welding());
            assertTrue(hold.welding());
            assertEquals(arrival.phase(), hold.phase(), 1e-9);
            var end = CargoBuilderDroneMotion.workCycle(64 - shift + 64 - 0.001, drone);
            var next = CargoBuilderDroneMotion.workCycle(64 - shift + 64 + 0.001, drone);
            assertEquals(end.phase(), next.phase(), 1e-8);
            double fast =
                    CargoBuilderDroneMotion.workCycle(21 - shift + 64, drone).phase()
                            - CargoBuilderDroneMotion.workCycle(20 - shift + 64, drone).phase();
            double near =
                    CargoBuilderDroneMotion.workCycle(39 - shift + 64, drone).phase()
                            - slow.phase();
            assertTrue(near < fast / 3);
        }
        assertNotEquals(
                CargoBuilderDroneMotion.workCycle(45, 0).welding(),
                CargoBuilderDroneMotion.workCycle(45, 1).welding());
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
    void orbitStaysOutsideRectangularCargoAndWorkPointsRemainInside() {
        var origin = new Vec3(-9, 3, 11);
        for (int width : new int[] {3, 7, 25})
            for (int depth : new int[] {3, 15, 30})
                for (int degrees = 0; degrees < 360; degrees++) {
                    var at =
                            CargoBuilderDroneMotion.orbit(
                                    origin, width, 8, depth, 0.5, Math.toRadians(degrees));
                    assertTrue(
                            at.x <= origin.x - 1
                                    || at.x >= origin.x + width + 1
                                    || at.z <= origin.z - 1
                                    || at.z >= origin.z + depth + 1);
                    var work = CargoBuilderDroneMotion.workPoint(origin, width, 8, depth, 0.5, at);
                    assertTrue(
                            work.x > origin.x
                                    && work.x < origin.x + width
                                    && work.z > origin.z
                                    && work.z < origin.z + depth);
                    assertEquals(origin.y + 4, work.y, 1e-9);
                }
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
