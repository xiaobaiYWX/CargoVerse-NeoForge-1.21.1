package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoLocatorBlockEntityTest {
    @Test
    void configuredAreaUsesWidthHeightAndDepthOnTheirMatchingAxes() {
        var bounds = CargoLocatorBlockEntity.configuredAreaBounds(
            new BlockPos(10, 64, 20), 0, 1, 0, 12, 7, 18,
            Direction.NORTH);

        assertEquals(4.0D, bounds.minX);
        assertEquals(65.0D, bounds.minY);
        assertEquals(11.0D, bounds.minZ);
        assertEquals(16.0D, bounds.maxX);
        assertEquals(72.0D, bounds.maxY);
        assertEquals(29.0D, bounds.maxZ);
    }

    @Test
    void evenAreaBiasRotatesWithTheLocatorFacing() {
        BlockPos point = new BlockPos(10, 64, 20);

        assertEquals(new AABB(8, 65, 18, 12, 69, 22),
            CargoLocatorBlockEntity.configuredAreaBounds(point, 0, 1, 0,
                4, 4, 4, Direction.NORTH));
        assertEquals(new AABB(9, 65, 18, 13, 69, 22),
            CargoLocatorBlockEntity.configuredAreaBounds(point, 0, 1, 0,
                4, 4, 4, Direction.EAST));
        assertEquals(new AABB(9, 65, 19, 13, 69, 23),
            CargoLocatorBlockEntity.configuredAreaBounds(point, 0, 1, 0,
                4, 4, 4, Direction.SOUTH));
        assertEquals(new AABB(8, 65, 19, 12, 69, 23),
            CargoLocatorBlockEntity.configuredAreaBounds(point, 0, 1, 0,
                4, 4, 4, Direction.WEST));
    }

    @Test
    void oddAreaDimensionsStayCenteredForEveryFacing() {
        BlockPos point = new BlockPos(10, 64, 20);
        var expected = new AABB(8, 65, 17, 13, 69, 24);

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            assertEquals(expected,
                CargoLocatorBlockEntity.configuredAreaBounds(point, 0, 1, 0,
                    5, 4, 7, facing));
        }
    }
}
