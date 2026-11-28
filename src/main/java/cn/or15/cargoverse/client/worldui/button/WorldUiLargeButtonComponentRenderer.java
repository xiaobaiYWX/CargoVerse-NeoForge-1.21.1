package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.client.worldui.WorldUiVisibility;
import cn.or15.cargoverse.client.worldui.WorldUiTextCache;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Draws one colored large button and its centered, auto-fitted top label. */
public final class WorldUiLargeButtonComponentRenderer {
    private static final int LABEL_COLOR = 0xFFF2E4C5;
    private static final Map<ResourceLocation, PartialModel> MODELS = new HashMap<>();

    private static void render(WorldUiLargeButtonInstance instance,
                               float progress,
                               BlockState referenceState,
                               PoseStack poseStack,
                               MultiBufferSource buffers,
                               Font font,
                               int packedLight, boolean labelVisible) {
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(referenceState, "referenceState");
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(buffers, "buffers");
        Objects.requireNonNull(font, "font");
        var component = instance.component();
        poseStack.pushPose();
        WorldUiButtonModelAnimation.translate(poseStack, component.localPressDirection(), progress,
            component.animation().modelTravelMcpx());
        CachedBuffers.partial(model(component.model(instance.color())), referenceState)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        if (labelVisible) renderLabel(instance, poseStack, buffers, font, packedLight);
        poseStack.popPose();
    }

    /** Renders model and label from the interaction anchor's placement. */
    public static float renderPlaced(WorldUiLargeButtonInstance instance,
                                     SurfaceAnchor anchor, Vec3 renderOrigin,
                                     ClientLevel level,
                                     ResourceLocation definitionId,
                                     BlockPos controllerPos,
                                     BlockState referenceState,
                                     PoseStack poseStack,
                                     MultiBufferSource buffers, Font font,
                                     int packedLight) {
        float progress = WorldUiButtonModelAnimation.progress(level, definitionId, controllerPos,
            instance.buttonId(), instance.buttonId());
        renderPlaced(instance, anchor, renderOrigin, progress, referenceState, poseStack, buffers, font, packedLight);
        return progress;
    }

    public static void renderPlaced(WorldUiLargeButtonInstance instance, SurfaceAnchor anchor, Vec3 renderOrigin,
                                    float progress, BlockState referenceState, PoseStack poseStack,
                                    MultiBufferSource buffers, Font font, int packedLight) {
        var visibility = WorldUiVisibility.capture(anchor, renderOrigin, poseStack);
        double labelCanvasHeight = instance.component().labelHeightMcpx() / 16.0
            / anchor.worldHeight() * anchor.canvasHeight();
        boolean labelVisible = visibility.text(labelCanvasHeight, 1, LABEL_COLOR);
        poseStack.pushPose();
        WorldUiButtonPlacementTransform.apply(poseStack, anchor, renderOrigin,
            instance.component().modelFrame());
        render(instance, progress, referenceState, poseStack, buffers, font, packedLight, labelVisible);
        poseStack.popPose();
    }

    private static void renderLabel(WorldUiLargeButtonInstance instance,
                                    PoseStack poseStack,
                                    MultiBufferSource buffers,
                                    Font font,
                                    int packedLight) {
        var component = instance.component();
        var text = WorldUiTextCache.prepare(font, instance.label());
        int textWidth = Math.max(1, text.width());
        double widthScale = component.labelWidthMcpx() / 16.0D / textWidth;
        double heightScale = component.labelHeightMcpx() / 16.0D
            / Math.max(1, font.lineHeight);
        float scale = (float) Math.min(widthScale, heightScale);
        Vec3 center = component.labelCenterMcpx().scale(1.0D / 16.0D);
        poseStack.pushPose();
        poseStack.translate(center.x, center.y, center.z);
        poseStack.mulPose(topTextBasis());
        poseStack.scale(scale, scale, 1.0F);
        font.drawInBatch(text.sequence(), -textWidth * 0.5F,
            -font.lineHeight * 0.5F, LABEL_COLOR, false,
            poseStack.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET,
            0, packedLight);
        poseStack.popPose();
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

    private WorldUiLargeButtonComponentRenderer() {
    }
}
