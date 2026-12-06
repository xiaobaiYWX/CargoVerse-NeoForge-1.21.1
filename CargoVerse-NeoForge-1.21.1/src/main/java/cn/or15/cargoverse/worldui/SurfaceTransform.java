package cn.or15.cargoverse.worldui;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;
import java.util.Optional;

/** Pure coordinate transforms shared by client hover and server interaction validation. */
public final class SurfaceTransform {
    private static final double BOUNDS_EPSILON = 1.0E-7D;

    public static Optional<SurfaceHit> hit(SurfaceAnchor anchor, Vec3 worldLocation,
                                           Direction hitFace, double planeTolerance) {
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(worldLocation, "worldLocation");
        Objects.requireNonNull(hitFace, "hitFace");
        if (!Double.isFinite(planeTolerance) || planeTolerance < 0.0D) {
            throw new IllegalArgumentException("planeTolerance must be finite and non-negative");
        }
        if (hitFace != anchor.interactionFace()) return Optional.empty();
        Vec3 delta = worldLocation.subtract(anchor.origin());
        if (Math.abs(delta.dot(anchor.normal())) > planeTolerance) return Optional.empty();
        return project(anchor, worldLocation, delta);
    }

    /** Intersects a server-owned view ray with an arbitrary, front-facing canvas plane. */
    public static Optional<SurfaceHit> rayHit(SurfaceAnchor anchor, Vec3 rayOrigin,
                                               Vec3 rayDirection, double maxDistance) {
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(rayOrigin, "rayOrigin");
        Objects.requireNonNull(rayDirection, "rayDirection");
        if (!Double.isFinite(maxDistance) || maxDistance <= 0.0D
            || !Double.isFinite(rayDirection.x) || !Double.isFinite(rayDirection.y)
            || !Double.isFinite(rayDirection.z) || rayDirection.lengthSqr() <= 1.0E-12D) {
            throw new IllegalArgumentException("Invalid World UI ray");
        }
        Vec3 direction = rayDirection.normalize();
        double denominator = direction.dot(anchor.normal());
        // Do not allow interaction through the back of a terminal panel.
        if (denominator >= -1.0E-7D) return Optional.empty();
        double distance = anchor.origin().subtract(rayOrigin).dot(anchor.normal())
            / denominator;
        if (distance < 0.0D || distance > maxDistance) return Optional.empty();
        Vec3 worldLocation = rayOrigin.add(direction.scale(distance));
        return project(anchor, worldLocation, worldLocation.subtract(anchor.origin()));
    }

    private static Optional<SurfaceHit> project(SurfaceAnchor anchor,
                                                 Vec3 worldLocation, Vec3 delta) {
        double normalizedX = delta.dot(anchor.right()) / anchor.worldWidth();
        double normalizedY = delta.dot(anchor.down()) / anchor.worldHeight();
        if (normalizedX < -BOUNDS_EPSILON || normalizedX > 1.0D + BOUNDS_EPSILON
            || normalizedY < -BOUNDS_EPSILON || normalizedY > 1.0D + BOUNDS_EPSILON) {
            return Optional.empty();
        }
        normalizedX = clamp(normalizedX);
        normalizedY = clamp(normalizedY);
        return Optional.of(new SurfaceHit(anchor.controllerPos(), anchor.surfaceId(),
            normalizedX, normalizedY,
            normalizedX * anchor.canvasWidth(), normalizedY * anchor.canvasHeight(),
            worldLocation));
    }

    public static Vec3 canvasToWorld(SurfaceAnchor anchor, double canvasX,
                                     double canvasY, double outward) {
        Objects.requireNonNull(anchor, "anchor");
        if (!Double.isFinite(canvasX) || !Double.isFinite(canvasY)
            || !Double.isFinite(outward)) {
            throw new IllegalArgumentException("Canvas coordinates must be finite");
        }
        return anchor.point(canvasX, canvasY, outward);
    }

    private static double clamp(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private SurfaceTransform() {
    }
}
