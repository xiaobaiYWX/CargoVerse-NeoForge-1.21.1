package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Asynchronous tile pipeline: snapshot on the client thread, raster on one
 * dedicated worker, then upload completed images on the render thread.
 */
final class TradeMapTileTextureCache {
    private static final int MAX_LOD = TradeMapFillMaterials.MAX_MATERIAL_LOD;
    static final int RASTER_PIXELS_PER_CELL = 4;
    static final int REGION_HALO_CELLS = (Math.max(TradeMapIslandRelief.DEPTH_PIXELS,
        TradeMapIslandRelief.DEPTH_PIXELS + TradeMapHeightShadow.MAX_OFFSET_PIXELS)
        + RASTER_PIXELS_PER_CELL - 1)
        / RASTER_PIXELS_PER_CELL;
    private static final int MAX_SNAPSHOT_SUBMISSIONS_PER_PASS = 32;
    private static final long SNAPSHOT_SUBMISSION_BUDGET_NANOS = 2_000_000L;
    private static final int MAX_UPLOADS_PER_PASS = 8;
    private static final long UPLOAD_BUDGET_NANOS = 2_000_000L;
    private static final int MAX_PENDING_RASTERS = 256;
    private static final int VIEW_JUMP_TILES = 4;
    private static final int FOCUSED_QUEUE_RADIUS_TILES = 3;
    private static final long REVISION_CHECK_INTERVAL_NANOS = 250_000_000L;
    private static final int MAX_CACHE_ENTRIES = 2_048;
    private static final long MAX_CACHED_RASTER_PIXELS = 16L * 1024L * 1024L;

    private final Minecraft minecraft;
    private final Map<Key, Entry> entries = new LinkedHashMap<>(64, 0.75F, true);
    private final Map<Integer, TextureRef> unexplored = new HashMap<>();
    private final Map<Key, PendingRaster> pending = new HashMap<>();
    private final Set<ResourceLocation> registered = new HashSet<>();
    private final TradeMapRasterMailbox<CompletedRaster> completed =
        new TradeMapRasterMailbox<>(result -> closeImage(result.image));
    private final ThreadPoolExecutor rasterExecutor;
    private int remainingSnapshotSubmissions;
    private long snapshotSubmissionDeadlineNanos;
    private long cachedRasterPixels;
    private long jobSequence;
    private long visualRevision = Long.MIN_VALUE;
    private int focusedTileX = Integer.MIN_VALUE;
    private int focusedTileZ = Integer.MIN_VALUE;

    TradeMapTileTextureCache(Minecraft minecraft) {
        this.minecraft = minecraft;
        this.rasterExecutor = new ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS,
            new PriorityBlockingQueue<>(), runnable -> {
                Thread thread = new Thread(runnable, "CargoVerse trade-map rasterizer");
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            });
        this.rasterExecutor.allowCoreThreadTimeOut(true);
    }

    static int lodForScale(double scale) {
        double pixels = TradeMapTile.SAMPLE_BLOCKS * scale;
        int lod = 0;
        while (lod < MAX_LOD && pixels * (1 << lod) < 1.5D) lod++;
        return lod;
    }

    /** Starts one client/render-thread scheduling pass and uploads finished worker results. */
    void beginFrame() {
        drainCompletedUploads();
        this.remainingSnapshotSubmissions = MAX_SNAPSHOT_SUBMISSIONS_PER_PASS;
        this.snapshotSubmissionDeadlineNanos = System.nanoTime()
            + SNAPSHOT_SUBMISSION_BUDGET_NANOS;
    }

    /** Discards obsolete queued work when the requested map view jumps to another area. */
    void focus(int tileX, int tileZ) {
        if (this.focusedTileX != Integer.MIN_VALUE
            && Math.max(Math.abs((long) tileX - this.focusedTileX),
                Math.abs((long) tileZ - this.focusedTileZ)) >= VIEW_JUMP_TILES) {
            discardWorkOutside(tileX, tileZ, FOCUSED_QUEUE_RADIUS_TILES);
        }
        this.focusedTileX = tileX;
        this.focusedTileZ = tileZ;
    }

    private void discardWorkOutside(int centerTileX, int centerTileZ, int radius) {
        this.rasterExecutor.getQueue().removeIf(runnable -> runnable instanceof RasterJob job
            && !insideFocus(job.key, centerTileX, centerTileZ, radius));
        this.pending.entrySet().removeIf(entry ->
            !insideFocus(entry.getKey(), centerTileX, centerTileZ, radius));
    }

    private static boolean insideFocus(Key key, int centerTileX, int centerTileZ, int radius) {
        return Math.abs((long) key.tileX - centerTileX) <= radius
            && Math.abs((long) key.tileZ - centerTileZ) <= radius;
    }

    TextureRef texture(TradeMapStore store, int tileX, int tileZ, int lod) {
        return texture(store, tileX, tileZ, lod, 0);
    }

    TextureRef texture(TradeMapStore store, int tileX, int tileZ, int lod, int priority) {
        int safeLod = Math.max(0, Math.min(MAX_LOD, lod));
        TradeMapFillMaterials.Snapshot fillMaterials = TradeMapFillMaterials.snapshot();
        TradeMapClimateTextures.Snapshot climateTextures =
            TradeMapClimateTextures.snapshot();
        ensureVisualRevision(fillMaterials, climateTextures);
        Key key = new Key(tileX, tileZ, safeLod);
        long now = System.nanoTime();
        Entry cached = this.entries.get(key);
        if (cached != null && now < cached.nextRevisionCheckNanos) return cached.texture;
        if (this.pending.containsKey(key)) return fallback(cached, safeLod, fillMaterials);
        if (!canSubmitSnapshot(now)) return fallback(cached, safeLod, fillMaterials);

        this.remainingSnapshotSubmissions--;
        TradeMapTile tile = store.tileForRender(tileX, tileZ);
        if (tile == null) {
            TextureRef placeholder = unexplored(safeLod, fillMaterials);
            putEntry(key, new Entry(0L, placeholder, null,
                now + REVISION_CHECK_INTERVAL_NANOS, true));
            return placeholder;
        }

        long revisionStamp = store.renderNeighborhoodRevision(tileX, tileZ)
            ^ Long.rotateLeft(fillMaterials.revision(), 33)
            ^ Long.rotateLeft(climateTextures.revision(), 47);
        if (cached != null && !cached.placeholder && cached.revisionStamp == revisionStamp) {
            cached.nextRevisionCheckNanos = now + REVISION_CHECK_INTERVAL_NANOS;
            return cached.texture;
        }

        TradeMapRasterSnapshot snapshot = TradeMapRasterSnapshot.capture(store,
            tileX, tileZ, safeLod, revisionStamp, fillMaterials, climateTextures);
        long sequence = this.jobSequence++;
        this.pending.put(key, new PendingRaster(sequence, revisionStamp));
        this.rasterExecutor.execute(new RasterJob(key, snapshot, this.completed.generation(),
            Math.max(0, priority), sequence));
        return fallback(cached, safeLod, fillMaterials);
    }

    private boolean canSubmitSnapshot(long now) {
        return this.remainingSnapshotSubmissions > 0
            && this.pending.size() < MAX_PENDING_RASTERS
            && now <= this.snapshotSubmissionDeadlineNanos;
    }

    private TextureRef fallback(Entry cached, int lod,
                                TradeMapFillMaterials.Snapshot fillMaterials) {
        return cached == null
            ? unexplored(lod, fillMaterials)
            : cached.texture;
    }

    private TextureRef unexplored(int lod, TradeMapFillMaterials.Snapshot fillMaterials) {
        return this.unexplored.computeIfAbsent(lod,
            ignored -> createUnexplored(lod, fillMaterials));
    }

    private void ensureVisualRevision(TradeMapFillMaterials.Snapshot fillMaterials,
                                      TradeMapClimateTextures.Snapshot climateTextures) {
        long revision = fillMaterials.revision()
            ^ Long.rotateLeft(climateTextures.revision(), 32);
        if (this.visualRevision == revision) return;
        this.completed.reset();
        this.rasterExecutor.getQueue().clear();
        this.pending.clear();
        for (ResourceLocation location : this.registered) {
            this.minecraft.getTextureManager().release(location);
        }
        this.registered.clear();
        this.entries.clear();
        this.unexplored.clear();
        this.cachedRasterPixels = 0L;
        this.visualRevision = revision;
    }

    private void drainCompletedUploads() {
        long deadline = System.nanoTime() + UPLOAD_BUDGET_NANOS;
        int uploaded = 0;
        while (uploaded < MAX_UPLOADS_PER_PASS && System.nanoTime() <= deadline) {
            CompletedRaster result = this.completed.poll();
            if (result == null) break;
            PendingRaster expected = this.pending.get(result.key);
            if (!this.completed.isCurrent(result.sessionGeneration) || expected == null
                || expected.sequence != result.sequence) {
                closeImage(result.image);
                continue;
            }
            this.pending.remove(result.key);
            if (result.image == null) continue;
            upload(result);
            uploaded++;
        }
    }

    private void upload(CompletedRaster result) {
        Entry current = this.entries.get(result.key);
        int size = result.image.getWidth();
        if (current != null && !current.placeholder && current.dynamicTexture != null
            && current.texture.pixelSize == size) {
            current.dynamicTexture.setPixels(result.image);
            current.dynamicTexture.upload();
            current.revisionStamp = result.revisionStamp;
            current.nextRevisionCheckNanos = 0L;
            return;
        }

        if (current != null && !current.placeholder) {
            this.minecraft.getTextureManager().release(current.texture.location);
            this.registered.remove(current.texture.location);
        }
        ResourceLocation location = result.key.location();
        DynamicTexture dynamicTexture = register(location, result.image);
        putEntry(result.key, new Entry(result.revisionStamp,
            new TextureRef(location, size), dynamicTexture, 0L, false));
    }

    private void putEntry(Key key, Entry entry) {
        Entry replaced = this.entries.put(key, entry);
        if (replaced != null && !replaced.placeholder) {
            this.cachedRasterPixels -= rasterPixels(replaced.texture);
        }
        if (!entry.placeholder) this.cachedRasterPixels += rasterPixels(entry.texture);
        trimToBudget();
    }

    private void trimToBudget() {
        Iterator<Map.Entry<Key, Entry>> iterator = this.entries.entrySet().iterator();
        while ((this.entries.size() > MAX_CACHE_ENTRIES
            || this.cachedRasterPixels > MAX_CACHED_RASTER_PIXELS) && iterator.hasNext()) {
            Entry entry = iterator.next().getValue();
            iterator.remove();
            if (entry.placeholder) continue;
            this.cachedRasterPixels -= rasterPixels(entry.texture);
            this.minecraft.getTextureManager().release(entry.texture.location);
            this.registered.remove(entry.texture.location);
        }
    }

    private static long rasterPixels(TextureRef texture) {
        return (long) texture.pixelSize * texture.pixelSize;
    }

    private TextureRef createUnexplored(int lod,
                                        TradeMapFillMaterials.Snapshot fillMaterials) {
        int size = (TradeMapTile.SIZE >> lod) * RASTER_PIXELS_PER_CELL;
        int factor = 1 << lod;
        NativeImage image = new NativeImage(size, size, false);
        try {
            for (int z = 0; z < size; z++) {
                for (int x = 0; x < size; x++) {
                    image.setPixelRGBA(x, z, FastColor.ABGR32.fromArgb32(
                        fillMaterials.sampleArgb(TradeMapFillRegion.UNEXPLORED,
                            x * factor, z * factor, lod)));
                }
            }
        } catch (RuntimeException | Error failure) {
            image.close();
            throw failure;
        }
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "dynamic/trade_map/unexplored_" + lod);
        register(location, image);
        return new TextureRef(location, size);
    }

    private DynamicTexture register(ResourceLocation location, NativeImage image) {
        DynamicTexture texture = null;
        try {
            texture = new DynamicTexture(image);
            texture.setFilter(false, false);
            this.minecraft.getTextureManager().register(location, texture);
            this.registered.add(location);
            return texture;
        } catch (RuntimeException | Error failure) {
            if (texture != null) texture.close();
            else image.close();
            throw failure;
        }
    }

    /** Drops a session; late results dispose themselves even if no more client frames run. */
    void reset() {
        this.completed.reset();
        this.rasterExecutor.getQueue().clear();
        this.pending.clear();
        for (ResourceLocation location : this.registered) {
            this.minecraft.getTextureManager().release(location);
        }
        this.registered.clear();
        this.entries.clear();
        this.unexplored.clear();
        this.visualRevision = Long.MIN_VALUE;
        this.cachedRasterPixels = 0L;
        this.remainingSnapshotSubmissions = 0;
        this.focusedTileX = Integer.MIN_VALUE;
        this.focusedTileZ = Integer.MIN_VALUE;
    }

    private static void closeImage(NativeImage image) {
        if (image != null) image.close();
    }

    record TextureRef(ResourceLocation location, int pixelSize) {}

    private static final class Entry {
        private long revisionStamp;
        private final TextureRef texture;
        private final DynamicTexture dynamicTexture;
        private final boolean placeholder;
        private long nextRevisionCheckNanos;

        private Entry(long revisionStamp, TextureRef texture, DynamicTexture dynamicTexture,
                      long nextRevisionCheckNanos, boolean placeholder) {
            this.revisionStamp = revisionStamp;
            this.texture = texture;
            this.dynamicTexture = dynamicTexture;
            this.nextRevisionCheckNanos = nextRevisionCheckNanos;
            this.placeholder = placeholder;
        }
    }

    private record PendingRaster(long sequence, long revisionStamp) {}

    private record CompletedRaster(Key key, long revisionStamp, long sessionGeneration,
                                   long sequence, NativeImage image) {}

    private final class RasterJob implements Runnable, Comparable<RasterJob> {
        private final Key key;
        private final TradeMapRasterSnapshot snapshot;
        private final long sessionGeneration;
        private final int priority;
        private final long sequence;

        private RasterJob(Key key, TradeMapRasterSnapshot snapshot, long sessionGeneration,
                          int priority, long sequence) {
            this.key = key;
            this.snapshot = snapshot;
            this.sessionGeneration = sessionGeneration;
            this.priority = priority;
            this.sequence = sequence;
        }

        @Override
        public void run() {
            if (!completed.isCurrent(this.sessionGeneration)) return;
            NativeImage image = null;
            try {
                image = TradeMapTileRasterizer.rasterize(this.snapshot);
            } catch (RuntimeException throwable) {
                CargoVerseMod.LOGGER.warn("Unable to rasterize client trade-map tile {},{} LOD {}",
                    this.key.tileX, this.key.tileZ, this.key.lod, throwable);
            }
            completed.offer(this.sessionGeneration, new CompletedRaster(this.key, this.snapshot.revisionStamp(),
                this.sessionGeneration, this.sequence, image));
        }

        @Override
        public int compareTo(RasterJob other) {
            int priorityOrder = Integer.compare(this.priority, other.priority);
            return priorityOrder != 0 ? priorityOrder : Long.compare(this.sequence, other.sequence);
        }
    }

    private record Key(int tileX, int tileZ, int lod) {
        private ResourceLocation location() {
            return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
                "dynamic/trade_map/t_" + Integer.toUnsignedString(this.tileX, 16)
                    + "_" + Integer.toUnsignedString(this.tileZ, 16) + "_" + this.lod);
        }
    }
}
