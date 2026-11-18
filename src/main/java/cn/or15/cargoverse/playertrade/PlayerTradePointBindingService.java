package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import net.minecraft.core.BlockPos;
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
        if(!PlayerTradeFacilityAccess.requireStatic(player,pos))return;
        var entity=PlayerTradeLogisticsEndpoints.resolve(player.serverLevel(),pos);
        if (entity instanceof cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity auxiliary
            && auxiliary.componentType() == PlayerTradePointComponentType.BEACON) {
            auxiliary.openBeaconSettings(player);
            return;
        }
        if(entity instanceof PlayerTradePointBoundComponent && PlayerTradeStationBinding.canManage(player,entity))
            cn.or15.cargoverse.menu.PlayerTradeInventoryMenu.open(player,entity);
    }
    private PlayerTradePointBindingService() {}
}
