package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.fluid.PortableTankStorage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.fluids.FluidStack;

/** Shared fluid-volume rendering for portable tanks in world and item form. */
final class PortableTankFluidRenderer {
    private static final float PIXEL = 1.0F / 16.0F;
    private static final float GLASS_INSET = 0.03F;

    private static final float MIN_X = 2.0F * PIXEL;
    private static final float MAX_X = 14.0F * PIXEL;
    private static final float MIN_Y = 2.0F * PIXEL + GLASS_INSET;
    private static final float MAX_Y = 10.0F * PIXEL - GLASS_INSET;
    private static final float MIN_Z = 4.0F * PIXEL + GLASS_INSET;
    private static final float MAX_Z = 12.0F * PIXEL - GLASS_INSET;

    static void render(FluidStack fluid, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        if (fluid.isEmpty()) return;

        float fillRatio = Mth.clamp(
            (float) fluid.getAmount() / PortableTankStorage.CAPACITY,
            0.0F, 1.0F);
        float fluidTop = Mth.lerp(fillRatio, MIN_Y, MAX_Y);

        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(
            fluid,
            MIN_X, MIN_Y, MIN_Z,
            MAX_X, fluidTop, MAX_Z,
            buffers, poseStack, packedLight,
            false, true);
    }

    private PortableTankFluidRenderer() {
    }
}
