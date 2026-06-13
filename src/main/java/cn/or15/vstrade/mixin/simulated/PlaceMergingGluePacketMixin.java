package cn.or15.vstrade.mixin.simulated;

import cn.or15.vstrade.cargo.CargoProtectionHandler;
import foundry.veil.api.network.handler.ServerPacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.simulated_team.simulated.network.packets.PlaceMergingGluePacket", remap = false)
public abstract class PlaceMergingGluePacketMixin {
    @Shadow
    public abstract BlockPos parentPos();

    @Shadow
    public abstract BlockPos childPos();

    @Inject(method = "handle(Lfoundry/veil/api/network/handler/ServerPacketContext;)V", at = @At("HEAD"), cancellable = true)
    private void vs_trade$cancelCargoGlue(ServerPacketContext context, CallbackInfo ci) {
        if (!(context.level() instanceof ServerLevel level)) {
            return;
        }

        if (CargoProtectionHandler.isCargoBlock(level, parentPos())
                || CargoProtectionHandler.isCargoBlock(level, childPos())) {
            ci.cancel();
        }
    }
}
