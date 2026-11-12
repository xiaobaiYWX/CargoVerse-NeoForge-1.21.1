package cn.or15.cargoverse.block;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoDockingConnectorTransformTest {
    private static final double EPSILON = 1.0E-9D;

    @Test
    void opposingHalfHeightHousingsMeetAtTheBlockCenterInAllSixDirections() {
        for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.values()) {
            var connector = CargoDockingShapes.connector(facing).bounds();
            var receiver = CargoDockingShapes.port(facing.getOpposite()).bounds();
            var axis = facing.getAxis();
            assertEquals(0.5D, connector.max(axis) - connector.min(axis), 1.0E-6D);
            assertEquals(0.5D, receiver.max(axis) - receiver.min(axis), 1.0E-6D);
            assertEquals(0, Math.min(connector.min(axis), receiver.min(axis)), 1.0E-6D);
            assertEquals(1, Math.max(connector.max(axis), receiver.max(axis)), 1.0E-6D);
            assertEquals(0.5D, Math.min(connector.max(axis), receiver.max(axis)), 1.0E-6D);
        }
    }

}
