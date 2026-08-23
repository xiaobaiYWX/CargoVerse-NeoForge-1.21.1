package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Renders the fixed base and continuously rotating navigation head as separate models. */
public final class NavigationMarkRenderer implements BlockEntityRenderer<NavigationMarkBlockEntity> {
    private static final PartialModel BASE = ModPartialModels.block("navigation_mark/base");
    private static final PartialModel ROTOR = ModPartialModels.block("navigation_mark/rotor");
    private static final float ROTATION_DEGREES_PER_TICK = 1.5F;
    private static final double ROTOR_PIVOT_X = 8.0D / 16.0D;
    private static final double ROTOR_PIVOT_Y = 29.0D / 16.0D;
    private static final double ROTOR_PIVOT_Z = 8.0D / 16.0D;

    public NavigationMarkRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(NavigationMarkBlockEntity beacon, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        var state = beacon.getBlockState();
        var consumer = buffers.getBuffer(RenderType.cutout());
        poseStack.pushPose();
        // Blockbench authored the lowest block at Y -16; the in-world anchor is that block.
        poseStack.translate(0.0D, 1.0D, 0.0D);
        CachedBuffers.partial(BASE, state).light(packedLight).renderInto(poseStack, consumer);

        float gameTime = beacon.getLevel() == null ? 0.0F : beacon.getLevel().getGameTime() + partialTick;
        poseStack.pushPose();
        poseStack.translate(ROTOR_PIVOT_X, ROTOR_PIVOT_Y, ROTOR_PIVOT_Z);
        poseStack.mulPose(Axis.YN.rotationDegrees(gameTime * ROTATION_DEGREES_PER_TICK));
        poseStack.translate(-ROTOR_PIVOT_X, -ROTOR_PIVOT_Y, -ROTOR_PIVOT_Z);
        CachedBuffers.partial(ROTOR, state).light(packedLight).renderInto(poseStack, consumer);
        poseStack.popPose();
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(NavigationMarkBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(),
            pos.getX() + 1.0D, pos.getY() + 3.0D, pos.getZ() + 1.0D)
            .inflate(0.125D);
    }
}
