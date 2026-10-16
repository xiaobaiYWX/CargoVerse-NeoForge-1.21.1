package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Shared read-only access rules; only server-player entry points mutate configuration. */
public final class NavigationGuideConfiguration {
    public static boolean apply(ServerPlayer player, ResourceLocation dimension, BlockPos position,
                                double p, double i, double d, double deadZone) {
        if (!NavigationPidSettings.valid(p, i, d, deadZone)) return false;
        var guide = accessibleGuide(player, dimension, position);
        if (guide == null) return false;
        guide.setPidSettings(new NavigationPidSettings(p, i, d, deadZone));
        return true;
    }

    /** Map input edits a nearby instrument, never the player's handbook destination. */
    public static boolean setDestination(ServerPlayer player, ResourceLocation dimension, BlockPos position,
                                         NavigationTarget target) {
        var guide = accessibleGuide(player, dimension, position);
        if (guide == null || target != null && (!dimension.equals(target.dimension())
            || !player.serverLevel().isInWorldBounds(target.position()))) return false;
        guide.setDestination(target);
        return true;
    }

    /** Does not load chunks; physical distance also works for instruments on moving structures. */
    public static NavigationGuideBlockEntity accessibleGuide(Player player,
                                                              ResourceLocation dimension, BlockPos position) {
        if (player == null || player.isSpectator() || position == null
            || !player.level().dimension().location().equals(dimension)
            || !player.level().hasChunk(SectionPos.blockToSectionCoord(position.getX()),
                SectionPos.blockToSectionCoord(position.getZ()))
            || !(player.level().getBlockEntity(position) instanceof NavigationGuideBlockEntity guide)
            || player.position().distanceToSqr(TradeMapWorldPosition.project(player.level(),
                Vec3.atCenterOf(position))) > 64.0D) return null;
        return guide;
    }

    private NavigationGuideConfiguration() {}
}
