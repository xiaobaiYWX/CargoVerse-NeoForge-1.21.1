package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import cn.or15.cargoverse.worldui.button.WorldUiToggleInstance;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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

/** Draws the static base and state-retaining rotating handle of a toggle. */
public final class WorldUiToggleComponentRenderer {
    private static final Map<ResourceLocation, PartialModel> MODELS = new HashMap<>();

    private static double render(WorldUiToggleInstance instance,
                                boolean on,
                                ClientLevel level,
                                ResourceLocation definitionId,
                                BlockPos controllerPos,
                                BlockState referenceState,
                                PoseStack poseStack,
                                MultiBufferSource buffers,
                                int packedLight) {
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(definitionId, "definitionId");
        Objects.requireNonNull(controllerPos, "controllerPos");
        Objects.requireNonNull(referenceState, "referenceState");
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(buffers, "buffers");
        var component = instance.component();
        CachedBuffers.partial(model(component.baseModel()), referenceState)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));

        var key = new WorldUiButtonKey(level.dimension().location(), definitionId,
            controllerPos, instance.buttonId(), instance.buttonId());
        double angle = WorldUiToggleAnimations.angle(key, on,
            component.animation());
        double modelRotation = angle - component.animation().offAngleDegrees();
        Vec3 pivot = component.animation().pivotMcpx().scale(1.0D / 16.0D);
        poseStack.pushPose();
        poseStack.translate(pivot.x, pivot.y, pivot.z);
        poseStack.mulPose(rotation(component.animation().axis(),
            (float) modelRotation));
        poseStack.translate(-pivot.x, -pivot.y, -pivot.z);
        CachedBuffers.partial(model(component.handleModel()), referenceState)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();
        return angle;
    }

    public static double renderPlaced(WorldUiToggleInstance instance,
                                      boolean on, SurfaceAnchor anchor,
                                      Vec3 renderOrigin, ClientLevel level,
                                      ResourceLocation definitionId,
                                      BlockPos controllerPos,
                                      BlockState referenceState,
                                      PoseStack poseStack,
                                      MultiBufferSource buffers,
                                      int packedLight) {
        poseStack.pushPose();
        WorldUiButtonPlacementTransform.apply(poseStack, anchor, renderOrigin,
            instance.component().modelFrame());
        double angle = render(instance, on, level, definitionId, controllerPos,
            referenceState, poseStack, buffers, packedLight);
        poseStack.popPose();
        return angle;
    }

    private static com.mojang.math.Axis rotationAxis(
        net.minecraft.core.Direction.Axis axis) {
        return switch (axis) {
            case X -> Axis.XP;
            case Y -> Axis.YP;
            case Z -> Axis.ZP;
        };
    }

    private static org.joml.Quaternionf rotation(
        net.minecraft.core.Direction.Axis axis, float degrees) {
        return rotationAxis(axis).rotationDegrees(degrees);
    }

    private static synchronized PartialModel model(ResourceLocation location) {
        return MODELS.computeIfAbsent(location, PartialModel::of);
    }

    private WorldUiToggleComponentRenderer() {
    }
}
