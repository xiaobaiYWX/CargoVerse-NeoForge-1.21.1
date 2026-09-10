package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.PortableTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Renders the placed tank's stored fluid through its central viewing chamber. */
public final class PortableTankRenderer
    implements BlockEntityRenderer<PortableTankBlockEntity> {
    public PortableTankRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(PortableTankBlockEntity blockEntity, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        PortableTankFluidRenderer.render(blockEntity.tank().getFluid(),
            poseStack, buffers,
            packedLight);
    }
}
