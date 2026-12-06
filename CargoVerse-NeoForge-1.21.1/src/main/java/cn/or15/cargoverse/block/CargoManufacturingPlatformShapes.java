package cn.or15.cargoverse.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** Authored structural solids, split by assembly member and cached for all four facings. */
final class CargoManufacturingPlatformShapes {
    private static final VoxelShape[][] CACHE = create();

    static VoxelShape get(CargoManufacturingPlatformBlock.Part part, Direction facing) {
        return CACHE[part.ordinal()][facing.get2DDataValue()];
    }

    private static VoxelShape[][] create() {
        List<AABB> solids = new ArrayList<>();
        // Model coordinates are shifted upward by 16 MCpx by the renderer.
        box(solids, 0, 0, 16, 32, 48, 32); // upright body
        box(solids, 0, 0, 0, 32, 12, 16); // fuser plinth
        box(solids, -16, 0, 11, 0, 16, 32); // side cabinet and projector platform
        box(solids, -16, 0, 0, 0, 11, 11);
        slope(solids, 0, -12, 0, 31.95, -5, 17.25, -4, 0);
        slope(solids, 27.9, -5, 2, 28.9, -4, 17.25, -4, 0);
        slope(solids, 3, -5, 2, 4, -4, 17.25, -4, 0);
        slope(solids, 4, -5, 16, 28, -4, 17.25, -4, 0);
        slope(solids, 4, -5, 2, 28, -4, 3.25, -4, 0);
        slope(solids, -15.9, -5, -1, 0, 0, 11, 0, 11);
        var parts = CargoManufacturingPlatformBlock.Part.values();
        VoxelShape[][] shapes = new VoxelShape[parts.length][4];
        for (var part : parts) {
            double x = part.localX(), y = part.localY(), z = -part.localDepth();
            // The two worktops can extend just above their ground member. There is no
            // second member above those columns; retain that geometry on the ground one.
            double top = y == 0 && part.localDepth() != -1 ? 2 : y + 1;
            AABB cell = new AABB(x, y, z, x + 1, top, z + 1);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                VoxelShape shape = Shapes.empty();
                BlockPos offset = part.position(BlockPos.ZERO, facing);
                for (AABB solid : solids) {
                    if (!solid.intersects(cell)) continue;
                    AABB piece =
                            rotate(solid.intersect(cell), facing)
                                    .move(-offset.getX(), -offset.getY(), -offset.getZ());
                    shape = Shapes.or(shape, Shapes.create(piece));
                }
                shapes[part.ordinal()][facing.get2DDataValue()] = shape.optimize();
            }
        }
        return shapes;
    }

    private static void box(
            List<AABB> out, double x0, double y0, double z0, double x1, double y1, double z1) {
        out.add(new AABB(x0 / 16, y0 / 16, z0 / 16, x1 / 16, y1 / 16, z1 / 16));
    }

    /** Conservative one-MCpx stair approximation of an authored -22.5 degree prism. */
    private static void slope(
            List<AABB> out,
            double x0,
            double y0,
            double z0,
            double x1,
            double y1,
            double z1,
            double pivotY,
            double pivotZ) {
        double angle = Math.toRadians(-22.5), c = Math.cos(angle), s = Math.sin(angle);
        List<Point> polygon = new ArrayList<>();
        for (double[] point : new double[][] {{y0, z0}, {y1, z0}, {y1, z1}, {y0, z1}}) {
            double y = point[0] - pivotY, z = point[1] - pivotZ;
            polygon.add(new Point(pivotY + y * c - z * s + 16, pivotZ + y * s + z * c));
        }
        double minZ = polygon.stream().mapToDouble(Point::z).min().orElseThrow();
        double maxZ = polygon.stream().mapToDouble(Point::z).max().orElseThrow();
        for (double z = Math.floor(minZ); z < maxZ; z += 1) {
            double lo = Math.max(z, minZ), hi = Math.min(z + 1, maxZ);
            var slice = clip(clip(polygon, lo, true), hi, false);
            if (slice.size() < 3) continue;
            double lowY = slice.stream().mapToDouble(Point::y).min().orElseThrow();
            double highY = slice.stream().mapToDouble(Point::y).max().orElseThrow();
            box(out, x0, lowY, lo, x1, highY, hi);
        }
    }

    private static List<Point> clip(List<Point> polygon, double z, boolean above) {
        List<Point> result = new ArrayList<>();
        if (polygon.isEmpty()) return result;
        Point previous = polygon.getLast();
        for (Point current : polygon) {
            boolean wasInside = above ? previous.z >= z : previous.z <= z;
            boolean inside = above ? current.z >= z : current.z <= z;
            if (wasInside != inside) {
                double t = (z - previous.z) / (current.z - previous.z);
                result.add(new Point(previous.y + (current.y - previous.y) * t, z));
            }
            if (inside) result.add(current);
            previous = current;
        }
        return result;
    }

    private static AABB rotate(AABB box, Direction facing) {
        return switch (facing) {
            case EAST ->
                    new AABB(1 - box.maxZ, box.minY, box.minX, 1 - box.minZ, box.maxY, box.maxX);
            case SOUTH ->
                    new AABB(
                            1 - box.maxX,
                            box.minY,
                            1 - box.maxZ,
                            1 - box.minX,
                            box.maxY,
                            1 - box.minZ);
            case WEST ->
                    new AABB(box.minZ, box.minY, 1 - box.maxX, box.maxZ, box.maxY, 1 - box.minX);
            default -> box;
        };
    }

    private record Point(double y, double z) {}

    private CargoManufacturingPlatformShapes() {}
}
