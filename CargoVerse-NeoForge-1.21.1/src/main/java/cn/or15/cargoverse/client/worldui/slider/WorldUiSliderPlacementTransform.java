package cn.or15.cargoverse.client.worldui.slider;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Recovers the authored track-model pose from its moving thumb anchor. */
final class WorldUiSliderPlacementTransform {
    static void apply(PoseStack poseStack, WorldUiSliderInstance instance,
                      double value, SurfaceAnchor anchor, Vec3 renderOrigin) {
        var frame = instance.component().modelFrame();
        Vec3 modelOrigin = anchor.origin()
            .subtract(anchor.right().scale(
                instance.thumbStartMcpx(value) / 16.0D))
            .subtract(anchor.down().scale(
                frame.thumbDownOffsetMcpx() / 16.0D))
            .subtract(anchor.normal().scale(
                frame.thumbFaceHeightMcpx() / 16.0D));
        poseStack.translate(modelOrigin.x - renderOrigin.x,
            modelOrigin.y - renderOrigin.y,
            modelOrigin.z - renderOrigin.z);
        poseStack.mulPose(new Matrix4f()
            .m00((float) anchor.right().x)
            .m01((float) anchor.right().y)
            .m02((float) anchor.right().z)
            .m10((float) anchor.normal().x)
            .m11((float) anchor.normal().y)
            .m12((float) anchor.normal().z)
            .m20((float) anchor.down().x)
            .m21((float) anchor.down().y)
            .m22((float) anchor.down().z));
    }

    private WorldUiSliderPlacementTransform() {
    }
}
