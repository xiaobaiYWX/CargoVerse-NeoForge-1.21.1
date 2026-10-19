package cn.or15.cargoverse.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;

public final class ServerPacketValidation {
    private ServerPacketValidation() {}

    public static boolean loaded(ServerPlayer player, BlockPos pos) {
        return player != null && pos != null && player.serverLevel().hasChunk(
            SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }
}
