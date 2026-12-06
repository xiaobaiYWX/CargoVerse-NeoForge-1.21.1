package cn.or15.cargoverse.worldui.button;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/** Rotation owned by a persistent two-position physical switch. */
public record WorldUiToggleAnimationSpec(Vec3 pivotMcpx,
                                         Direction.Axis axis,
                                         double offAngleDegrees,
                                         double onAngleDegrees,
                                         double transitionSeconds) {
    public WorldUiToggleAnimationSpec {
        pivotMcpx = Objects.requireNonNull(pivotMcpx, "pivotMcpx");
        Objects.requireNonNull(axis, "axis");
        requireFinite("pivotMcpx.x", pivotMcpx.x);
        requireFinite("pivotMcpx.y", pivotMcpx.y);
        requireFinite("pivotMcpx.z", pivotMcpx.z);
        requireFinite("offAngleDegrees", offAngleDegrees);
        requireFinite("onAngleDegrees", onAngleDegrees);
        if (Math.abs(onAngleDegrees - offAngleDegrees) < 1.0E-6D) {
            throw new IllegalArgumentException("toggle angles must differ");
        }
        if (!Double.isFinite(transitionSeconds)
            || transitionSeconds < 0.01D || transitionSeconds > 2.0D) {
            throw new IllegalArgumentException(
                "transitionSeconds must be within 0.01..2.0");
        }
    }

    public double targetAngle(boolean on) {
        return on ? this.onAngleDegrees : this.offAngleDegrees;
    }

    private static void requireFinite(String name, double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }
}
