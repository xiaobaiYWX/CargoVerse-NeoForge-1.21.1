package cn.or15.cargoverse.mixin.minecraft;

import cn.or15.cargoverse.client.renderer.CargoPdaDisplay;
import cn.or15.cargoverse.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class CargoPdaItemRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/neoforged/neoforge/client/ClientHooks;handleCameraTransforms("
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/resources/model/BakedModel;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;Z)Lnet/minecraft/client/resources/model/BakedModel;"))
    private void cargoverse$tiltPdaWithView(ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                            PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                            BakedModel model, CallbackInfo callback) {
        if (!context.firstPerson() || !stack.is(ModItems.CARGO_INFORMATION_PDA.get())) return;

        // Use the vanilla map's pitch curve for the PDA's raised and lowered poses.
        float pitch = Minecraft.getInstance().gameRenderer.getMainCamera().getXRot();
        float mapTilt = Mth.clamp(1.1F - pitch / 45.0F, 0.0F, 1.0F);
        float lowered = (1.0F - Mth.cos(mapTilt * Mth.PI)) * 0.5F;
        pose.translate(0, Mth.lerp(lowered, 0.18F, -0.25F), 0);
        pose.mulPose(Axis.XP.rotationDegrees(-40.0F * lowered));
        // Tip the display toward the player around the near edge of the baked hand pose.
        pose.rotateAround(Axis.XP.rotationDegrees(28.0F * (1.0F - lowered)), 0, 0.11F, 0.12F);
    }

    // Keep the exact baked model transform, including hand mirroring and the equip/swing pose.
    @Inject(method = "render", at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void cargoverse$drawPdaDisplay(ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                           PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                           BakedModel model, CallbackInfo callback) {
        if (context.firstPerson() && stack.is(ModItems.CARGO_INFORMATION_PDA.get())) {
            CargoPdaDisplay.render(pose, buffers, light, leftHand);
        }
    }
}
