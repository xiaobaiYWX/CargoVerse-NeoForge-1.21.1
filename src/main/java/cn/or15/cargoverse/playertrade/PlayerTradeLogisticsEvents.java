package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.playertrade.enclosure.EnclosureAreas;
import cn.or15.cargoverse.block.AutomaticCargoUnloaderBlock;
import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class PlayerTradeLogisticsEvents {
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        PlayerTradeLogisticsNetwork.tickAll(event.getServer());
        for(var level:event.getServer().getAllLevels())EnclosureAreas.tick(level);
    }
    @SubscribeEvent public static void chunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            PlayerTradeLogisticsNetwork.get(level).chunkLoaded(level,event.getChunk().getPos());
            EnclosureAreas.chunkLoaded(level,event.getChunk().getPos());
        }
    }
    @SubscribeEvent public static void chunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            PlayerTradeLogisticsNetwork.get(level).chunkUnloaded(level, event.getChunk().getPos());
            EnclosureAreas.chunkUnloaded(level,event.getChunk().getPos());
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void placed(BlockEvent.EntityPlaceEvent event) {
        if(!event.isCanceled() && event.getLevel() instanceof ServerLevel level && affectsNetwork(event.getPlacedBlock()))
            PlayerTradeLogisticsNetwork.get(level).changed(level,event.getPos());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void broken(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level && affectsNetwork(event.getState()))
            PlayerTradeLogisticsNetwork.get(level).changed(level, event.getPos());
    }
    private static boolean affectsNetwork(BlockState state) {
        return state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock
            || state.getBlock() instanceof AutomaticCargoUnloaderBlock || PlayerTradeLogisticsEndpoints.accepts(state);
    }
    private PlayerTradeLogisticsEvents() {}
}
