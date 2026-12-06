package cn.or15.cargoverse.mixin.create;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.client.effect.animation.NavigationOutputRotationPhases;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NavigationGuideBlockEntity.class, remap = false)
public abstract class NavigationGuidePhaseMixin {
    @Unique private float cargoverse$previousOutputSpeed;

    @Inject(method = "read", at = @At("HEAD"))
    private void cargoverse$rememberOutput(CompoundTag tag, HolderLookup.Provider registries,
                                          boolean clientPacket, CallbackInfo ci) {
        cargoverse$previousOutputSpeed = ((NavigationGuideBlockEntity) (Object) this).outputSpeed();
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void cargoverse$preserveOutputAngle(CompoundTag tag, HolderLookup.Provider registries,
                                               boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) NavigationOutputRotationPhases.guideUpdated(
            (NavigationGuideBlockEntity) (Object) this, cargoverse$previousOutputSpeed);
    }
}
