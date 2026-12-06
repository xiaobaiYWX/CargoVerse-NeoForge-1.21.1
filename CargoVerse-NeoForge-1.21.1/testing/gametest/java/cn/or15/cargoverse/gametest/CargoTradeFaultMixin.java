package cn.or15.cargoverse.gametest;

import cn.or15.cargoverse.trade.CargoTradeFaults;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Installed only by runGameTestServer, after the real inverse action has been registered. */
@Mixin(targets="cn.or15.cargoverse.trade.CargoTradeTransaction", remap=false)
public abstract class CargoTradeFaultMixin {
    @Inject(method="apply", at=@At("RETURN"))
    private void cargoverse$afterMutation(String checkpoint, Runnable mutation, Runnable compensation, CallbackInfo ci) {
        CargoTradeFaults.checkpoint(checkpoint);
    }
    @Inject(method="addCompensation", at=@At("RETURN"))
    private void cargoverse$afterCompensation(String checkpoint, Runnable compensation, CallbackInfo ci) {
        CargoTradeFaults.checkpoint(checkpoint);
    }
}
