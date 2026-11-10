package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapWorldIdentity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Coordinates one client map session, marker stores and its sampling scheduler. */
final class TradeMapClientController {
    private static final int[][] BACKGROUND_RENDER_TARGETS = {
        {0, 0, 0}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0},
        {-1, -1, 0}, {1, -1, 0}, {-1, 1, 0}, {1, 1, 0},
        {0, 0, 1}, {0, 0, 2}
    };

    private final Minecraft minecraft;
    private final TradeMapTileTextureCache textureCache;
    private final TradeMapSamplingScheduler samplingScheduler;
    private TradeMapStore store;
    private TradeMapStructureMarkerStore structureMarkers;
    private TradeMapTradePointMarkerStore tradePointMarkers;
    private TradeMapNavigationMarkerStore navigationMarkers;
    private String sessionKey = "";
    private String worldIdentity = "";
    private int saveTicker;
    private final TradeMapNavigationSession navigation = new TradeMapNavigationSession();
    private final TradeMapPotentialRouteCache routeCache = new TradeMapPotentialRouteCache();
    private cn.or15.cargoverse.navigation.NavigationTarget sentNavigationTarget;

    TradeMapClientController(Minecraft minecraft) {
        this.minecraft = minecraft;
        this.textureCache = new TradeMapTileTextureCache(minecraft);
        this.samplingScheduler = new TradeMapSamplingScheduler(minecraft);
    }

    void tick() {
        ClientLevel level = this.minecraft.level;
        if (level == null || this.minecraft.player == null) {
            if (this.store != null) closeSession();
            this.worldIdentity = "";
            return;
        }
        if (!ensureSession(level)) return;
        if (level.getGameTime() % 20 == 0) syncNavigationTarget();
        this.samplingScheduler.tick(level, this.store);
        updateBackgroundTextures();
        if (++this.saveTicker >= 100) {
            this.saveTicker = 0;
            this.store.flushOne();
            this.structureMarkers.flush();
            this.tradePointMarkers.flush();
            this.navigationMarkers.flush();
        }
    }

    TradeMapStore store() {
        ClientLevel level = this.minecraft.level;
        if (level == null) return null;
        if (!ensureSession(level)) return null;
        return this.store;
    }

    TradeMapTileTextureCache textureCache() {
        return this.textureCache;
    }

    TradeMapSelectableMarker marker(TradeMapSelectableMarker.Reference reference) {
        if (reference == null || store() == null) return null;
        return switch (reference.kind()) {
            case TRADE_POINT -> this.tradePointMarkers.find(reference.instanceId());
            case STRUCTURE -> this.structureMarkers.find(reference.instanceId());
            case NAVIGATION -> this.navigationMarkers.find(reference.instanceId());
        };
    }

    void navigateTo(TradeMapSelectableMarker marker) {
        // Only current-session, known markers can become destinations.
        if (this.minecraft.player == null || marker(marker.reference()) == null) return;
        this.navigation.select(marker, this.minecraft.player.getUUID());
        syncNavigationTarget();
    }

    void clearNavigation() {
        if (store() == null || minecraft.player == null) return;
        navigation.clear();
        syncNavigationTarget();
    }

    private void syncNavigationTarget() {
        if (this.minecraft.player == null || this.minecraft.level == null
            || this.minecraft.getConnection() == null) return;
        var destination = this.navigation.resolve(this.minecraft.player.getUUID(), this::marker);
        var target = destination == null ? null : new cn.or15.cargoverse.navigation.NavigationTarget(
            this.minecraft.level.dimension().location(), destination.position(), destination.name().getString());
        if (java.util.Objects.equals(target, sentNavigationTarget)) return;
        sentNavigationTarget = target;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
            new cn.or15.cargoverse.network.SetNavigationTargetPacket(
                this.minecraft.level.dimension().location(), target == null ? null : target.position(),
                target == null ? "" : target.name()));
    }

    TradeMapNavigationDestination navigationDestination() {
        // Establish the world/dimension first; a session change clears old targets.
        if (store() == null || this.minecraft.player == null) return null;
        return this.navigation.resolve(this.minecraft.player.getUUID(), this::marker);
    }

    TradeMapSelectableMarker.Reference navigationReference() {
        if (store() == null || minecraft.player == null) return null;
        return navigation.reference(minecraft.player.getUUID(), this::marker);
    }

    TradeMapSelectableMarker.Reference knownDestinationReference(
        cn.or15.cargoverse.navigation.NavigationTarget target) {
        if (store() == null || !minecraft.level.dimension().location().equals(target.dimension())) return null;
        // One catalogue scan per editor target change, including hidden-but-known beacon records.
        for (var markers : List.of(tradePointMarkers.markers(), structureMarkers.markers(), navigationMarkers.markers())) {
            for (var marker : markers) {
                if (marker.position().equals(target.position())
                    && cn.or15.cargoverse.trademap.TradeMapMarkerNames.normalizeName(
                        marker.mapName().getString()).equals(target.name())) return marker.reference();
            }
        }
        return null;
    }

    List<TradeMapPotentialRoutes.Route> potentialRoutes(
        Map<String, Long> cargoUnits, net.minecraft.world.phys.Vec3 origin) {
        if (store() == null || this.tradePointMarkers == null) return List.of();
        return this.routeCache.get(cargoUnits, this.minecraft.level.getGameTime(),
            origin, this.tradePointMarkers.markers());
    }

    TradeMapVisibleMarkers markersInside(double minX, double minZ,
                                         double maxX, double maxZ) {
        if (this.structureMarkers == null || this.tradePointMarkers == null
            || this.navigationMarkers == null) return TradeMapVisibleMarkers.EMPTY;
        return new TradeMapVisibleMarkers(
            this.structureMarkers.markersInside(minX, minZ, maxX, maxZ),
            this.tradePointMarkers.markersInside(minX, minZ, maxX, maxZ),
            this.navigationMarkers.markersInside(minX, minZ, maxX, maxZ));
    }

    void receiveStructureMarkers(List<TradeMapStructureMarkersPacket.Entry> entries) {
        ClientLevel level = this.minecraft.level;
        if (level == null || entries == null || entries.isEmpty()) return;
        if (!ensureSession(level)) return;
        var dimension = level.dimension().location();
        this.structureMarkers.putAll(entries.stream()
            .filter(entry -> dimension.equals(entry.dimension())).toList());
    }

    void receiveTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullPlayerSnapshot) {
        ClientLevel level = this.minecraft.level;
        if (level == null) return;
        if (!ensureSession(level)) return;
        var dimension = level.dimension().location();
        List<TradeMapTradePointMarkersPacket.Entry> localEntries =
            entries == null ? List.of() : entries.stream()
                .filter(entry -> dimension.equals(entry.dimension())).toList();
        this.tradePointMarkers.apply(localEntries, removedMarkerIds, fullPlayerSnapshot);
        this.routeCache.invalidate();
    }

    void receiveNavigationMarkers(List<TradeMapNavigationMarkersPacket.Entry> entries,
                                  List<String> removedMarkerIds,
                                  boolean fullSnapshot) {
        ClientLevel level = this.minecraft.level;
        if (level == null) return;
        if (!ensureSession(level)) return;
        var dimension = level.dimension().location();
        List<TradeMapNavigationMarkersPacket.Entry> localEntries = entries == null
            ? List.of() : entries.stream()
                .filter(entry -> dimension.equals(entry.dimension())).toList();
        this.navigationMarkers.apply(localEntries, removedMarkerIds, fullSnapshot);
    }

    void onChunkLoaded(ClientLevel level, ChunkPos position) {
        this.samplingScheduler.onChunkLoaded(level, position);
    }

    void onBlockUpdated(ClientLevel level, BlockPos position) {
        this.samplingScheduler.onBlockUpdated(level, position);
    }

    void receiveWorldIdentity(String fingerprint) {
        String nextIdentity = TradeMapWorldIdentity.sanitize(fingerprint);
        if (nextIdentity.isBlank() || nextIdentity.equals(this.worldIdentity)) return;
        closeSession();
        this.worldIdentity = nextIdentity;
    }

    private void updateBackgroundTextures() {
        if (this.minecraft.screen instanceof TradeMapViewHost host
            && host.isTradeMapExpanded()) return;
        int centerTileX = Math.floorDiv((int) Math.floor(this.minecraft.player.getX()),
            TradeMapTile.WORLD_BLOCKS);
        int centerTileZ = Math.floorDiv((int) Math.floor(this.minecraft.player.getZ()),
            TradeMapTile.WORLD_BLOCKS);
        this.textureCache.focus(centerTileX, centerTileZ);
        this.textureCache.beginFrame();
        for (int index = 0; index < BACKGROUND_RENDER_TARGETS.length; index++) {
            int[] target = BACKGROUND_RENDER_TARGETS[index];
            this.textureCache.texture(this.store, centerTileX + target[0],
                centerTileZ + target[1], target[2], 100 + index);
        }
    }

    void disconnect() {
        closeSession();
        TradeMapPlayerSkinResolver.clear();
        this.worldIdentity = "";
    }

    private boolean ensureSession(ClientLevel level) {
        if (this.worldIdentity.isBlank()) return false;
        String nextKey = TradeMapWorldKey.world(this.worldIdentity) + "/"
            + TradeMapWorldKey.dimension(level);
        if (nextKey.equals(this.sessionKey) && this.store != null) return true;
        closeSession();
        Path directory = this.minecraft.gameDirectory.toPath()
            .resolve("cargoverse").resolve("trade_map").resolve(nextKey);
        this.store = new TradeMapStore(directory,
            TradeMapPlacementSeed.fromKey(nextKey));
        this.structureMarkers = new TradeMapStructureMarkerStore(directory);
        this.tradePointMarkers = new TradeMapTradePointMarkerStore(directory);
        this.navigationMarkers = new TradeMapNavigationMarkerStore(directory);
        this.sessionKey = nextKey;
        return true;
    }

    private void closeSession() {
        if (this.sentNavigationTarget != null && this.minecraft.getConnection() != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new cn.or15.cargoverse.network.SetNavigationTargetPacket(
                    this.sentNavigationTarget.dimension(), null));
        }
        this.navigation.clear();
        this.sentNavigationTarget = null;
        this.routeCache.invalidate();
        if (this.store != null) this.store.flushAll();
        if (this.structureMarkers != null) this.structureMarkers.flush();
        if (this.tradePointMarkers != null) this.tradePointMarkers.flush();
        if (this.navigationMarkers != null) this.navigationMarkers.flush();
        this.textureCache.reset();
        this.store = null;
        this.structureMarkers = null;
        this.tradePointMarkers = null;
        this.navigationMarkers = null;
        this.sessionKey = "";
        this.samplingScheduler.reset();
        this.saveTicker = 0;
    }
}
