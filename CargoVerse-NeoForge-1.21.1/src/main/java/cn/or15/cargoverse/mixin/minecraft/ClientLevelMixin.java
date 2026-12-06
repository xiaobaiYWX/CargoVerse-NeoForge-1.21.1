package cn.or15.cargoverse.mixin.minecraft;

import cn.or15.cargoverse.client.trademap.TradeMapClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks an already sampled client chunk dirty when the server changes a block. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("TAIL"))
    private void cargoverse$refreshTradeMapChunk(BlockPos position,
                                                  BlockState oldState,
                                                  BlockState newState,
                                                  int flags,
                                                  CallbackInfo callback) {
        if (oldState != newState) {
            TradeMapClient.onBlockUpdated((ClientLevel) (Object) this, position);
        }
    }
}
