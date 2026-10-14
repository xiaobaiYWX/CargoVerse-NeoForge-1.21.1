package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server-side configuration rules; packets transport values without owning the business logic. */
public final class NavigationGuideConfiguration {
    public static boolean apply(ServerPlayer player, ResourceLocation dimension, BlockPos position,
                                double p, double i, double d, double deadZone) {
        if (player == null || player.isSpectator() || !NavigationPidSettings.valid(p, i, d, deadZone)
            || !player.serverLevel().dimension().location().equals(dimension)
            || !player.serverLevel().hasChunk(SectionPos.blockToSectionCoord(position.getX()),
                SectionPos.blockToSectionCoord(position.getZ()))
            || !(player.level().getBlockEntity(position) instanceof NavigationGuideBlockEntity guide)
            || player.position().distanceToSqr(TradeMapWorldPosition.project(player.level(),
                Vec3.atCenterOf(position))) > 64.0D) return false;
        guide.setPidSettings(new NavigationPidSettings(p, i, d, deadZone));
        return true;
    }

    private NavigationGuideConfiguration() {}
}
