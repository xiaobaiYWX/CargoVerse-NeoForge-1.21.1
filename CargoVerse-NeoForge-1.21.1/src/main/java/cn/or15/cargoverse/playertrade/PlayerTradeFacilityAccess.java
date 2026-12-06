package cn.or15.cargoverse.playertrade;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Player trade facilities use raw static-world coordinates, never vehicle projections. */
public final class PlayerTradeFacilityAccess {
    public static boolean isStatic(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        return SubLevelContainer.getContainer(level).getPlot(new ChunkPos(pos)) == null;
    }

    public static boolean isFacility(BlockState state) {
        return PlayerTradeLogisticsEndpoints.accepts(state)
            || state.getBlock() instanceof cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
    }

    public static boolean requireStatic(ServerPlayer player, BlockPos... positions) {
        if (player == null) return false;
        for (BlockPos pos : positions) {
            if (!isStatic(player.serverLevel(), pos)) {
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.player_trade_point.static_only"), true);
                return false;
            }
        }
        return true;
    }

    private PlayerTradeFacilityAccess() {}
}
