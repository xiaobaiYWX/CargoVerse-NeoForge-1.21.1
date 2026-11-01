package cn.or15.cargoverse.rail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StraightRailGeometryTest {
    @Test void projectionKeepsSubBlockPrecisionAtLargePositiveAndNegativeCoordinates() {
        for (int coordinate : new int[]{-15_000_000, -9_000_000, 0, 9_000_000, 15_000_000}) {
            var target = new StraightRailTrolleys.Target(new BlockPos(coordinate, 80, coordinate),
                StraightRailGeometry.WORLD, Direction.Axis.X, Direction.UP);
            var origin = StraightRailGeometry.railOrigin(target);
            var aligned = StraightRailGeometry.project(target, null, origin);
            assertEquals(0, aligned.distance(), 1e-12);
            assertEquals(0, aligned.t(), 1e-12);
            var offset = StraightRailGeometry.project(target, null, origin.add(.25, .125, 0));
            assertEquals(.25, offset.t(), 1e-12);
            assertEquals(.125, offset.distance(), 1e-12);
        }
    }
}
