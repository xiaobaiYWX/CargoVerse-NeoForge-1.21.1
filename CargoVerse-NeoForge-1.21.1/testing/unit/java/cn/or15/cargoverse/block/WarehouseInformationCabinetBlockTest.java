package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WarehouseInformationCabinetBlockTest {
    @Test
    void collisionOccupiesTheBackHalfForEveryHorizontalFacing() {
        assertEquals(new AABB(0, 0, 0.5, 1, 1, 1),
            WarehouseInformationCabinetCollision.boundsFor(Direction.NORTH));
        assertEquals(new AABB(0, 0, 0, 0.5, 1, 1),
            WarehouseInformationCabinetCollision.boundsFor(Direction.EAST));
        assertEquals(new AABB(0, 0, 0, 1, 1, 0.5),
            WarehouseInformationCabinetCollision.boundsFor(Direction.SOUTH));
        assertEquals(new AABB(0.5, 0, 0, 1, 1, 1),
            WarehouseInformationCabinetCollision.boundsFor(Direction.WEST));
    }
}
