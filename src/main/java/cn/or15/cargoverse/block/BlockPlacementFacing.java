package cn.or15.cargoverse.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;

/** Shared placement directions whose outward-facing side points toward the player. */
public final class BlockPlacementFacing {
    private static final double EPSILON = 1.0E-6D;

    private BlockPlacementFacing() {
    }

    public static Direction horizontalFacingPlayer(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null) return context.getHorizontalDirection().getOpposite();
        BlockPos pos = context.getClickedPos();
        double x = player.getX() - (pos.getX() + 0.5D);
        double z = player.getZ() - (pos.getZ() + 0.5D);
        if (Math.abs(x) < EPSILON && Math.abs(z) < EPSILON) {
            return context.getHorizontalDirection().getOpposite();
        }
        return Math.abs(x) > Math.abs(z)
            ? (x > 0.0D ? Direction.EAST : Direction.WEST)
            : (z > 0.0D ? Direction.SOUTH : Direction.NORTH);
    }

    public static Direction sixWayFacingPlayer(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null) return context.getNearestLookingDirection().getOpposite();
        BlockPos pos = context.getClickedPos();
        double x = player.getX() - (pos.getX() + 0.5D);
        double y = player.getEyeY() - (pos.getY() + 0.5D);
        double z = player.getZ() - (pos.getZ() + 0.5D);
        double absX = Math.abs(x);
        double absY = Math.abs(y);
        double absZ = Math.abs(z);
        if (absX < EPSILON && absY < EPSILON && absZ < EPSILON) {
            return context.getNearestLookingDirection().getOpposite();
        }
        if (absX >= absY && absX >= absZ) return x > 0.0D ? Direction.EAST : Direction.WEST;
        if (absY >= absZ) return y > 0.0D ? Direction.UP : Direction.DOWN;
        return z > 0.0D ? Direction.SOUTH : Direction.NORTH;
    }

    /** Player-facing direction projected into the plane perpendicular to the mounting face. */
    public static Direction inPlaneFacingPlayer(BlockPlaceContext context, Direction mountingFace) {
        Player player = context.getPlayer();
        if (player != null) {
            BlockPos pos = context.getClickedPos();
            double x = mountingFace.getAxis() == Direction.Axis.X
                ? 0.0D : player.getX() - (pos.getX() + 0.5D);
            double y = mountingFace.getAxis() == Direction.Axis.Y
                ? 0.0D : player.getEyeY() - (pos.getY() + 0.5D);
            double z = mountingFace.getAxis() == Direction.Axis.Z
                ? 0.0D : player.getZ() - (pos.getZ() + 0.5D);
            double absX = Math.abs(x);
            double absY = Math.abs(y);
            double absZ = Math.abs(z);
            if (absX >= EPSILON || absY >= EPSILON || absZ >= EPSILON) {
                if (absX >= absY && absX >= absZ) return x > 0.0D ? Direction.EAST : Direction.WEST;
                if (absY >= absZ) return y > 0.0D ? Direction.UP : Direction.DOWN;
                return z > 0.0D ? Direction.SOUTH : Direction.NORTH;
            }
        }
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis() != mountingFace.getAxis()) return direction.getOpposite();
        }
        return mountingFace.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
    }

}
