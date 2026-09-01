package cn.or15.cargoverse.worldui.button;

import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * Component-owned model frame used to derive both physical rendering and the
 * interaction plane from one placement center.
 */
public record WorldUiButtonModelFrame(Vec3 referenceCenterMcpx,
                                      Vec3 localRight,
                                      Vec3 localDown,
                                      Vec3 localNormal,
                                      double interactionOffsetMcpx,
                                      double highlightClearanceMcpx) {
    private static final double EPSILON = 1.0E-6D;

    public static WorldUiButtonModelFrame horizontal(Vec3 center,
                                                     double faceHeightMcpx) {
        return new WorldUiButtonModelFrame(center,
            new Vec3(1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, 0.0D, 1.0D),
            new Vec3(0.0D, 1.0D, 0.0D),
            faceHeightMcpx,
            WorldUiButtonHighlightStyle.THIN.clearanceMcpx());
    }

    public WorldUiButtonModelFrame {
        referenceCenterMcpx = finite(referenceCenterMcpx, "referenceCenterMcpx");
        localRight = unit(localRight, "localRight");
        localDown = unit(localDown, "localDown");
        localNormal = unit(localNormal, "localNormal");
        orthogonal(localRight, localDown, "localRight/localDown");
        orthogonal(localRight, localNormal, "localRight/localNormal");
        orthogonal(localDown, localNormal, "localDown/localNormal");
        if (localDown.cross(localRight).dot(localNormal) < 1.0D - EPSILON) {
            throw new IllegalArgumentException(
                "button model axes must use down x right = normal");
        }
        nonNegative(interactionOffsetMcpx, "interactionOffsetMcpx");
        nonNegative(highlightClearanceMcpx, "highlightClearanceMcpx");
    }

    private static Vec3 finite(Vec3 value, String name) {
        Objects.requireNonNull(value, name);
        if (!Double.isFinite(value.x) || !Double.isFinite(value.y)
            || !Double.isFinite(value.z)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
        return value;
    }

    private static Vec3 unit(Vec3 value, String name) {
        finite(value, name);
        if (Math.abs(value.lengthSqr() - 1.0D) > EPSILON) {
            throw new IllegalArgumentException(name + " must be a unit vector");
        }
        return value;
    }

    private static void orthogonal(Vec3 first, Vec3 second, String name) {
        if (Math.abs(first.dot(second)) > EPSILON) {
            throw new IllegalArgumentException(name + " must be orthogonal");
        }
    }

    private static void nonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(name + " must be non-negative");
        }
    }
}
