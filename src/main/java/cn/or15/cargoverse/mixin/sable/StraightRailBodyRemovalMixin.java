package cn.or15.cargoverse.mixin.sable;

import cn.or15.cargoverse.rail.StraightRailTrolleys;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
public abstract class StraightRailBodyRemovalMixin {
    @Inject(method = "onSubLevelRemoved", at = @At("HEAD"))
    private void cargoverse$releaseTrolley(SubLevel body, SubLevelRemovalReason reason, CallbackInfo callback) {
        if (body instanceof ServerSubLevel server) StraightRailTrolleys.beforeBodyRemoved(server, reason == SubLevelRemovalReason.REMOVED);
    }
}
