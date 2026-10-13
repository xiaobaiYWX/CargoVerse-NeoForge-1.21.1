package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import cn.or15.cargoverse.trademap.TradeMapTableWorldPosition;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Publishes bound player beacons as full trade-point map markers. */
public final class PlayerTradePointBeaconSync {
    private static final String PLAYER_TRADE_POINT_PATH =
        "player_trade_point/";

    public static void update(ServerLevel level,
                              PlayerTradePointAuxiliaryBlockEntity beacon) {
        var marker = marker(level, beacon);
        TradeMapSharedMarkerSavedData.get(level.getServer())
            .upsertPlayerTradePoint(marker);
        removeLegacyNavigationMarker(level, marker.markerId());
        if (!beacon.beaconBroadcasting()) return;
        broadcast(level, new TradeMapTradePointMarkersPacket(
            List.of(entry(marker)), List.of()));
    }

    public static void register(ServerLevel level,
                                PlayerTradePointAuxiliaryBlockEntity beacon) {
        var marker = marker(level, beacon);
        boolean changed = TradeMapSharedMarkerSavedData.get(level.getServer())
            .upsertPlayerTradePoint(marker);
        removeLegacyNavigationMarker(level, marker.markerId());
        if (changed && beacon.beaconBroadcasting()) {
            broadcast(level, new TradeMapTradePointMarkersPacket(
                List.of(entry(marker)), List.of()));
        }
    }

    /** Updates saved visibility without retracting a marker from local maps. */
    public static void setBroadcasting(ServerLevel level,
                                       PlayerTradePointAuxiliaryBlockEntity beacon) {
        update(level, beacon);
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        String id = markerId(level, pos);
        TradeMapSharedMarkerSavedData data =
            TradeMapSharedMarkerSavedData.get(level.getServer());
        data.removePlayerTradePoint(id);
        data.removeNavigation(id);
        broadcast(level, new TradeMapTradePointMarkersPacket(List.of(),
            List.of(id)));
        broadcastNavigationRemoval(level, id);
    }

    public static TradeMapTradePointMarkersPacket.Entry entry(
        TradeMapSharedMarkerSavedData.PlayerTradePointMarker marker) {
        return new TradeMapTradePointMarkersPacket.Entry(marker.markerId(),
            marker.dimension(), markerType(marker.ownerId()),
            marker.displayName(),
            TradeMapTradePointMarkersPacket.PLAYER_TRADE_POINT_LEVEL,
            marker.position(), marker.position().getX(),
            marker.position().getZ(), marker.position().getX(),
            marker.position().getZ(), marker.consumedCargoGoods(),
            marker.outputCargoGoods(), new TradeMapDiscoveryInfo("", 0L));
    }

    /**
     * Carries the owner through the existing marker type field so old client
     * marker files and natural trade-point packets keep their current format.
     */
    private static ResourceLocation markerType(java.util.UUID ownerId) {
        java.util.UUID safeOwner = ownerId == null
            ? new java.util.UUID(0L, 0L) : ownerId;
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            PLAYER_TRADE_POINT_PATH + safeOwner);
    }

    private static TradeMapSharedMarkerSavedData.PlayerTradePointMarker marker(
        ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        String id = markerId(level, beacon.getBlockPos());
        TradeMapSharedMarkerSavedData data =
            TradeMapSharedMarkerSavedData.get(level.getServer());
        var previous = data.playerTradePoint(id);
        List<String> consumed = previous == null
            ? List.of() : previous.consumedCargoGoods();
        List<String> output = previous == null
            ? List.of() : previous.outputCargoGoods();
        var core = beacon.core();
        if (core != null) {
            List<PlayerTradeListing> listings = core.listingSnapshot();
            consumed = listings.stream()
                .filter(PlayerTradeListing::purchasesEnabled)
                .map(PlayerTradeListing::cargoGoodId).toList();
            output = listings.stream()
                .filter(PlayerTradeListing::salesEnabled)
                .map(PlayerTradeListing::cargoGoodId).toList();
        }
        Vec3 projected = TradeMapTableWorldPosition.project(level,
            Vec3.atCenterOf(beacon.getBlockPos()));
        return new TradeMapSharedMarkerSavedData.PlayerTradePointMarker(id,
            level.dimension().location(), beacon.markerName(),
            BlockPos.containing(projected), beacon.markerOwner(),
            beacon.beaconBroadcasting(), consumed, output);
    }

    private static void removeLegacyNavigationMarker(ServerLevel level,
                                                       String markerId) {
        if (TradeMapSharedMarkerSavedData.get(level.getServer())
            .removeNavigation(markerId)) {
            broadcastNavigationRemoval(level, markerId);
        }
    }

    private static void broadcastNavigationRemoval(ServerLevel level,
                                                    String markerId) {
        var packet = new TradeMapNavigationMarkersPacket(List.of(),
            List.of(markerId));
        for (var player : level.players()) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private static void broadcast(ServerLevel level,
                                  TradeMapTradePointMarkersPacket packet) {
        for (var player : level.players()) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private static String markerId(ServerLevel level, BlockPos pos) {
        return "player_trade_point|" + level.dimension().location() + "|"
            + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    private PlayerTradePointBeaconSync() {}
}
