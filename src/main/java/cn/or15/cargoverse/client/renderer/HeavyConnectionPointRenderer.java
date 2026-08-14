package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.HeavyConnectionPointBlock;
import cn.or15.cargoverse.block.HeavyDockingOrientation;
import cn.or15.cargoverse.blockentity.HeavyConnectionPointBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Uses the same forward/up frame as the active heavy interface. */
public final class HeavyConnectionPointRenderer
    implements BlockEntityRenderer<HeavyConnectionPointBlockEntity> {
    private static final PartialModel MODEL = ModPartialModels.block("heavy_connection_point");

    public HeavyConnectionPointRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(HeavyConnectionPointBlockEntity point, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        var state = point.getBlockState();
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(HeavyDockingOrientation.rotation(
            state.getValue(HeavyConnectionPointBlock.FACING),
            state.getValue(HeavyConnectionPointBlock.MOUNT_FACE)));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        CachedBuffers.partial(MODEL, state).light(packedLight).renderInto(
            poseStack, buffers.getBuffer(RenderType.solid()));
        poseStack.popPose();
    }
}
