package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class PlayerTradeLogisticsEvents {
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        PlayerTradeLogisticsNetwork.tickAll(event.getServer());
    }
    @SubscribeEvent public static void chunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) PlayerTradeLogisticsNetwork.get(level).chunkChanged(level, event.getChunk().getPos());
    }
    @SubscribeEvent public static void chunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PlayerTradeLogisticsNetwork.get(level).chunkChanged(level, event.getChunk().getPos());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Player player
            && affectsNetwork(event.getPlacedBlock())) {
            if (event.getPlacedBlock().getBlock() instanceof PlayerTradeLogisticsTunnelBlock) {
                // The conflicting new block is consumed normally, then broken with
                // native drops. Do not also cancel/refund its placement.
                if (PlayerTradeLogisticsNetwork.get(level).rejectTunnelPlacement(level, event.getPos(), player.getUUID())) return;
                for (var pos : PlayerTradeTunnelConnections.affected(event.getPos())) {
                    var id = PlayerTradeLogisticsNetwork.get(level).ownerAt(pos);
                    var owner = PlayerTradePointSavedData.get(level).ownerOf(id);
                    var entity = PlayerTradeLogisticsEndpoints.resolve(level, pos);
                    if (owner == null && entity instanceof PlayerTradePointBoundComponent component) owner = component.ownerId();
                    if (owner != null && !owner.equals(player.getUUID())) {
                        event.setCanceled(true);
                        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.cargoverse.player_trade_terminal.owner_only"), true);
                        return;
                    }
                }
            }
            PlayerTradeLogisticsNetwork.get(level).placed(level, event.getPos(), player.getUUID());
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void broken(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level && affectsNetwork(event.getState()))
            PlayerTradeLogisticsNetwork.get(level).changed(level, event.getPos());
    }
    private static boolean affectsNetwork(BlockState state) {
        return state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock || PlayerTradeLogisticsEndpoints.accepts(state);
    }
    private PlayerTradeLogisticsEvents() {}
}
