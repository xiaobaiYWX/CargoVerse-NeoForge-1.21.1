package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.navigation.PlayerNavigationWaypoint;
import cn.or15.cargoverse.network.PlayerNavigationPacket;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapWorldIdentity;
import cn.or15.cargoverse.client.screen.PlayerShippingProfileScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Path;
import java.util.List;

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
    private ResourceKey<Level> sessionDimension;
    private String worldIdentity = "";
    private int saveTicker;
    private final TradeMapNavigationSession navigation = new TradeMapNavigationSession();

    TradeMapClientController(Minecraft minecraft) {
        this.minecraft = minecraft;
        this.textureCache = new TradeMapTileTextureCache(minecraft);
        this.samplingScheduler = new TradeMapSamplingScheduler(minecraft);
    }

    void tick() {
        ClientLevel level = this.minecraft.level;
        if (level == null || this.minecraft.player == null) {
            if (this.store != null) closeSession();
            return;
        }
        if (!ensureSession(level)) return;
        if (level.getGameTime() % 20 == 0) refreshNavigation(level.dimension().location());
        this.samplingScheduler.tick(level, this.store);
        updateBackgroundTextures();
        if (++this.saveTicker >= 100) {
            this.saveTicker = 0;
            this.store.flushOne();
            this.structureMarkers.flush();
            this.tradePointMarkers.flush();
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
        };
    }

    void navigateTo(TradeMapSelectableMarker marker) {
        // Only current-session, known markers can become destinations.
        if (minecraft.getConnection() == null) return;
        var knownMarker = marker(marker.reference());
        if (knownMarker == null) return;
        var dimension = minecraft.level.dimension().location();
        PacketDistributor.sendToServer(new PlayerNavigationPacket(dimension, navigation.select(knownMarker, dimension)));
    }

    void clearNavigation() {
        if (minecraft.getConnection() == null || navigationReference() == null) return;
        navigation.set(null);
        PacketDistributor.sendToServer(new PlayerNavigationPacket(minecraft.level.dimension().location(), null));
    }

    void receiveNavigation(PlayerNavigationWaypoint waypoint) {
        navigation.set(waypoint);
    }

    private void refreshNavigation(ResourceLocation dimension) {
        if (minecraft.getConnection() == null) return;
        var updated = navigation.refresh(dimension, marker(navigation.reference(dimension)));
        if (updated != null) PacketDistributor.sendToServer(new PlayerNavigationPacket(dimension, updated));
    }

    TradeMapNavigationDestination navigationDestination() {
        if (minecraft.level == null || minecraft.player == null) return null;
        return navigation.resolve(minecraft.level.dimension().location(), this::marker);
    }

    TradeMapSelectableMarker.Reference navigationReference() {
        if (minecraft.level == null || minecraft.player == null) return null;
        return navigation.reference(minecraft.level.dimension().location());
    }

    TradeMapVisibleMarkers markersInside(double minX, double minZ,
                                         double maxX, double maxZ) {
        if (this.structureMarkers == null || this.tradePointMarkers == null) return TradeMapVisibleMarkers.EMPTY;
        return new TradeMapVisibleMarkers(
            this.structureMarkers.markersInside(minX, minZ, maxX, maxZ),
            this.tradePointMarkers.markersInside(minX, minZ, maxX, maxZ));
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
    }

    void onChunkLoaded(ClientLevel level, ChunkPos position) {
        this.samplingScheduler.onChunkLoaded(level, position);
    }

    void onChunkUnloaded(ClientLevel level, ChunkPos position) {
        this.samplingScheduler.onChunkUnloaded(level, position);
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
        if (this.minecraft.screen instanceof PlayerShippingProfileScreen profile
            && profile.isTradeMapExpanded()) return;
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
        navigation.set(null);
        TradeMapPlayerSkinResolver.clear();
        this.worldIdentity = "";
    }

    private boolean ensureSession(ClientLevel level) {
        if (this.worldIdentity.isBlank()) return false;
        if (level.dimension().equals(this.sessionDimension) && this.store != null) return true;
        closeSession();
        String nextKey = TradeMapWorldKey.world(this.worldIdentity) + "/"
            + TradeMapWorldKey.dimension(level);
        Path directory = this.minecraft.gameDirectory.toPath()
            .resolve("cargoverse").resolve("trade_map").resolve(nextKey);
        this.store = new TradeMapStore(directory,
            TradeMapPlacementSeed.fromKey(nextKey));
        this.structureMarkers = new TradeMapStructureMarkerStore(directory);
        this.tradePointMarkers = new TradeMapTradePointMarkerStore(directory);
        this.sessionDimension = level.dimension();
        return true;
    }

    private void closeSession() {
        if (this.store != null) this.store.flushAll();
        if (this.structureMarkers != null) this.structureMarkers.flush();
        if (this.tradePointMarkers != null) this.tradePointMarkers.flush();
        this.textureCache.reset();
        this.store = null;
        this.structureMarkers = null;
        this.tradePointMarkers = null;
        this.sessionDimension = null;
        this.samplingScheduler.reset();
        this.saveTicker = 0;
    }
}
