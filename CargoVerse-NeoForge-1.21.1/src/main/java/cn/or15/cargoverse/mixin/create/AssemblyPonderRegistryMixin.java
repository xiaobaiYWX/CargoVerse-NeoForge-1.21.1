package cn.or15.cargoverse.mixin.create;

import cn.or15.cargoverse.client.ponder.AssemblyPonderScenes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.registration.PonderSceneRegistry;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Adds data-pack scenes to the normal item tooltip and W-key lookup. */
@Mixin(value = PonderSceneRegistry.class, remap = false)
public abstract class AssemblyPonderRegistryMixin {
    @Inject(method = "doScenesExistForId", at = @At("RETURN"), cancellable = true)
    private void cargoverse$hasAssemblyScenes(ResourceLocation item, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && AssemblyPonderScenes.hasScenes(item)) cir.setReturnValue(true);
    }

    // Publish generated scenes before consumers such as Simulated's watched-scene callback.
    @ModifyReturnValue(method = "compile(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/List;",
        at = @At("RETURN"), order = 900)
    private List<PonderScene> cargoverse$prependAssemblyScenes(List<PonderScene> original, ResourceLocation item) {
        return AssemblyPonderScenes.hasScenes(item) ? AssemblyPonderScenes.prepend(item, original) : original;
    }
}
