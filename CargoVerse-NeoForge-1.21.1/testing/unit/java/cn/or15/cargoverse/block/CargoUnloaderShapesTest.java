package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoUnloaderShapesTest {
    @Test void shapesStayWithinTheirMembersAndRotateWithoutChangingVolume() {
        for (var part : CargoUnloaderBlock.Part.values()) {
            double reference = volume(CargoUnloaderShapes.get(part, Direction.NORTH));
            for (var facing : Direction.Plane.HORIZONTAL) {
                var shape = CargoUnloaderShapes.get(part, facing);
                assertSame(shape, CargoUnloaderShapes.get(part, facing));
                assertEquals(reference, volume(shape), 1e-6);
                for (var box : shape.toAabbs()) {
                    assertTrue(box.minX >= -1e-6 && box.maxX <= 1.000001);
                    assertTrue(box.minY >= -1e-6 && box.maxY <= 1.000001);
                    assertTrue(box.minZ >= -1e-6 && box.maxZ <= 1.000001);
                }
            }
        }
        assertTrue(volume(CargoUnloaderShapes.get(CargoUnloaderBlock.Part.CONTROLLER, Direction.NORTH)) < volume(Shapes.block()));
    }

    private static double volume(net.minecraft.world.phys.shapes.VoxelShape shape) {
        return shape.toAabbs().stream().mapToDouble(box -> box.getXsize()*box.getYsize()*box.getZsize()).sum();
    }
}
