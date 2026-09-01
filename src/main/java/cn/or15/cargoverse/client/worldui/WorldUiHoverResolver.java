package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiHitResolver;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.client.Minecraft;

import java.util.Optional;

/** Client hover helper. It predicts only highlighting; the server resolves the hit again. */
public final class WorldUiHoverResolver {
    public static Optional<WorldUiResolvedHit> resolve(
        WorldUiDefinitionRegistry definitions, WorldUiTargetSnapshot target,
        BlockHitResult hit) {
        return WorldUiHitResolver.resolve(definitions, target, hit,
            1.0D / 16.0D + 1.0E-5D);
    }

    /** Resolves the actionable region under the local player's crosshair. */
    public static Optional<WorldUiResolvedHit> resolveRay(
        WorldUiDefinitionRegistry definitions, WorldUiTargetSnapshot target,
        float partialTick, double maxDistance) {
        var player = Minecraft.getInstance().player;
        if (player == null) return Optional.empty();
        return WorldUiHitResolver.resolveRay(definitions, target,
            player.getEyePosition(partialTick), player.getViewVector(partialTick), maxDistance);
    }

    private WorldUiHoverResolver() {
    }
}
