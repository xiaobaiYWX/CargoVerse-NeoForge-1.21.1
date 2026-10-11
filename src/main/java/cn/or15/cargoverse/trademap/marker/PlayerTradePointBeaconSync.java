package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapTableWorldPosition;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Publishes bound player trade-point beacons to the shared trade map. */
public final class PlayerTradePointBeaconSync {
    public static void update(ServerLevel level,
                              PlayerTradePointAuxiliaryBlockEntity beacon) {
        var marker = marker(level, beacon);
        TradeMapSharedMarkerSavedData.get(level.getServer())
            .upsertNavigation(marker);
        if (!beacon.beaconBroadcasting()) return;
        var packet = new TradeMapNavigationMarkersPacket(
            List.of(TradeMapSharedMarkerSync.navigationEntry(marker)),
            List.of());
        for (var player : level.players()) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    public static void register(ServerLevel level,
                                PlayerTradePointAuxiliaryBlockEntity beacon) {
        var marker = marker(level, beacon);
        boolean changed = TradeMapSharedMarkerSavedData.get(level.getServer())
            .upsertNavigation(marker);
        if (changed && beacon.beaconBroadcasting()) {
            var packet = new TradeMapNavigationMarkersPacket(
                List.of(TradeMapSharedMarkerSync.navigationEntry(marker)),
                List.of());
            for (var player : level.players()) {
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }

    /** Updates saved visibility without retracting a marker from local maps. */
    public static void setBroadcasting(ServerLevel level,
                                       PlayerTradePointAuxiliaryBlockEntity beacon) {
        update(level, beacon);
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        String id = markerId(level, pos);
        TradeMapSharedMarkerSavedData.get(level.getServer())
            .removeNavigation(id);
        var packet = new TradeMapNavigationMarkersPacket(List.of(),
            List.of(id));
        for (var player : level.players()) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private static TradeMapSharedMarkerSavedData.NavigationMarker marker(
        ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        Vec3 projected = TradeMapTableWorldPosition.project(level,
            Vec3.atCenterOf(beacon.getBlockPos()));
        return new TradeMapSharedMarkerSavedData.NavigationMarker(
            markerId(level, beacon.getBlockPos()),
            level.dimension().location(), beacon.markerName(),
            BlockPos.containing(projected), beacon.markerOwner(),
            beacon.beaconBroadcasting());
    }

    private static String markerId(ServerLevel level, BlockPos pos) {
        return "player_trade_point|" + level.dimension().location() + "|"
            + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    private PlayerTradePointBeaconSync() {}
}
