package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingConnectorTransform;
import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class CargoDockingConnectorRenderer implements BlockEntityRenderer<CargoDockingPortBlockEntity> {
    public CargoDockingConnectorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CargoDockingPortBlockEntity connector, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(connector.getBlockState().getBlock() instanceof CargoDockingConnectorBlock)) return;
        renderSlot(connector, true, poseStack, buffer, packedLight, packedOverlay);
        renderSlot(connector, false, poseStack, buffer, packedLight, packedOverlay);
    }

    private static void renderSlot(CargoDockingPortBlockEntity connector, boolean first, PoseStack poseStack,
                                   MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemStack stack = connector.getDockingGroupItem(first);
        if (stack.isEmpty()) return;

        poseStack.pushPose();
        net.minecraft.world.phys.Vec3 canonicalPosition =
            CargoDockingConnectorTransform.canonicalSlotPosition(first);
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(CargoDockingConnectorTransform.rotation(connector.getFacing()));
        poseStack.translate(
            canonicalPosition.x - 0.5D,
            canonicalPosition.y - 0.5D,
            canonicalPosition.z - 0.5D
        );
        // Constant model-space orientation; the facing rotation above moves both
        // the slot and the item together.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(0.19F, 0.19F, 0.19F);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            stack, ItemDisplayContext.FIXED, packedLight, packedOverlay,
            poseStack, buffer, connector.getLevel(), connector.getBlockPos().hashCode()
        );
        poseStack.popPose();
    }
}
