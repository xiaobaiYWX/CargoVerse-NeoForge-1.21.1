package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.fluid.PortableTankItemFluidHandler;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;

/** Renders the tank item model together with the fluid stored in its item data. */
public final class PortableTankItemRenderer
    extends BlockEntityWithoutLevelRenderer {
    public PortableTankItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),
            Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context,
                             PoseStack poseStack, MultiBufferSource buffers,
                             int packedLight, int packedOverlay) {
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
            ModBlocks.PORTABLE_TANK.get().defaultBlockState(), poseStack,
            buffers, packedLight, packedOverlay, ModelData.EMPTY, null);

        FluidStack fluid = new PortableTankItemFluidHandler(stack).getFluid();
        PortableTankFluidRenderer.render(fluid, poseStack, buffers, packedLight);
    }
}
