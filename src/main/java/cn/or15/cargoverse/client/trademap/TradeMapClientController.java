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

    void receiveTradePointMarkers(List<TradeMapTradePointMarkersPacket.Entry> entries) {
        ClientLevel level = this.minecraft.level;
        if (level == null || entries == null || entries.isEmpty()) return;
        if (!ensureSession(level)) return;
        var dimension = level.dimension().location();
        this.tradePointMarkers.putAll(entries.stream()
            .filter(entry -> dimension.equals(entry.dimension())).toList());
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

    void updateTradePointTerminalData(BlockPos terminalPos, int level,
                                      List<String> consumedCargoTypes,
                                      List<String> outputCargoTypes) {
        if (this.tradePointMarkers != null) {
            this.tradePointMarkers.updateTerminalData(terminalPos, level,
                consumedCargoTypes, outputCargoTypes);
        }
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
        if (this.minecraft.screen instanceof TradeMapScreen) return;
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
        if (this.store != null) this.store.flushAll();
        if (this.structureMarkers != null) this.structureMarkers.flush();
        if (this.tradePointMarkers != null) this.tradePointMarkers.flush();
        if (this.navigationMarkers != null) this.navigationMarkers.flush();
        this.textureCache.close();
        this.store = null;
        this.structureMarkers = null;
        this.tradePointMarkers = null;
        this.navigationMarkers = null;
        this.sessionKey = "";
        this.samplingScheduler.reset();
        this.saveTicker = 0;
    }
}
