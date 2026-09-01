package cn.or15.cargoverse.client.worldui.slider;

import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Draws a stretched track, an unscaled moving thumb and its current value. */
public final class WorldUiSliderComponentRenderer {
    private static final int LABEL_COLOR = 0xFFF2E4C5;
    private static final Map<ResourceLocation, PartialModel> MODELS = new HashMap<>();

    private static void render(WorldUiSliderInstance instance, double value,
                               BlockState referenceState, PoseStack poseStack,
                               MultiBufferSource buffers, Font font,
                               int packedLight) {
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(referenceState, "referenceState");
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(buffers, "buffers");
        Objects.requireNonNull(font, "font");
        poseStack.pushPose();
        poseStack.scale((float) (instance.trackLengthMcpx() / 16.0D),
            1.0F, 1.0F);
        renderModel(instance.component().trackModel(), referenceState,
            poseStack, buffers, packedLight);
        poseStack.popPose();

        double thumbStart = instance.thumbStartMcpx(value);
        poseStack.pushPose();
        poseStack.translate((thumbStart - 14.0D) / 16.0D, 0.0D, 0.0D);
        renderModel(instance.component().thumbModel(), referenceState,
            poseStack, buffers, packedLight);
        poseStack.popPose();
        renderValue(instance, value, thumbStart, poseStack, buffers, font,
            packedLight);
    }

    /** Renders every slider part from the same anchor used for drag targeting. */
    public static void renderPlaced(WorldUiSliderInstance instance,
                                    double value, SurfaceAnchor anchor,
                                    Vec3 renderOrigin,
                                    BlockState referenceState,
                                    PoseStack poseStack,
                                    MultiBufferSource buffers, Font font,
                                    int packedLight) {
        poseStack.pushPose();
        WorldUiSliderPlacementTransform.apply(poseStack, instance, value,
            anchor, renderOrigin);
        render(instance, value, referenceState, poseStack, buffers, font,
            packedLight);
        poseStack.popPose();
    }

    private static void renderValue(WorldUiSliderInstance instance,
                                    double value, double thumbStart,
                                    PoseStack poseStack,
                                    MultiBufferSource buffers, Font font,
                                    int packedLight) {
        String label = instance.formatValue(value);
        int width = Math.max(1, font.width(label));
        float scale = 1.5F / 16.0F / Math.max(1, font.lineHeight);
        poseStack.pushPose();
        poseStack.translate((thumbStart + 0.5D) / 16.0D,
            1.02D / 16.0D, -0.5D / 16.0D);
        poseStack.mulPose(topTextBasis());
        poseStack.scale(scale, scale, 1.0F);
        font.drawInBatch(label, -width * 0.5F, -font.lineHeight * 0.5F,
            LABEL_COLOR, false, poseStack.last().pose(), buffers,
            Font.DisplayMode.POLYGON_OFFSET, 0, packedLight);
        poseStack.popPose();
    }

    private static void renderModel(ResourceLocation location,
                                    BlockState referenceState,
                                    PoseStack poseStack,
                                    MultiBufferSource buffers,
                                    int packedLight) {
        CachedBuffers.partial(model(location), referenceState)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
    }

    private static Matrix4f topTextBasis() {
        return new Matrix4f()
            .m00(1.0F).m01(0.0F).m02(0.0F)
            .m10(0.0F).m11(0.0F).m12(1.0F)
            .m20(0.0F).m21(-1.0F).m22(0.0F);
    }

    private static synchronized PartialModel model(ResourceLocation location) {
        return MODELS.computeIfAbsent(location, PartialModel::of);
    }

    private WorldUiSliderComponentRenderer() {
    }
}
