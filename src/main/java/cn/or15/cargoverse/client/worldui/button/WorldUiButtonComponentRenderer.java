package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonComponent;
import cn.or15.cargoverse.worldui.button.WorldUiButtonDirection;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Draws a packaged button model with its component-owned press animation. */
public final class WorldUiButtonComponentRenderer {
    private static final Map<ResourceLocation, PartialModel> MODELS = new HashMap<>();

    private static void render(WorldUiButtonInstance instance,
                               float progress,
                               BlockState referenceState,
                               PoseStack poseStack,
                               MultiBufferSource buffers,
                               int packedLight) {
        Objects.requireNonNull(instance, "instance");
        WorldUiButtonComponent component = instance.component();
        Objects.requireNonNull(component, "component");
        Objects.requireNonNull(instance.buttonId(), "buttonId");
        Objects.requireNonNull(instance.direction(), "direction");
        Objects.requireNonNull(referenceState, "referenceState");
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(buffers, "buffers");
        poseStack.pushPose();
        rotate(poseStack, component, instance.direction());
        if (component.baseModel() != null) {
            CachedBuffers.partial(model(component.baseModel()), referenceState)
                .light(packedLight).renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        }
        WorldUiButtonModelAnimation.translate(poseStack, component.localPressDirection(), progress,
            component.animation().modelTravelMcpx());
        CachedBuffers.partial(model(component.model()), referenceState)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();
    }

    /** Renders from the same anchor used for hit testing and hover feedback. */
    public static float renderPlaced(WorldUiButtonInstance instance,
                                     SurfaceAnchor anchor, Vec3 renderOrigin,
                                     ClientLevel level,
                                     ResourceLocation definitionId,
                                     BlockPos controllerPos,
                                     BlockState referenceState,
                                     PoseStack poseStack,
                                     MultiBufferSource buffers,
                                     int packedLight) {
        float progress = WorldUiButtonModelAnimation.progress(level, definitionId, controllerPos,
            instance.buttonId(), instance.buttonId());
        renderPlaced(instance, anchor, renderOrigin, progress, referenceState, poseStack, buffers, packedLight);
        return progress;
    }

    public static void renderPlaced(WorldUiButtonInstance instance, SurfaceAnchor anchor, Vec3 renderOrigin,
                                    float progress, BlockState referenceState, PoseStack poseStack,
                                    MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        WorldUiButtonPlacementTransform.apply(poseStack, anchor, renderOrigin, instance.component().modelFrame());
        render(instance, progress, referenceState, poseStack, buffers, packedLight);
        poseStack.popPose();
    }

    private static void rotate(PoseStack poseStack,
                               WorldUiButtonComponent component,
                               WorldUiButtonDirection direction) {
        if (direction.rotationDegrees() == 0.0F) return;
        var pivot = component.localRotationPivotMcpx().scale(1.0D / 16.0D);
        poseStack.translate(pivot.x, pivot.y, pivot.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(
            direction.rotationDegrees()));
        poseStack.translate(-pivot.x, -pivot.y, -pivot.z);
    }

    private static synchronized PartialModel model(ResourceLocation location) {
        return MODELS.computeIfAbsent(location, PartialModel::of);
    }

    private WorldUiButtonComponentRenderer() {
    }
}
