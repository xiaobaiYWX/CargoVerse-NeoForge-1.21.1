package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapTableWorldPosition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

import java.util.List;

/** Client entry point for the standalone trade-map subsystem. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class TradeMapClient {
    private static final TradeMapClientController CONTROLLER =
        new TradeMapClientController(Minecraft.getInstance());

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        CONTROLLER.tick();
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level
            && event.getChunk() instanceof LevelChunk chunk) {
            CONTROLLER.onChunkLoaded(level, chunk.getPos());
        }
    }

    public static void onBlockUpdated(ClientLevel level, BlockPos position) {
        CONTROLLER.onBlockUpdated(level, position);
    }

    public static void openScreen(BlockPos controllerPos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        TradeMapTableWorldPosition.resolve(minecraft.level, controllerPos)
            .ifPresent(worldPosition -> minecraft.setScreen(
                new TradeMapScreen(CONTROLLER, controllerPos, worldPosition)));
    }

    static TradeMapClientController controller() {
        return CONTROLLER;
    }

    public static void receiveStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        CONTROLLER.receiveStructureMarkers(entries);
    }

    public static void receiveTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries) {
        CONTROLLER.receiveTradePointMarkers(entries);
    }

    public static void receiveNavigationMarkers(
        List<TradeMapNavigationMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullSnapshot) {
        CONTROLLER.receiveNavigationMarkers(entries, removedMarkerIds,
            fullSnapshot);
    }

    public static void receiveWorldIdentity(String fingerprint) {
        CONTROLLER.receiveWorldIdentity(fingerprint);
    }

    public static void updateTradePointTerminalData(BlockPos terminalPos, int level,
                                                    List<String> consumedCargoGoods,
                                                    List<String> outputCargoGoods) {
        CONTROLLER.updateTradePointTerminalData(terminalPos, level,
            consumedCargoGoods, outputCargoGoods);
    }

    private TradeMapClient() {
    }
}
