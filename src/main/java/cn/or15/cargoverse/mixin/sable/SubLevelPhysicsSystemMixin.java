package cn.or15.cargoverse.mixin.sable;

import cn.or15.cargoverse.blockentity.CargoRailSableLifecycleBridge;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
public abstract class SubLevelPhysicsSystemMixin {
    @Inject(method = "onSubLevelRemoved", at = @At("HEAD"))
    private void cargoverse$beforeSubLevelRemoved(SubLevel subLevel, SubLevelRemovalReason reason,
                                                   CallbackInfo callbackInfo) {
        if (subLevel instanceof ServerSubLevel serverSubLevel) {
            CargoRailSableLifecycleBridge.beforeSubLevelRemoved(serverSubLevel);
        }
    }
}
