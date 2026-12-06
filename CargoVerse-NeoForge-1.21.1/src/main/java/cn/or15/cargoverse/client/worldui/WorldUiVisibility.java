package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Conservative camera-space visibility; never infer facing from block state or a world-axis normal. */
public record WorldUiVisibility(boolean visible, double pixelsPerCanvasX, double pixelsPerCanvasY) {
    private static final double MIN_SURFACE_PIXELS = 1.0;
    private static final double MIN_TEXTURE_PIXELS = 0.75;
    private static final double MIN_TEXT_HEIGHT = 2.0;

    public static WorldUiVisibility capture(SurfaceAnchor anchor, Vec3 renderOrigin, PoseStack poses) {
        var projection = RenderSystem.getProjectionMatrix();
        // Non-perspective passes (e.g. an external shadow pass) keep details rather than guess an LOD.
        double focalPixels = Math.abs(projection.m33()) < 1e-6
            ? Math.abs(projection.m11()) * Minecraft.getInstance().getWindow().getHeight() * 0.5
            : Double.POSITIVE_INFINITY;
        // BER poses are camera-relative, but vanilla keeps camera rotation in the global model-view.
        var viewPose = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poses.last().pose());
        return evaluate(anchor, renderOrigin, viewPose, new Matrix3f(viewPose).normal(), focalPixels);
    }

    static WorldUiVisibility evaluate(SurfaceAnchor anchor, Vec3 renderOrigin, Matrix4f pose,
                                       Matrix3f normals, double focalPixels) {
        // Orthographic/unknown passes have no perspective eye at the camera origin. Do not
        // apply a perspective facing test there (e.g. shader shadow/reflection passes).
        if (!Double.isFinite(focalPixels) || focalPixels <= 0)
            return new WorldUiVisibility(true, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
        Vec3 center = anchor.point(anchor.canvasWidth() * 0.5, anchor.canvasHeight() * 0.5, 0).subtract(renderOrigin);
        Vector3f viewCenter = pose.transformPosition((float) center.x, (float) center.y, (float) center.z, new Vector3f());
        Vector3f normal = normals.transform((float) anchor.normal().x, (float) anchor.normal().y,
            (float) anchor.normal().z, new Vector3f()).normalize();
        if (viewCenter.dot(normal) > 0.005f) return new WorldUiVisibility(false, 0, 0);
        Vector3f right = pose.transformDirection((float) anchor.right().x, (float) anchor.right().y,
            (float) anchor.right().z, new Vector3f());
        Vector3f down = pose.transformDirection((float) anchor.down().x, (float) anchor.down().y,
            (float) anchor.down().z, new Vector3f());
        double radius = 0.5 * Math.hypot(right.length() * anchor.worldWidth(), down.length() * anchor.worldHeight());
        if (Double.isFinite(focalPixels) && viewCenter.z > radius) return new WorldUiVisibility(false, 0, 0);
        // Use the closest extent, so oblique/large panels are not rejected using their distant center.
        double depth = Math.max(0.05, -viewCenter.z - radius);
        double px = focalPixels * right.length() / depth * anchor.worldWidth() / anchor.canvasWidth();
        double py = focalPixels * down.length() / depth * anchor.worldHeight() / anchor.canvasHeight();
        boolean visible = Math.max(px * anchor.canvasWidth(), py * anchor.canvasHeight()) >= MIN_SURFACE_PIXELS;
        return new WorldUiVisibility(visible, px, py);
    }

    public boolean texture(SurfaceRect bounds, int color) {
        return visible && color >>> 24 != 0 && Math.max(bounds.width() * pixelsPerCanvasX,
            bounds.height() * pixelsPerCanvasY) >= MIN_TEXTURE_PIXELS;
    }

    public boolean text(double lineHeight, double verticalScale, int color) {
        return visible && color >>> 24 != 0 && lineHeight * verticalScale * pixelsPerCanvasY >= MIN_TEXT_HEIGHT;
    }

    public boolean item(SurfaceRect bounds) {
        return visible && Math.min(bounds.width() * pixelsPerCanvasX, bounds.height() * pixelsPerCanvasY) >= 3.0;
    }
}
