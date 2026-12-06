package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class WarehouseInformationCabinetCollision {
    private WarehouseInformationCabinetCollision() {
    }

    static AABB boundsFor(Direction facing) {
        return switch (facing) {
            case NORTH -> new AABB(0, 0, 0.5, 1, 1, 1);
            case EAST -> new AABB(0, 0, 0, 0.5, 1, 1);
            case SOUTH -> new AABB(0, 0, 0, 1, 1, 0.5);
            case WEST -> new AABB(0.5, 0, 0, 1, 1, 1);
            default -> new AABB(0, 0, 0, 1, 1, 1);
        };
    }

    static VoxelShape shapeFor(Direction facing) {
        return switch (facing) {
            case NORTH -> ShapesHolder.HALF_NORTH;
            case EAST -> ShapesHolder.HALF_EAST;
            case SOUTH -> ShapesHolder.HALF_SOUTH;
            case WEST -> ShapesHolder.HALF_WEST;
            default -> Shapes.block();
        };
    }

    private static final class ShapesHolder {
        private static final VoxelShape HALF_NORTH =
            Shapes.create(boundsFor(Direction.NORTH));
        private static final VoxelShape HALF_EAST =
            Shapes.create(boundsFor(Direction.EAST));
        private static final VoxelShape HALF_SOUTH =
            Shapes.create(boundsFor(Direction.SOUTH));
        private static final VoxelShape HALF_WEST =
            Shapes.create(boundsFor(Direction.WEST));

        private ShapesHolder() {
        }
    }
}
