package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** Connector diagnosis/endpoint approval only; remote binding is no longer a player operation. */
public final class PlayerTradePointBindingService {
    public static boolean recognizes(BlockState state) {
        var block = state.getBlock();
        return PlayerTradeLogisticsEndpoints.accepts(state)
            || block instanceof PlayerTradeAreaMarkerBlock || block instanceof PlayerTradeLogisticsTunnelBlock;
    }
    public static void use(ServerPlayer player, BlockPos pos, BlockState state) {
        if (!PlayerTradeFacilityAccess.requireStatic(player, pos)) return;
        var level = player.serverLevel(); var network = PlayerTradeLogisticsNetwork.get(level);
        var entity = PlayerTradeLogisticsEndpoints.resolve(level, pos);
        boolean passiveRod = false;
        if (level.getBlockEntity(pos) instanceof PlayerTradeAreaMarkerBlockEntity marker) {
            passiveRod = true;
            entity = marker.terminal() instanceof net.minecraft.world.level.block.entity.BlockEntity terminal ? terminal : null;
        }
        if (entity instanceof PlayerTradePointBoundComponent component && component.tradePointId() == null
            && !passiveRod
            && network.approve(level, pos, player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.network_approved"), true);
            return;
        }
        var id = entity instanceof PlayerTradePointBlockEntity core ? core.tradePointId()
            : entity instanceof PlayerTradePointBoundComponent component ? component.tradePointId() : network.ownerAt(pos);
        var core = PlayerTradePointSavedData.get(level).resolve(level, id);
        player.displayClientMessage(core == null ? Component.translatable("message.cargoverse.player_trade_point.network_unconnected")
            : Component.translatable("message.cargoverse.player_trade_point.network_diagnostic", core.tradePointDisplayName(),
                core.isOpen() ? Component.translatable("message.cargoverse.player_trade_point.network_active")
                    : Component.translatable("message.cargoverse.player_trade_point.network_inactive")), true);
    }
    private PlayerTradePointBindingService() {}
}
