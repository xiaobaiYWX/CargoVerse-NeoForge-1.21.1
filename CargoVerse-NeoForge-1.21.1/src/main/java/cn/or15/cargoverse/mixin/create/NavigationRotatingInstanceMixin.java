package cn.or15.cargoverse.mixin.create;

import cn.or15.cargoverse.client.effect.animation.NavigationOutputRotationPhases;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve phase in Create's Flywheel path as well as ordinary block-entity rendering. */
@Mixin(value = RotatingInstance.class, remap = false)
public abstract class NavigationRotatingInstanceMixin {
    @Shadow public float rotationOffset;

    @Inject(method = "setup(Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;Lnet/minecraft/core/Direction$Axis;F)Lcom/simibubi/create/content/kinetics/base/RotatingInstance;",
        at = @At("RETURN"))
    private void cargoverse$continuousOutputAngle(KineticBlockEntity blockEntity, Direction.Axis axis,
        float speed, CallbackInfoReturnable<RotatingInstance> cir) {
        rotationOffset += NavigationOutputRotationPhases.instanceOffset(blockEntity, speed);
    }
}
