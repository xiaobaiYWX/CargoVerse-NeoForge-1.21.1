package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceHit;
import cn.or15.cargoverse.worldui.SurfaceTransform;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** One view ray per frame; reset releases all hits/poses but reuses the allocated lookup tables. */
final class WorldUiHoverCache {
    record Space(Pose3dc pose, boolean removed) {
        static final Space WORLD = new Space(null, false);
        static final Space REMOVED = new Space(null, true);
    }
    private record LocalRay(Vec3 eye, Vec3 direction, double reachScale, Pose3dc pose, boolean removed) {}
    private static final LocalRay REMOVED_RAY = new LocalRay(Vec3.ZERO, Vec3.ZERO, 1, null, true);
    private record CachedHit(double reach, Optional<SurfaceHit> hit) {}
    private Vec3 eye;
    private Vec3 direction;
    private LocalRay worldRay;
    private final Function<BlockPos, Space> spaceLookup;
    private final Map<BlockPos, LocalRay> localRays = new HashMap<>();
    private final Map<SurfaceAnchor, CachedHit> hits = new HashMap<>();
    private int intersections;

    WorldUiHoverCache(Vec3 eye, Vec3 direction, Function<BlockPos, Space> spaceLookup) {
        this.spaceLookup = spaceLookup;
        reset(eye, direction);
    }

    void reset(Vec3 eye, Vec3 direction) {
        clear();
        this.eye = eye;
        this.direction = direction.normalize();
        worldRay = new LocalRay(this.eye, this.direction, 1, null, false);
    }

    void clear() {
        localRays.clear();
        hits.clear();
        intersections = 0;
    }

    Vec3 eye() { return eye; }
    int intersections() { return intersections; }

    Optional<SurfaceHit> hit(SurfaceAnchor anchor, double reach) {
        if (!Double.isFinite(reach) || reach <= 0 || direction.lengthSqr() < 1e-12) return Optional.empty();
        var cached = hits.get(anchor);
        if (cached != null && cached.reach == reach) return cached.hit;
        var ray = localRays.computeIfAbsent(anchor.controllerPos(), this::localRay);
        Optional<SurfaceHit> result = Optional.empty();
        double localReach = reach * ray.reachScale;
        if (!ray.removed && mayReach(anchor, ray.eye, localReach)) {
            intersections++;
            result = SurfaceTransform.rayHit(anchor, ray.eye, ray.direction, localReach);
            if (ray.pose != null) result = result.map(hit -> new SurfaceHit(hit.controllerPos(), hit.surfaceId(),
                hit.normalizedX(), hit.normalizedY(), hit.canvasX(), hit.canvasY(), ray.pose.transformPosition(hit.worldLocation())));
        }
        hits.put(anchor, new CachedHit(reach, result));
        return result;
    }

    private LocalRay localRay(BlockPos pos) {
        Space space = spaceLookup.apply(pos);
        if (space.removed) return REMOVED_RAY;
        if (space.pose == null) return worldRay;
        Vec3 localEye = space.pose.transformPositionInverse(eye);
        Vec3 localDirection = space.pose.transformPositionInverse(eye.add(direction)).subtract(localEye);
        double length = localDirection.length();
        return new LocalRay(localEye, localDirection, length, space.pose, !Double.isFinite(length) || length < 1e-12);
    }

    /** Exact distance to the rectangle, not to the controller block (large panels can overhang). */
    static boolean mayReach(SurfaceAnchor anchor, Vec3 eye, double reach) {
        double dx = eye.x - anchor.origin().x, dy = eye.y - anchor.origin().y, dz = eye.z - anchor.origin().z;
        double normal = dx * anchor.normal().x + dy * anchor.normal().y + dz * anchor.normal().z;
        if (normal < -1e-7 || normal > reach) return false;
        double x = dx * anchor.right().x + dy * anchor.right().y + dz * anchor.right().z;
        double y = dx * anchor.down().x + dy * anchor.down().y + dz * anchor.down().z;
        double outsideX = Math.max(0, Math.max(-x, x - anchor.worldWidth()));
        double outsideY = Math.max(0, Math.max(-y, y - anchor.worldHeight()));
        return normal * normal + outsideX * outsideX + outsideY * outsideY <= reach * reach + 1e-9;
    }
}
