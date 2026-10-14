package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.network.TradeMapWorldIdentityPacket;
import cn.or15.cargoverse.trademap.TradeMapWorldIdentity;
import cn.or15.cargoverse.trademap.TradeMapWorldIdentitySavedData;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Login/dimension snapshots and incremental broadcasts for shared map metadata. */
public final class TradeMapSharedMarkerSync {
    private static final int PACKET_BATCH_SIZE = 128;

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncAllTo(player);
    }

    public static void onPlayerChangedDimension(
        PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncAllTo(player);
    }

    public static void syncAllTo(ServerPlayer player) {
        TradeMapWorldIdentitySavedData worldIdentity =
            TradeMapWorldIdentitySavedData.get(player.getServer());
        PacketDistributor.sendToPlayer(player, new TradeMapWorldIdentityPacket(
            TradeMapWorldIdentity.fromWorld(worldIdentity.worldId(),
                player.getServer().overworld().getSeed())));
        TradeMapSharedMarkerSavedData data =
            TradeMapSharedMarkerSavedData.get(player.getServer());
        List<TradeMapNavigationMarkersPacket.Entry> navigation = data.navigationMarkers()
            .stream()
            .filter(marker -> player.serverLevel().dimension().location()
                .equals(marker.dimension()))
            .filter(marker -> marker.visibleTo(player.getUUID()))
            .map(TradeMapSharedMarkerSync::navigationEntry)
            .toList();
        List<String> legacyPlayerMarkerIds = data.playerTradePoints().stream()
            .map(TradeMapSharedMarkerSavedData.PlayerTradePointMarker::markerId)
            .toList();
        sendNavigationSnapshot(player, navigation);
        sendNavigationRemovals(player, legacyPlayerMarkerIds);
        List<TradeMapTradePointMarkersPacket.Entry> playerTradePoints =
            data.playerTradePoints().stream()
                .filter(marker -> player.serverLevel().dimension().location()
                    .equals(marker.dimension()))
                .filter(marker -> marker.visibleTo(player.getUUID()))
                .map(PlayerTradePointBeaconSync::entry)
                .toList();
        sendPlayerTradePointSnapshot(player, playerTradePoints);
    }

    public static TradeMapStructureMarkersPacket.Entry structureEntry(
        TradeMapSharedMarkerSavedData.StructureMarker marker,
        boolean visitedByRecipient) {
        return new TradeMapStructureMarkersPacket.Entry(marker.instanceId(),
            marker.dimension(), marker.structureId(), marker.iconSet(),
            marker.displayName(), marker.position(), marker.minX(), marker.minZ(),
            marker.maxX(), marker.maxZ(), marker.discovery(),
            visitedByRecipient);
    }

    public static TradeMapNavigationMarkersPacket.Entry navigationEntry(
        TradeMapSharedMarkerSavedData.NavigationMarker marker) {
        return new TradeMapNavigationMarkersPacket.Entry(marker.markerId(),
            marker.dimension(), marker.displayName(), marker.position());
    }

    private static void sendNavigationSnapshot(
        ServerPlayer player, List<TradeMapNavigationMarkersPacket.Entry> entries) {
        if (entries.isEmpty()) {
            PacketDistributor.sendToPlayer(player,
                new TradeMapNavigationMarkersPacket(List.of(), List.of(), true));
            return;
        }
        boolean first = true;
        for (int start = 0; start < entries.size(); start += PACKET_BATCH_SIZE) {
            int end = Math.min(entries.size(), start + PACKET_BATCH_SIZE);
            PacketDistributor.sendToPlayer(player,
                new TradeMapNavigationMarkersPacket(
                    entries.subList(start, end), List.of(), first));
            first = false;
        }
    }

    private static void sendNavigationRemovals(ServerPlayer player,
                                                List<String> markerIds) {
        for (int start = 0; start < markerIds.size();
             start += PACKET_BATCH_SIZE) {
            int end = Math.min(markerIds.size(), start + PACKET_BATCH_SIZE);
            PacketDistributor.sendToPlayer(player,
                new TradeMapNavigationMarkersPacket(List.of(),
                    markerIds.subList(start, end)));
        }
    }

    private static void sendPlayerTradePointSnapshot(ServerPlayer player,
        List<TradeMapTradePointMarkersPacket.Entry> entries) {
        if (entries.isEmpty()) {
            PacketDistributor.sendToPlayer(player,
                new TradeMapTradePointMarkersPacket(List.of(), List.of(), true));
            return;
        }
        boolean first = true;
        for (int start = 0; start < entries.size();
             start += PACKET_BATCH_SIZE) {
            int end = Math.min(entries.size(), start + PACKET_BATCH_SIZE);
            PacketDistributor.sendToPlayer(player,
                new TradeMapTradePointMarkersPacket(
                    entries.subList(start, end), List.of(), first));
            first = false;
        }
    }

    private TradeMapSharedMarkerSync() {
    }
}
