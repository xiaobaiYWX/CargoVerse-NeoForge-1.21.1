package cn.or15.cargoverse.block;

import static org.junit.jupiter.api.Assertions.*;

import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.junit.jupiter.api.Test;

class CargoManufacturingPlatformShapesTest {
    @Test
    void bodyAndEmptyRegionsFollowAllFourFacings() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            assertOccupied(facing, new Vec3(.5, 2.5, 1.5), true); // upright cabinet
            assertOccupied(facing, new Vec3(-.5, .5, 1.5), true); // side cabinet
            assertOccupied(facing, new Vec3(-.5, 1.5, 1.5), false); // above projector
            assertOccupied(facing, new Vec3(.5, .5, -.5), false); // removed front overhang
            assertOccupied(facing, new Vec3(1.5, .85, .25), false); // low edge of fuser
            assertOccupied(facing, new Vec3(1.5, .85, .75), true); // raised rear of fuser
            assertOccupied(facing, new Vec3(-.5, .72, .1), true); // sloping button panel
            for (var part : CargoManufacturingPlatformBlock.Part.values()) {
                assertSame(
                        CargoManufacturingPlatformShapes.get(part, facing),
                        CargoManufacturingPlatformShapes.get(part, facing));
            }
        }
    }

    private static void assertOccupied(Direction facing, Vec3 point, boolean expected) {
        Vec3 rotated = WorldUiSurfaceTransforms.rotatePointForFacing(point, facing);
        boolean occupied = false;
        for (var part : CargoManufacturingPlatformBlock.Part.values()) {
            var offset = part.position(BlockPos.ZERO, facing);
            VoxelShape shape = CargoManufacturingPlatformShapes.get(part, facing);
            var local = rotated.subtract(offset.getX(), offset.getY(), offset.getZ());
            occupied |= shape.toAabbs().stream().anyMatch(box -> box.contains(local));
        }
        assertEquals(expected, occupied, facing + " at " + point);
    }
}
