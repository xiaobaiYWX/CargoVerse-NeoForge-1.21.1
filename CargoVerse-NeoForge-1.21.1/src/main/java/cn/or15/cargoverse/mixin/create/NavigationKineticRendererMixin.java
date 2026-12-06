package cn.or15.cargoverse.mixin.create;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.client.effect.animation.NavigationOutputRotationPhases;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = KineticBlockEntityRenderer.class, remap = false)
public abstract class NavigationKineticRendererMixin {
    @Inject(method = "getAngleForBe", at = @At("HEAD"), cancellable = true)
    private static void cargoverse$continuousOutputAngle(KineticBlockEntity blockEntity, BlockPos pos,
        Direction.Axis axis, CallbackInfoReturnable<Float> cir) {
        if (blockEntity instanceof NavigationGuideBlockEntity
            || !NavigationOutputRotationPhases.tracked(blockEntity)) return;
        cir.setReturnValue((float) Math.toRadians(NavigationOutputRotationPhases.angleDegrees(
            blockEntity, blockEntity.getSpeed(),
            KineticBlockEntityRenderer.getRotationOffsetForPosition(blockEntity, pos, axis))));
    }
}
