package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;

/** Selects a native placement direction perpendicular to a device's mounting face. */
public final class BlockPlacementFacing {
    private BlockPlacementFacing() {}

    public static Direction inPlaneDirection(BlockPlaceContext context, Direction mountingFace) {
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis() != mountingFace.getAxis()) return direction.getOpposite();
        }
        return mountingFace.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
    }
}
