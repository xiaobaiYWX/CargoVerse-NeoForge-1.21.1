package cn.or15.cargoverse.playertrade;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Shared geometry rules for a terminal corner and three passive marker corners. */
public final class PlayerTradeAreaGeometry {
    public static boolean isSquare(BlockPos[] corners) {
        if (corners == null || corners.length != 4 || java.util.Arrays.stream(corners).anyMatch(java.util.Objects::isNull)
            || java.util.Arrays.stream(corners).distinct().count() != 4) return false;
        int minX = java.util.Arrays.stream(corners).mapToInt(BlockPos::getX).min().orElseThrow();
        int maxX = java.util.Arrays.stream(corners).mapToInt(BlockPos::getX).max().orElseThrow();
        int minZ = java.util.Arrays.stream(corners).mapToInt(BlockPos::getZ).min().orElseThrow();
        int maxZ = java.util.Arrays.stream(corners).mapToInt(BlockPos::getZ).max().orElseThrow();
        int side = maxX - minX;
        return side >= PlayerTradeAreaFormationService.MIN_SIDE && side <= PlayerTradeAreaFormationService.MAX_SIDE
            && side == maxZ - minZ && java.util.Arrays.stream(corners).allMatch(pos -> pos.getY() == corners[0].getY()
                && (pos.getX() == minX || pos.getX() == maxX) && (pos.getZ() == minZ || pos.getZ() == maxZ));
    }
    public static AABB bounds(BlockPos[] corners) {
        if (corners == null || corners.length != 4) {
            throw new IllegalArgumentException(
                "A player trade area requires exactly four corners");
        }
        BlockPos first = requireCorner(corners[0]);
        int minX = first.getX();
        int maxX = minX;
        int minY = first.getY();
        int minZ = first.getZ();
        int maxZ = minZ;
        for (int index = 1; index < corners.length; index++) {
            BlockPos corner = requireCorner(corners[index]);
            minX = Math.min(minX, corner.getX());
            maxX = Math.max(maxX, corner.getX());
            minY = Math.min(minY, corner.getY());
            minZ = Math.min(minZ, corner.getZ());
            maxZ = Math.max(maxZ, corner.getZ());
        }
        int side = Math.max(maxX - minX, maxZ - minZ);
        int height = heightForSide(side);
        return new AABB(minX + 0.5D, minY, minZ + 0.5D,
            maxX + 0.5D, minY + height, maxZ + 0.5D);
    }

    /** Area height is half its side length, rounded up. */
    public static int heightForSide(int side) {
        return (Math.max(0, side) + 1) / 2;
    }

    private static BlockPos requireCorner(BlockPos corner) {
        if (corner == null) {
            throw new IllegalArgumentException(
                "Player trade area corners cannot be null");
        }
        return corner;
    }

    private PlayerTradeAreaGeometry() {}
}
