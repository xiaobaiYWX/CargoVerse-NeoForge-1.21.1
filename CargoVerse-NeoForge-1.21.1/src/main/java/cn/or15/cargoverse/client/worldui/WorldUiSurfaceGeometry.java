package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceRect;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Immutable local geometry only: never cache the renderer's moving world/vehicle pose. */
final class WorldUiSurfaceGeometry {
    private static final Map<SurfaceAnchor, WorldUiSurfaceGeometry> CACHE = new WeakHashMap<>();
    final Vec3 origin;
    final Vec3 rightPixel;
    final Vec3 downPixel;
    final Vec3 normal;
    final double pixelWidth;
    final double pixelHeight;
    final SurfaceRect bounds;
    // PoseStack multiplies these without mutating them.
    final Matrix4f textBasis;
    final Matrix4f itemBasis;

    static synchronized WorldUiSurfaceGeometry of(SurfaceAnchor anchor) {
        return CACHE.computeIfAbsent(anchor, WorldUiSurfaceGeometry::new);
    }

    static synchronized void clear() { CACHE.clear(); }

    private WorldUiSurfaceGeometry(SurfaceAnchor anchor) {
        // No back-reference to the weak key (or its controller/world).
        origin = anchor.origin();
        normal = anchor.normal();
        pixelWidth = anchor.worldWidth() / anchor.canvasWidth();
        pixelHeight = anchor.worldHeight() / anchor.canvasHeight();
        rightPixel = anchor.right().scale(pixelWidth);
        downPixel = anchor.down().scale(pixelHeight);
        bounds = new SurfaceRect(0, 0, anchor.canvasWidth(), anchor.canvasHeight());
        var right = anchor.right();
        var down = anchor.down();
        textBasis = new Matrix4f()
            .m00((float) right.x).m01((float) right.y).m02((float) right.z)
            .m10((float) down.x).m11((float) down.y).m12((float) down.z)
            .m20((float) -normal.x).m21((float) -normal.y).m22((float) -normal.z);
        itemBasis = new Matrix4f()
            .m00((float) right.x).m01((float) right.y).m02((float) right.z)
            .m10((float) -down.x).m11((float) -down.y).m12((float) -down.z)
            .m20((float) normal.x).m21((float) normal.y).m22((float) normal.z);
    }

    double x(Vec3 localOrigin, double x, double y, double outward) {
        return localOrigin.x + rightPixel.x * x + downPixel.x * y + normal.x * outward;
    }

    double y(Vec3 localOrigin, double x, double y, double outward) {
        return localOrigin.y + rightPixel.y * x + downPixel.y * y + normal.y * outward;
    }

    double z(Vec3 localOrigin, double x, double y, double outward) {
        return localOrigin.z + rightPixel.z * x + downPixel.z * y + normal.z * outward;
    }

    Vec3 point(Vec3 localOrigin, double x, double y, double outward) {
        return new Vec3(x(localOrigin, x, y, outward), y(localOrigin, x, y, outward),
            z(localOrigin, x, y, outward));
    }
}
