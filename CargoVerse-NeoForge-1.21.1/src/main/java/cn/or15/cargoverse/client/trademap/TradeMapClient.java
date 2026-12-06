package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.PlayerNavigationWaypoint;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

import java.util.List;
import java.util.Locale;

/** Player map facade for lifecycle, views, queries and network delivery. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class TradeMapClient {
    private static final TradeMapClientController CONTROLLER =
        new TradeMapClientController(Minecraft.getInstance());

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        CONTROLLER.tick();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CONTROLLER.disconnect();
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level
            && event.getChunk() instanceof LevelChunk chunk) {
            CONTROLLER.onChunkLoaded(level, chunk.getPos());
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) {
            CONTROLLER.onChunkUnloaded(level, event.getChunk().getPos());
        }
    }

    public static void onBlockUpdated(ClientLevel level, BlockPos position) {
        CONTROLLER.onBlockUpdated(level, position);
    }

    public static TradeMapView createView() {
        return new TradeMapView(CONTROLLER, playerPosition());
    }

    public static void receiveNavigation(PlayerNavigationWaypoint waypoint) {
        CONTROLLER.receiveNavigation(waypoint);
    }

    private static Vec3 playerPosition() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && minecraft.player != null
            ? TradeMapWorldPosition.project(minecraft.level,
                minecraft.player.position()) : Vec3.ZERO;
    }

    public static TradeMapNavigationDestination navigationDestination() {
        return CONTROLLER.navigationDestination();
    }

    public static void clearNavigation() {
        CONTROLLER.clearNavigation();
    }

    public static String navigationDistanceText(TradeMapNavigationDestination destination) {
        return String.format(Locale.ROOT, "%,d m", Math.round(destination.distanceFrom(playerPosition())));
    }

    public static void renderNavigationDestinationIcon(GuiGraphics graphics,
        TradeMapNavigationDestination destination, int x, int y, int size) {
        TradeMapMarkerIconRenderer.drawDestinationIcon(graphics, destination, x, y, size);
    }

    public static void receiveStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        CONTROLLER.receiveStructureMarkers(entries);
    }

    public static void receiveTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullPlayerSnapshot) {
        CONTROLLER.receiveTradePointMarkers(entries, removedMarkerIds, fullPlayerSnapshot);
    }

    public static void receiveWorldIdentity(String fingerprint) {
        CONTROLLER.receiveWorldIdentity(fingerprint);
    }

    private TradeMapClient() {
    }
}
