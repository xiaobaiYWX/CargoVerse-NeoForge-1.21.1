package cn.or15.cargoverse.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import net.minecraft.world.phys.Vec3;

public final class ServerPacketValidation {
    private ServerPacketValidation() {}

    public static boolean loaded(ServerPlayer player, BlockPos pos) {
        return player != null && pos != null && player.serverLevel().hasChunk(
            SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    /** Administrative configuration must not load a chunk or bypass spectator interaction rules. */
    public static boolean canEditAdministrativeBlock(ServerPlayer player, BlockPos pos) {
        return loaded(player, pos) && !player.isSpectator()
            && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0D
            && CargoVerseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
    }
}
