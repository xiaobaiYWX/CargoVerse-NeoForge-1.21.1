package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonModelFrame;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Objects;

/** Applies the exact model pose derived from a packaged button's hit anchor. */
final class WorldUiButtonPlacementTransform {
    static void apply(PoseStack poseStack, SurfaceAnchor anchor,
                      Vec3 renderOrigin, WorldUiButtonModelFrame frame) {
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(renderOrigin, "renderOrigin");
        Objects.requireNonNull(frame, "frame");
        Vec3 interactionCenter = anchor.origin()
            .add(anchor.right().scale(anchor.worldWidth() * 0.5D))
            .add(anchor.down().scale(anchor.worldHeight() * 0.5D));
        Vec3 referenceCenter = interactionCenter.subtract(anchor.normal().scale(
            frame.interactionOffsetMcpx() / 16.0D));
        poseStack.translate(referenceCenter.x - renderOrigin.x,
            referenceCenter.y - renderOrigin.y,
            referenceCenter.z - renderOrigin.z);
        poseStack.mulPose(basis(anchor, frame));
        Vec3 localCenter = frame.referenceCenterMcpx().scale(1.0D / 16.0D);
        poseStack.translate(-localCenter.x, -localCenter.y, -localCenter.z);
    }

    static Matrix4f basis(SurfaceAnchor anchor,
                          WorldUiButtonModelFrame frame) {
        Vec3 x = mappedAxis(new Vec3(1.0D, 0.0D, 0.0D), anchor, frame);
        Vec3 y = mappedAxis(new Vec3(0.0D, 1.0D, 0.0D), anchor, frame);
        Vec3 z = mappedAxis(new Vec3(0.0D, 0.0D, 1.0D), anchor, frame);
        return new Matrix4f()
            .m00((float) x.x).m01((float) x.y).m02((float) x.z)
            .m10((float) y.x).m11((float) y.y).m12((float) y.z)
            .m20((float) z.x).m21((float) z.y).m22((float) z.z);
    }

    private static Vec3 mappedAxis(Vec3 localAxis, SurfaceAnchor anchor,
                                   WorldUiButtonModelFrame frame) {
        return anchor.right().scale(localAxis.dot(frame.localRight()))
            .add(anchor.down().scale(localAxis.dot(frame.localDown())))
            .add(anchor.normal().scale(localAxis.dot(frame.localNormal())));
    }

    private WorldUiButtonPlacementTransform() {
    }
}
