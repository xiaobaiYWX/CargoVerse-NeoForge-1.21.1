package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Pure local-space choreography. No entities, path searches, world scans or server mutations. */
public final class CargoBuilderDroneMotion {
    public record WorkCycle(double phase, boolean welding) {}

    /** Forty ticks of eased travel, then twenty-four ticks working at a fixed point. */
    public static WorkCycle workCycle(double ticks, int drone) {
        double time = Math.max(0, ticks) + drone * 22.0;
        double cycle = Math.floor(time / 64.0), local = time - cycle * 64.0;
        return new WorkCycle(
                (cycle + smooth(local / 40.0)) * Math.PI / 4 + drone * Math.PI, local >= 40);
    }

    public static Vec3 dock(Direction facing, int side) {
        return WorldUiSurfaceTransforms.rotatePointForFacing(
                new Vec3(side == 0 ? -0.5 : 1.5, 0.5, 0.5), facing);
    }

    public static Vec3 orbit(
            Vec3 origin, int width, int height, int depth, double progress, double phase) {
        double c = Math.cos(phase), s = Math.sin(phase), edge = Math.max(Math.abs(c), Math.abs(s));
        return origin.add(
                width / 2.0 + (width / 2.0 + 1.1) * c / edge,
                Math.max(0.25, Math.min(height - 0.2, height * progress))
                        + 0.45
                        + 0.12 * Math.sin(phase * 2),
                depth / 2.0 + (depth / 2.0 + 1.1) * s / edge);
    }

    public static Vec3 workPoint(
            Vec3 origin, int width, int height, int depth, double progress, Vec3 drone) {
        return new Vec3(
                clamp(drone.x, origin.x + 0.1, origin.x + width - 0.1),
                origin.y + Math.max(0.15, Math.min(height - 0.1, height * progress)),
                clamp(drone.z, origin.z + 0.1, origin.z + depth - 0.1));
    }

    public static Vec3 travel(Vec3 from, Vec3 to, double amount) {
        double t = smooth(amount);
        return from.lerp(to, t).add(0, Math.sin(Math.PI * t) * 0.65, 0);
    }

    public static double smooth(double t) {
        t = clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double clamp(double n, double low, double high) {
        return Math.max(low, Math.min(high, n));
    }

    private CargoBuilderDroneMotion() {}
}
