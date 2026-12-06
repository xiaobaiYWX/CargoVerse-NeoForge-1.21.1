package cn.or15.cargoverse.client.trademap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.LinkedHashSet;

/** Bounded client terrain-sampling queue, independent of map session storage. */
final class TradeMapSamplingScheduler {
    private static final int SAMPLE_RADIUS_CHUNKS = 8;
    private static final int SIDE = SAMPLE_RADIUS_CHUNKS * 2 + 1;
    private static final int MAX_SAMPLED_CHUNKS_PER_TICK = 16;
    private static final int MAX_CHUNK_CHECKS_PER_TICK = SIDE * SIDE;
    private static final int MAX_TRACKED_CHUNKS = 8192;
    private static final long SAMPLE_TIME_BUDGET_NANOS = 2_000_000L;

    private final Minecraft minecraft;
    private final LinkedHashSet<Long> sampledChunks = new LinkedHashSet<>();
    private final LinkedHashSet<Long> chunksAwaitingSample = new LinkedHashSet<>();
    private int scanCursor;
    private int centerChunkX = Integer.MIN_VALUE;
    private int centerChunkZ = Integer.MIN_VALUE;
    private GameType lastGameMode;

    TradeMapSamplingScheduler(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    void tick(ClientLevel level, TradeMapStore store) {
        updateGameMode();
        updateCenter();
        sampleLoadedChunks(level, store);
    }

    void onChunkLoaded(ClientLevel level, ChunkPos position) {
        if (level == this.minecraft.level) {
            queue(ChunkPos.asLong(position.x, position.z));
        }
    }

    void onChunkUnloaded(ClientLevel level, ChunkPos position) {
        if (level != this.minecraft.level) return;
        long key = position.toLong();
        this.sampledChunks.remove(key);
        this.chunksAwaitingSample.remove(key);
    }

    void onBlockUpdated(ClientLevel level, BlockPos position) {
        if (level == this.minecraft.level && position != null) {
            queue(ChunkPos.asLong(position.getX() >> 4,
                position.getZ() >> 4));
        }
    }

    void reset() {
        this.sampledChunks.clear();
        this.chunksAwaitingSample.clear();
        this.scanCursor = 0;
        this.centerChunkX = Integer.MIN_VALUE;
        this.centerChunkZ = Integer.MIN_VALUE;
        this.lastGameMode = null;
    }

    private void queue(long key) {
        this.sampledChunks.remove(key);
        if (this.chunksAwaitingSample.add(key) && this.chunksAwaitingSample.size() > MAX_TRACKED_CHUNKS) {
            this.chunksAwaitingSample.removeFirst();
        }
    }

    private void sampleLoadedChunks(ClientLevel level, TradeMapStore store) {
        long deadline = System.nanoTime() + SAMPLE_TIME_BUDGET_NANOS;
        int sampled = 0;
        int checked = 0;
        ChunkPos center = this.minecraft.player.chunkPosition();
        while (!this.chunksAwaitingSample.isEmpty()
            && sampled < MAX_SAMPLED_CHUNKS_PER_TICK
            && checked < MAX_CHUNK_CHECKS_PER_TICK
            && (checked == 0 || System.nanoTime() <= deadline)) {
            long key = this.chunksAwaitingSample.removeFirst();
            checked++;
            if (sampleChunkIfReady(level, store,
                ChunkPos.getX(key), ChunkPos.getZ(key), key)) {
                sampled++;
            }
        }
        while (checked < MAX_CHUNK_CHECKS_PER_TICK
            && sampled < MAX_SAMPLED_CHUNKS_PER_TICK
            && (checked == 0 || System.nanoTime() <= deadline)) {
            int index = this.scanCursor;
            this.scanCursor = (index + 1) % (SIDE * SIDE);
            checked++;
            int offsetX = index % SIDE - SAMPLE_RADIUS_CHUNKS;
            int offsetZ = index / SIDE - SAMPLE_RADIUS_CHUNKS;
            int chunkX = center.x + offsetX;
            int chunkZ = center.z + offsetZ;
            long key = ChunkPos.asLong(chunkX, chunkZ);
            if (sampleChunkIfReady(level, store, chunkX, chunkZ, key)) {
                sampled++;
            }
        }
    }

    private boolean sampleChunkIfReady(ClientLevel level, TradeMapStore store,
                                       int chunkX, int chunkZ, long key) {
        if (this.sampledChunks.contains(key)) return false;
        LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
        if (chunk == null) return false;
        this.sampledChunks.add(key);
        if (this.sampledChunks.size() > MAX_TRACKED_CHUNKS) this.sampledChunks.removeFirst();
        TradeMapSampler.sampleChunk(level, chunk, store);
        return true;
    }

    private void updateGameMode() {
        GameType gameMode = this.minecraft.gameMode == null
            ? null : this.minecraft.gameMode.getPlayerMode();
        if (this.lastGameMode == GameType.SPECTATOR
            && gameMode != null && gameMode != GameType.SPECTATOR) {
            this.sampledChunks.clear();
            this.scanCursor = 0;
        }
        this.lastGameMode = gameMode;
    }

    private void updateCenter() {
        ChunkPos center = this.minecraft.player.chunkPosition();
        if (this.centerChunkX != Integer.MIN_VALUE
            && Math.max(Math.abs((long) center.x - this.centerChunkX),
                Math.abs((long) center.z - this.centerChunkZ)) > SIDE) {
            this.sampledChunks.clear();
            this.scanCursor = 0;
        }
        this.centerChunkX = center.x;
        this.centerChunkZ = center.z;
    }
}
