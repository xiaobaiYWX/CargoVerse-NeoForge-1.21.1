package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import java.util.Map;
import java.util.WeakHashMap;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Animates the shared loading/unloading area-marker mechanism. */
public final class PlayerTradeAreaMarkerRenderer
    implements BlockEntityRenderer<PlayerTradeAreaMarkerBlockEntity> {
    private static final float ROTATION_DEGREES_PER_TICK = 1.5F;
    private static final float RETURN_DEGREES_PER_TICK = 6.0F;
    private static final float EXTENSION_PER_TICK = 1.0F / 25.0F;
    private static final double PIVOT_X = 8.0D / 16.0D;
    private static final double PIVOT_Y = 12.5D / 16.0D;
    private static final double PIVOT_Z = 8.0D / 16.0D;
    /**
     * The authored arms face the four diagonal directions. The source model
     * extends each arm by two pixels in its local forward direction, so the
     * world-space X/Z components are 2 / sqrt(2) pixels each.
     */
    private static final double DIAGONAL_ARM_TRAVEL =
        2.0D / 16.0D / Math.sqrt(2.0D);

    private static final MarkerModels LOADING = models("loading");
    private static final MarkerModels UNLOADING = models("unloading");

    private final Map<PlayerTradeAreaMarkerBlockEntity, AnimationState>
        animations = new WeakHashMap<>();

    public PlayerTradeAreaMarkerRenderer(
        BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(PlayerTradeAreaMarkerBlockEntity marker,
                       float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay) {
        if (marker.getLevel() == null) return;
        float renderTime = marker.getLevel().getGameTime() + partialTick;
        AnimationState animation = animations.computeIfAbsent(marker,
            ignored -> AnimationState.initial(marker.isFormed(), renderTime));
        animation.update(marker.isFormed(), renderTime);

        MarkerModels models = marker.areaType() == PlayerTradeAreaType.LOADING
            ? LOADING : UNLOADING;
        float extension = smoothStep(animation.extension);
        var consumer = buffers.getBuffer(RenderType.cutout());
        var blockState = marker.getBlockState();

        poseStack.pushPose();
        poseStack.translate(PIVOT_X, PIVOT_Y, PIVOT_Z);
        poseStack.mulPose(Axis.YP.rotationDegrees(animation.angle));
        poseStack.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);

        CachedBuffers.partial(models.core(), blockState).light(packedLight)
            .renderInto(poseStack, consumer);
        renderArm(models.positiveA(), blockState, poseStack, consumer,
            packedLight, DIAGONAL_ARM_TRAVEL * extension,
            DIAGONAL_ARM_TRAVEL * extension);
        renderArm(models.positiveB(), blockState, poseStack, consumer,
            packedLight, -DIAGONAL_ARM_TRAVEL * extension,
            DIAGONAL_ARM_TRAVEL * extension);
        renderArm(models.negativeA(), blockState, poseStack, consumer,
            packedLight, DIAGONAL_ARM_TRAVEL * extension,
            -DIAGONAL_ARM_TRAVEL * extension);
        renderArm(models.negativeB(), blockState, poseStack, consumer,
            packedLight, -DIAGONAL_ARM_TRAVEL * extension,
            -DIAGONAL_ARM_TRAVEL * extension);
        poseStack.popPose();
    }

    private static void renderArm(PartialModel model,
                                  BlockState state,
                                  PoseStack poseStack,
                                  VertexConsumer consumer,
                                  int packedLight, double xOffset,
                                  double zOffset) {
        poseStack.pushPose();
        poseStack.translate(xOffset, 0.0D, zOffset);
        CachedBuffers.partial(model, state).light(packedLight)
            .renderInto(poseStack, consumer);
        poseStack.popPose();
    }

    private static float smoothStep(float value) {
        float clamped = Mth.clamp(value, 0.0F, 1.0F);
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static MarkerModels models(String type) {
        String root = "player_trade_area_marker/" + type + "/";
        return new MarkerModels(
            ModPartialModels.block(root + "rotor_core"),
            ModPartialModels.block(root + "arm_0"),
            ModPartialModels.block(root + "arm_1"),
            ModPartialModels.block(root + "arm_2"),
            ModPartialModels.block(root + "arm_3"));
    }

    @Override
    public AABB getRenderBoundingBox(
        PlayerTradeAreaMarkerBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(pos.getX(), pos.getY() - 0.25D, pos.getZ(),
            pos.getX() + 1.0D, pos.getY() + 1.1D, pos.getZ() + 1.0D)
            .inflate(0.4D);
    }

    private record MarkerModels(PartialModel core, PartialModel positiveA,
                                PartialModel positiveB,
                                PartialModel negativeA,
                                PartialModel negativeB) {
    }

    private static final class AnimationState {
        private float extension;
        private float angle;
        private float lastRenderTime;

        private AnimationState(float extension, float angle,
                               float lastRenderTime) {
            this.extension = extension;
            this.angle = angle;
            this.lastRenderTime = lastRenderTime;
        }

        private static AnimationState initial(boolean formed,
                                              float renderTime) {
            float angle = formed
                ? Mth.wrapDegrees(renderTime * ROTATION_DEGREES_PER_TICK)
                : 0.0F;
            return new AnimationState(formed ? 1.0F : 0.0F, angle,
                renderTime);
        }

        private void update(boolean formed, float renderTime) {
            float elapsed = Mth.clamp(renderTime - lastRenderTime,
                0.0F, 2.0F);
            lastRenderTime = renderTime;
            if (formed) {
                extension = Math.min(1.0F,
                    extension + EXTENSION_PER_TICK * elapsed);
                if (extension >= 1.0F) {
                    angle = Mth.wrapDegrees(angle
                        + ROTATION_DEGREES_PER_TICK * elapsed);
                }
                return;
            }

            if (extension <= 0.0F) {
                extension = 0.0F;
                angle = 0.0F;
                return;
            }
            float remaining = Mth.wrapDegrees(-angle);
            float returnStep = RETURN_DEGREES_PER_TICK * elapsed;
            if (Math.abs(remaining) <= returnStep) {
                angle = 0.0F;
                extension = Math.max(0.0F,
                    extension - EXTENSION_PER_TICK * elapsed);
            } else {
                angle = Mth.wrapDegrees(angle
                    + Math.copySign(returnStep, remaining));
            }
        }
    }
}
