package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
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
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Shared player map facade: lifecycle, host-specific views, queries and network delivery. */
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

    public static void onBlockUpdated(ClientLevel level, BlockPos position) {
        CONTROLLER.onBlockUpdated(level, position);
    }

    public static TradeMapView createView() {
        return new TradeMapView(CONTROLLER, playerPosition());
    }

    /** Shares map knowledge, not destination state, with the handbook or other instruments. */
    public static TradeMapView createInstrumentView(
        Supplier<NavigationTarget> destination, Consumer<NavigationTarget> update) {
        var selection = new TradeMapInstrumentSelection();
        return new TradeMapView(CONTROLLER, playerPosition(), marker -> {
            var level = Minecraft.getInstance().level;
            if (level != null) selection.select(marker, level.dimension().location(), update);
        }, () -> selection.reference(destination.get(), CONTROLLER::knownDestinationReference));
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

    public static double navigationDistance(TradeMapNavigationDestination destination) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return 0.0D;
        return destination.distanceFrom(TradeMapWorldPosition.project(
            client.level, client.player.position()));
    }

    public static void renderNavigationDestinationIcon(GuiGraphics graphics,
        TradeMapNavigationDestination destination, int x, int y, int size) {
        TradeMapMarkerIconRenderer.drawDestinationIcon(graphics, destination, x, y, size);
    }

    public static List<TradeMapPotentialRoutes.Route> potentialRoutes(
        Map<String, Long> cargoUnits) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return List.of();
        return CONTROLLER.potentialRoutes(cargoUnits,
            TradeMapWorldPosition.project(client.level, client.player.position()));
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

    public static void receiveNavigationMarkers(
        List<TradeMapNavigationMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullSnapshot) {
        CONTROLLER.receiveNavigationMarkers(entries, removedMarkerIds,
            fullSnapshot);
    }

    public static void receiveWorldIdentity(String fingerprint) {
        CONTROLLER.receiveWorldIdentity(fingerprint);
    }

    private TradeMapClient() {
    }
}
