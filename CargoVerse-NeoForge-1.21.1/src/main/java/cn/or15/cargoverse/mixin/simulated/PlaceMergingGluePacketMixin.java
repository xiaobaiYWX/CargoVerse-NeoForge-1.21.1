package cn.or15.cargoverse.mixin.simulated;

import cn.or15.cargoverse.cargo.CargoProtectionHandler;
import foundry.veil.api.network.handler.ServerPacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

    @Shadow
    public abstract Direction parentFacing();

    @Shadow
    public abstract Direction childFacing();

    @Inject(method = "handle(Lfoundry/veil/api/network/handler/ServerPacketContext;)V", at = @At("HEAD"), cancellable = true)
    private void cargoverse$cancelCargoGlue(ServerPacketContext context, CallbackInfo ci) {
        if (!(context.level() instanceof ServerLevel level)) {
            return;
        }
        if (CargoProtectionHandler.canBypassProtection(context.player())) {
            return;
        }

        // Simulated draws the glue preview on the client; the authoritative merge happens here on the server.
        BlockPos parent = parentPos();
        BlockPos child = childPos();
        if (isCargoGlueEndpoint(level, parent, parentFacing())
                || isCargoGlueEndpoint(level, child, childFacing())) {
            ci.cancel();
        }
    }

    private static boolean isCargoGlueEndpoint(ServerLevel level, BlockPos pos, Direction facing) {
        return CargoProtectionHandler.isCargoBlock(level, pos)
                || CargoProtectionHandler.isCargoBlock(level, pos.relative(facing));
    }
}

