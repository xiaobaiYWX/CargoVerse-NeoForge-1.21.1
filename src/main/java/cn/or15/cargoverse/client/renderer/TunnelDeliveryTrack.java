package cn.or15.cargoverse.client.renderer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A centerline through the physical openings, with short rounded turns inside junctions. */
final class TunnelDeliveryTrack {
    static final double RAIL_HEIGHT = 6.25 / 16;
    static final int ROBOTS_PER_DELIVERY = 3;
    static final int STAGGER_TICKS = 5;
    private static final double SPEED = 0.20;
    private static final double TURN_RADIUS = 0.22;
    private final Vec3[] points;
    private final double[] distances;

    TunnelDeliveryTrack(List<BlockPos> path) {
        var centerline = new ArrayList<Vec3>();
        centerline.add(opening(path.get(0), path.get(1)));
        for (int i = 1; i < path.size() - 1; i++) {
            Vec3 entry = opening(path.get(i - 1), path.get(i));
            Vec3 exit = opening(path.get(i), path.get(i + 1));
            Vec3 center = entry.lerp(exit, 0.5);
            var block = path.get(i);
            // Straight pieces (including slopes) use the exact line between their two openings.
            if (center.x != block.getX() + 0.5 || center.z != block.getZ() + 0.5) {
                center = new Vec3(block.getX() + 0.5, center.y, block.getZ() + 0.5);
                Vec3 before = center.lerp(entry, TURN_RADIUS * 2);
                Vec3 after = center.lerp(exit, TURN_RADIUS * 2);
                centerline.add(before);
                for (int step = 1; step <= 4; step++) {
                    double t = step / 4.0;
                    centerline.add(before.lerp(center, t).lerp(center.lerp(after, t), t));
                }
            }
            centerline.add(exit);
        }
        points = centerline.toArray(Vec3[]::new);
        distances = new double[points.length];
        for (int i = 1; i < points.length; i++) {
            distances[i] = distances[i - 1] + points[i - 1].distanceTo(points[i]);
        }
    }

    private static Vec3 opening(BlockPos from, BlockPos to) {
        return new Vec3((from.getX() + to.getX() + 1.0) / 2,
            Math.max(from.getY(), to.getY()) + RAIL_HEIGHT, (from.getZ() + to.getZ() + 1.0) / 2);
    }

    boolean finished(double age) {
        return (age - (ROBOTS_PER_DELIVERY - 1) * STAGGER_TICKS) * SPEED >= distances[distances.length - 1];
    }

    Pose sample(double age, int robot) {
        double distance = (age - robot * STAGGER_TICKS) * SPEED;
        double length = distances[distances.length - 1];
        if (distance < 0 || distance >= length) return null;
        Vec3 direction = point(Math.min(distance + 0.15, length))
            .subtract(point(Math.max(distance - 0.15, 0)));
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, -direction.z));
        float pitch = (float) Math.toDegrees(Math.atan2(direction.y, Math.hypot(direction.x, direction.z)));
        return new Pose(point(distance), yaw, pitch);
    }

    private Vec3 point(double distance) {
        int index = Arrays.binarySearch(distances, distance);
        if (index >= 0) return points[index];
        int next = -index - 1;
        double fraction = Mth.inverseLerp(distance, distances[next - 1], distances[next]);
        return points[next - 1].lerp(points[next], fraction);
    }

    record Pose(Vec3 position, float yaw, float pitch) {}
}
