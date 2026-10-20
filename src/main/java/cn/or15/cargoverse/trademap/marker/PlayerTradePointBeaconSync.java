package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

/** The single tower publishes an ordinary marker or a bound trade-point marker. */
public final class PlayerTradePointBeaconSync {
    public static void update(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        publish(level, beacon, true);
    }

    public static void register(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        publish(level, beacon, false);
    }

    public static void setBroadcasting(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        update(level, beacon);
    }

    private static void publish(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon,
                                boolean force) {
        if (!PlayerTradeFacilityAccess.isStatic(level, beacon.getBlockPos())) {
            suspend(level, beacon);
            return;
        }
        if (!PlayerTradeBeaconBlock.isComplete(level, beacon.getBlockPos(), beacon.getBlockState())) return;
        BlockPos previousPosition = beacon.publishedBeaconPosition();
        if (previousPosition != null && !previousPosition.equals(beacon.getBlockPos())) {
            remove(level, previousPosition);
        }
        beacon.setPublishedBeaconPosition(beacon.getBlockPos());
        String id = markerId(level, beacon.getBlockPos());
        var data = TradeMapSharedMarkerSavedData.get(level.getServer());
        if (beacon.tradePointId() == null) {
            boolean changed = data.removePlayerTradePoint(id);
            var marker = new TradeMapSharedMarkerSavedData.NavigationMarker(id,
                level.dimension().location(), beacon.markerName(), beacon.getBlockPos(),
                null, beacon.beaconBroadcasting());
            changed |= data.upsertNavigation(marker);
            if (force || changed) {
                broadcast(level, new TradeMapTradePointMarkersPacket(List.of(), List.of(id)));
                broadcastNavigation(level, beacon.beaconBroadcasting()
                    ? new TradeMapNavigationMarkersPacket(List.of(TradeMapSharedMarkerSync.navigationEntry(marker)), List.of())
                    : new TradeMapNavigationMarkersPacket(List.of(), List.of(id)));
            }
        } else {
            boolean changed = data.removeNavigation(id);
            var marker = marker(level, beacon);
            changed |= data.upsertPlayerTradePoint(marker);
            if (force || changed) {
                broadcastNavigation(level, new TradeMapNavigationMarkersPacket(List.of(), List.of(id)));
                broadcast(level, beacon.beaconBroadcasting()
                    ? new TradeMapTradePointMarkersPacket(List.of(entry(marker)), List.of())
                    : new TradeMapTradePointMarkersPacket(List.of(), List.of(id)));
            }
        }
    }

    public static void suspend(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        BlockPos position = beacon.publishedBeaconPosition();
        if (position == null) return;
        remove(level, position);
        beacon.setPublishedBeaconPosition(null);
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        String id = markerId(level, pos);
        var data = TradeMapSharedMarkerSavedData.get(level.getServer());
        data.removePlayerTradePoint(id);
        data.removeNavigation(id);
        broadcast(level, new TradeMapTradePointMarkersPacket(List.of(), List.of(id)));
        broadcastNavigation(level, new TradeMapNavigationMarkersPacket(List.of(), List.of(id)));
    }

    public static TradeMapTradePointMarkersPacket.Entry entry(
        TradeMapSharedMarkerSavedData.PlayerTradePointMarker marker) {
        UUID owner = marker.ownerId() == null ? new UUID(0L, 0L) : marker.ownerId();
        var type = ResourceLocation.fromNamespaceAndPath("cargoverse", "player_trade_point/" + owner);
        return new TradeMapTradePointMarkersPacket.Entry(marker.markerId(), marker.dimension(), type,
            marker.displayName(), TradeMapTradePointMarkersPacket.PLAYER_TRADE_POINT_LEVEL,
            marker.position(), marker.position().getX(), marker.position().getZ(),
            marker.position().getX(), marker.position().getZ(), marker.consumedCargoGoods(),
            marker.outputCargoGoods(), new TradeMapDiscoveryInfo("", 0L));
    }

    private static TradeMapSharedMarkerSavedData.PlayerTradePointMarker marker(
        ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        String id = markerId(level, beacon.getBlockPos());
        var previous = TradeMapSharedMarkerSavedData.get(level.getServer()).playerTradePoint(id);
        List<String> consumed = previous == null ? List.of() : previous.consumedCargoGoods();
        List<String> output = previous == null ? List.of() : previous.outputCargoGoods();
        var core = beacon.core();
        if (core != null) {
            List<PlayerTradeListing> listings = core.listingSnapshot();
            consumed = listings.stream().filter(PlayerTradeListing::purchasesEnabled)
                .map(PlayerTradeListing::cargoGoodId).toList();
            output = listings.stream().filter(PlayerTradeListing::salesEnabled)
                .map(PlayerTradeListing::cargoGoodId).toList();
        }
        return new TradeMapSharedMarkerSavedData.PlayerTradePointMarker(id,
            level.dimension().location(), beacon.markerName(), beacon.getBlockPos(),
            beacon.ownerId(), beacon.beaconBroadcasting(), consumed, output);
    }

    private static void broadcastNavigation(ServerLevel level, TradeMapNavigationMarkersPacket packet) {
        for (var player : level.players()) PacketDistributor.sendToPlayer(player, packet);
    }

    private static void broadcast(ServerLevel level, TradeMapTradePointMarkersPacket packet) {
        for (var player : level.players()) PacketDistributor.sendToPlayer(player, packet);
    }

    private static String markerId(ServerLevel level, BlockPos pos) {
        return "player_trade_point|" + level.dimension().location() + "|"
            + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    private PlayerTradePointBeaconSync() {}
}
