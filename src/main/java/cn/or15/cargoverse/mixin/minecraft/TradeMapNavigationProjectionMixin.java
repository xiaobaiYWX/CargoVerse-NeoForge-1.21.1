package cn.or15.cargoverse.mixin.minecraft;

import cn.or15.cargoverse.client.trademap.TradeMapNavigationHud;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class TradeMapNavigationProjectionMixin {
    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(D)Lorg/joml/Matrix4f;",
        ordinal = 0))
    private Matrix4f cargoverse$projectNavigationMarker(Matrix4f projection) {
        var client = Minecraft.getInstance();
        // Camera setup and dynamic FOV are complete. View bobbing and hurt tilt follow this call.
        TradeMapNavigationHud.capture(client, client.gameRenderer.getMainCamera(), projection);
        return projection;
    }
}
