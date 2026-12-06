package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Client-local tile repository. No map pixels cross the network. */
public final class TradeMapStore {
    private static final int MAGIC = 0x43564D50; // CVMP
    private static final int VERSION = 7;
    private static final String VERSION_FILE = "cache.version";
    private static final int MAX_LOADED_TILES = 512;
    private static final int MAX_KNOWN_MISSING_TILES = 2_048;

    private final Path directory;
    private final long placementSeed;
    private final int maximumLoadedTiles;
    private final int maximumKnownMissingTiles;
    private final Map<Long, TradeMapTile> loaded;
    private final Map<Long, Boolean> knownMissing;
    /** Insertion ordered, so periodic flushing never scans the complete LRU. */
    private final Map<Long, TradeMapTile> dirtyTiles = new LinkedHashMap<>();

    public TradeMapStore(Path directory) {
        this(directory, TradeMapPlacementSeed.fromKey(
            directory.toAbsolutePath().normalize().toString()));
    }

    TradeMapStore(Path directory, long placementSeed) {
        this(directory, placementSeed, MAX_LOADED_TILES,
            MAX_KNOWN_MISSING_TILES);
    }

    TradeMapStore(Path directory, long placementSeed, int maximumLoadedTiles,
                  int maximumKnownMissingTiles) {
        this.directory = directory.toAbsolutePath().normalize();
        this.placementSeed = placementSeed;
        this.maximumLoadedTiles = Math.max(1, maximumLoadedTiles);
        this.maximumKnownMissingTiles = Math.max(1, maximumKnownMissingTiles);
        this.loaded = new LinkedHashMap<>(64, 0.75F, true);
        this.knownMissing = new LinkedHashMap<>(64, 0.75F, true);
        initializeCacheDirectory();
    }

    public TradeMapSample sample(int sampleX, int sampleZ) {
        int tileX = Math.floorDiv(sampleX, TradeMapTile.SIZE);
        int tileZ = Math.floorDiv(sampleZ, TradeMapTile.SIZE);
        TradeMapTile tile = tile(tileX, tileZ, false);
        return tile == null ? TradeMapSample.UNEXPLORED : tile.get(
            Math.floorMod(sampleX, TradeMapTile.SIZE), Math.floorMod(sampleZ, TradeMapTile.SIZE));
    }

    TradeMapTile tileForRender(int tileX, int tileZ) {
        return tile(tileX, tileZ, false);
    }

    long placementSeed() {
        return this.placementSeed;
    }

    long renderNeighborhoodRevision(int tileX, int tileZ) {
        long stamp = 0xCBF29CE484222325L;
        for (int offsetZ = -1; offsetZ <= 1; offsetZ++) {
            for (int offsetX = -1; offsetX <= 1; offsetX++) {
                TradeMapTile neighbor = tileForRender(tileX + offsetX, tileZ + offsetZ);
                long revision = neighbor == null
                    ? 0L : Integer.toUnsignedLong(neighbor.revision()) + 1L;
                stamp ^= revision;
                stamp *= 0x100000001B3L;
            }
        }
        return stamp;
    }

    void copyRenderSamples(int minSampleX, int minSampleZ, int width, int height,
                           byte[] targetRegions, int[] targetHeights,
                           int[] targetClimates,
                           byte[] targetPrecipitations) {
        if (width < 0 || height < 0
            || targetRegions.length < width * height || targetHeights.length < width * height
            || targetClimates.length < width * height
            || targetPrecipitations.length < width * height) {
            throw new IllegalArgumentException("Invalid trade-map render snapshot dimensions");
        }
        byte unexplored = (byte) TradeMapFillRegion.UNEXPLORED.persistentId();
        for (int row = 0; row < height; row++) {
            int sampleZ = minSampleZ + row;
            int tileZ = Math.floorDiv(sampleZ, TradeMapTile.SIZE);
            int localZ = Math.floorMod(sampleZ, TradeMapTile.SIZE);
            int copied = 0;
            while (copied < width) {
                int sampleX = minSampleX + copied;
                int tileX = Math.floorDiv(sampleX, TradeMapTile.SIZE);
                int localX = Math.floorMod(sampleX, TradeMapTile.SIZE);
                int length = Math.min(width - copied, TradeMapTile.SIZE - localX);
                int targetOffset = row * width + copied;
                TradeMapTile tile = tileForRender(tileX, tileZ);
                if (tile == null) {
                    java.util.Arrays.fill(targetRegions, targetOffset, targetOffset + length,
                        unexplored);
                    java.util.Arrays.fill(targetHeights, targetOffset, targetOffset + length,
                        TradeMapSample.NO_SURFACE);
                    java.util.Arrays.fill(targetClimates, targetOffset,
                        targetOffset + length, 0);
                    java.util.Arrays.fill(targetPrecipitations, targetOffset,
                        targetOffset + length,
                        (byte) TradeMapPrecipitation.NONE.persistentId());
                } else {
                    tile.copyRenderRow(localX, localZ, length, targetRegions, targetHeights,
                        targetClimates, targetPrecipitations,
                        targetOffset);
                }
                copied += length;
            }
        }
    }

    public void put(int blockX, int blockZ, TradeMapSample sample) {
        int sampleX = Math.floorDiv(blockX, TradeMapTile.SAMPLE_BLOCKS);
        int sampleZ = Math.floorDiv(blockZ, TradeMapTile.SAMPLE_BLOCKS);
        int tileX = Math.floorDiv(sampleX, TradeMapTile.SIZE);
        int tileZ = Math.floorDiv(sampleZ, TradeMapTile.SIZE);
        TradeMapTile tile = tile(tileX, tileZ, true);
        tile.set(Math.floorMod(sampleX, TradeMapTile.SIZE),
            Math.floorMod(sampleZ, TradeMapTile.SIZE), sample);
        if (tile.dirty()) this.dirtyTiles.putIfAbsent(key(tileX, tileZ), tile);
    }

    public void flushOne() {
        Iterator<Map.Entry<Long, TradeMapTile>> iterator =
            this.dirtyTiles.entrySet().iterator();
        if (!iterator.hasNext()) return;
        Map.Entry<Long, TradeMapTile> entry = iterator.next();
        long key = entry.getKey();
        TradeMapTile tile = entry.getValue();
        iterator.remove();
        if (tile.dirty() && !save(tile)) this.dirtyTiles.put(key, tile);
    }

    public void flushAll() {
        int remaining = this.dirtyTiles.size();
        while (remaining-- > 0) flushOne();
    }

    private TradeMapTile tile(int tileX, int tileZ, boolean create) {
        long key = key(tileX, tileZ);
        TradeMapTile cached = this.loaded.get(key);
        if (cached != null) return cached;
        if (!create && this.knownMissing.get(key) != null) return null;
        Path file = file(tileX, tileZ);
        if (Files.isRegularFile(file)) {
            try (DataInputStream input = new DataInputStream(new GZIPInputStream(
                new BufferedInputStream(Files.newInputStream(file))))) {
                if (input.readInt() != MAGIC || input.readInt() != VERSION) {
                    throw new IOException("Unsupported trade-map file");
                }
                TradeMapTile loadedTile = TradeMapTile.read(input);
                if (loadedTile.tileX() != tileX || loadedTile.tileZ() != tileZ) {
                    throw new IOException("Trade-map tile coordinate mismatch");
                }
                this.loaded.put(key, loadedTile);
                this.knownMissing.remove(key);
                trimLoadedTiles();
                return loadedTile;
            } catch (IOException exception) {
                CargoVerseMod.LOGGER.warn("Unable to load local trade-map tile {}", file, exception);
            }
        }
        if (!create) {
            rememberMissing(key);
            return null;
        }
        TradeMapTile newTile = new TradeMapTile(tileX, tileZ);
        this.loaded.put(key, newTile);
        this.knownMissing.remove(key);
        trimLoadedTiles();
        return newTile;
    }

    private boolean save(TradeMapTile tile) {
        Path target = file(tile.tileX(), tile.tileZ());
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.createDirectories(this.directory);
            try (DataOutputStream output = new DataOutputStream(new GZIPOutputStream(
                new BufferedOutputStream(Files.newOutputStream(temporary))))) {
                output.writeInt(MAGIC);
                output.writeInt(VERSION);
                tile.write(output);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            tile.markClean();
            this.dirtyTiles.remove(key(tile.tileX(), tile.tileZ()));
            return true;
        } catch (IOException exception) {
            CargoVerseMod.LOGGER.warn("Unable to save local trade-map tile {}", target, exception);
            return false;
        }
    }

    private void trimLoadedTiles() {
        Iterator<Map.Entry<Long, TradeMapTile>> iterator =
            this.loaded.entrySet().iterator();
        while (this.loaded.size() > this.maximumLoadedTiles && iterator.hasNext()) {
            Map.Entry<Long, TradeMapTile> eldest = iterator.next();
            TradeMapTile tile = eldest.getValue();
            if (tile.dirty() && !save(tile)) return;
            iterator.remove();
            this.dirtyTiles.remove(eldest.getKey());
        }
    }

    private void rememberMissing(long key) {
        this.knownMissing.put(key, Boolean.TRUE);
        Iterator<Long> iterator = this.knownMissing.keySet().iterator();
        while (this.knownMissing.size() > this.maximumKnownMissingTiles
            && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    int loadedTileCount() {
        return this.loaded.size();
    }

    int knownMissingTileCount() {
        return this.knownMissing.size();
    }

    private Path file(int tileX, int tileZ) {
        return this.directory.resolve("t." + tileX + "." + tileZ + ".cvmap");
    }

    private void initializeCacheDirectory() {
        Path versionFile = this.directory.resolve(VERSION_FILE);
        try {
            if (Files.isDirectory(this.directory)) {
                String savedVersion = Files.isRegularFile(versionFile)
                    ? Files.readString(versionFile).trim() : "";
                if (!Integer.toString(VERSION).equals(savedVersion)) {
                    clearDirectory(this.directory);
                }
            }
            Files.createDirectories(this.directory);
            Files.writeString(versionFile, Integer.toString(VERSION));
        } catch (IOException exception) {
            CargoVerseMod.LOGGER.warn("Unable to initialize local trade-map cache {}", this.directory, exception);
        }
    }

    private static void clearDirectory(Path directory) throws IOException {
        Path normalized = directory.toAbsolutePath().normalize();
        if (!Files.isDirectory(normalized)) return;
        try (var paths = Files.walk(normalized)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }
}
