package cn.or15.cargoverse.mixin.create;

import cn.or15.cargoverse.client.effect.animation.NavigationOutputRotationPhases;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only loaded on the client; server kinetic values are not changed. */
@Mixin(value = KineticBlockEntity.class, remap = false)
public abstract class NavigationKineticPhaseMixin {
    @Unique private float cargoverse$previousSpeed;
    @Unique private BlockPos cargoverse$previousSource;

    @Inject(method = "read", at = @At("HEAD"))
    private void cargoverse$rememberSpeed(CompoundTag tag, HolderLookup.Provider registries,
                                         boolean clientPacket, CallbackInfo ci) {
        cargoverse$previousSpeed = ((KineticBlockEntity) (Object) this).getSpeed();
        cargoverse$previousSource = ((KineticBlockEntity) (Object) this).source;
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void cargoverse$preserveOutputAngle(CompoundTag tag, HolderLookup.Provider registries,
                                               boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) {
            var blockEntity = (KineticBlockEntity) (Object) this;
            NavigationOutputRotationPhases.sourceUpdated(blockEntity, cargoverse$previousSource);
            NavigationOutputRotationPhases.kineticUpdated(blockEntity, cargoverse$previousSpeed);
        }
    }
}
