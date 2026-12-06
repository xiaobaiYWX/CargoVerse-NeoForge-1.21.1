package cn.or15.cargoverse.mixin.create;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.navigation.NavigationGuideKinetics;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only overrides edges incident on our guide; ordinary Create transmissions are unchanged. */
@Mixin(value = RotationPropagator.class, remap = false)
public abstract class NavigationGuideRotationMixin {
    @Inject(method = "getRotationSpeedModifier", at = @At("HEAD"), cancellable = true)
    private static void cargoverse$guideTransmission(KineticBlockEntity from, KineticBlockEntity to,
                                                    CallbackInfoReturnable<Float> cir) {
        // Keep vanilla shaft modifiers at the input (clutches, gearshifts and split shafts).
        if (from instanceof NavigationGuideBlockEntity guide
            && guide.getBlockPos().below().equals(to.getBlockPos())) return;
        if (to instanceof NavigationGuideBlockEntity guide
            && guide.getBlockPos().below().equals(from.getBlockPos())) return;
        if (from instanceof NavigationGuideBlockEntity guide)
            cir.setReturnValue(NavigationGuideKinetics.modifier(guide, to, true));
        else if (to instanceof NavigationGuideBlockEntity guide)
            cir.setReturnValue(NavigationGuideKinetics.modifier(guide, from, false));
    }
}
