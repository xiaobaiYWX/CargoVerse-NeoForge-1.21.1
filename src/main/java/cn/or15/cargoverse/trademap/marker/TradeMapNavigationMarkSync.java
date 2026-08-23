package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapTableWorldPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Converts named navigation beacons into the lightweight client-local map marker stream. */
public final class TradeMapNavigationMarkSync {
    /** Applies an explicit name/sharing change and refreshes every affected client. */
    public static void update(ServerLevel level, NavigationMarkBlockEntity beacon) {
        if (beacon.navigationName().isBlank()) {
            remove(level, beacon.getBlockPos());
            return;
        }
        TradeMapSharedMarkerSavedData.NavigationMarker marker = marker(level, beacon);
        TradeMapSharedMarkerSavedData.get(level.getServer()).upsertNavigation(marker);
        syncVisibility(level, marker);
    }

    /** Restores a loaded beacon in the global index without emitting unchanged updates. */
    public static void register(ServerLevel level, NavigationMarkBlockEntity beacon) {
        if (beacon == null || beacon.navigationName().isBlank()) return;
        TradeMapSharedMarkerSavedData.NavigationMarker marker = marker(level, beacon);
        if (TradeMapSharedMarkerSavedData.get(level.getServer())
            .upsertNavigation(marker)) {
            syncVisibility(level, marker);
        }
    }

    private static void syncVisibility(
        ServerLevel level, TradeMapSharedMarkerSavedData.NavigationMarker marker) {
        for (var player : level.players()) {
            TradeMapNavigationMarkersPacket packet = marker.visibleTo(player.getUUID())
                ? new TradeMapNavigationMarkersPacket(
                    List.of(TradeMapSharedMarkerSync.navigationEntry(marker)), List.of())
                : new TradeMapNavigationMarkersPacket(
                    List.of(), List.of(marker.markerId()));
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    public static void remove(ServerLevel level, BlockPos localPos) {
        String markerId = markerId(level.dimension().location(), localPos);
        TradeMapSharedMarkerSavedData.get(level.getServer())
            .removeNavigation(markerId);
        TradeMapNavigationMarkersPacket packet = new TradeMapNavigationMarkersPacket(
            List.of(), List.of(markerId));
        for (var player : level.players()) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    public static String markerId(ResourceLocation dimension, BlockPos localPos) {
        return dimension + "|" + localPos.getX() + "|" + localPos.getY()
            + "|" + localPos.getZ();
    }

    private static TradeMapSharedMarkerSavedData.NavigationMarker marker(
        ServerLevel level, NavigationMarkBlockEntity beacon) {
        Vec3 worldPosition = TradeMapTableWorldPosition.project(level,
            Vec3.atCenterOf(beacon.getBlockPos()));
        return new TradeMapSharedMarkerSavedData.NavigationMarker(
            markerId(level.dimension().location(), beacon.getBlockPos()),
            level.dimension().location(), beacon.navigationName(),
            BlockPos.containing(worldPosition), beacon.navigationOwner(),
            beacon.sharedNavigation());
    }

    private TradeMapNavigationMarkSync() {
    }
}
