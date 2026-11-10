package cn.or15.cargoverse.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Only the dedicated test launch loads this configuration; the release mod never changes world placement. */
@Mixin(GameTestServer.class)
abstract class GameTestOriginMixin {
    @ModifyVariable(method = "startTests", at = @At("STORE"), ordinal = 0)
    private BlockPos cargoverse$repeatablePhysicsOrigin(BlockPos randomized) {
        return new BlockPos(Integer.parseInt(System.getProperty("cargoverse.gameTestOriginX", "0")), -59,
            Integer.parseInt(System.getProperty("cargoverse.gameTestOriginZ", "0")));
    }
}
