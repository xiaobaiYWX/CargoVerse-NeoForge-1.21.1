package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/** Persistent semantic tile. Four world blocks are represented by one sample. */
public final class TradeMapTile {
    public static final int SAMPLE_BLOCKS = 4;
    public static final int SIZE = 64;
    public static final int WORLD_BLOCKS = SIZE * SAMPLE_BLOCKS;
    private static final int SAMPLE_COUNT = SIZE * SIZE;

    private final int tileX;
    private final int tileZ;
    private final byte[] regions = new byte[SAMPLE_COUNT];
    private final int[] surfaceHeights = new int[SAMPLE_COUNT];
    private final int[] climates = new int[SAMPLE_COUNT];
    private final byte[] precipitations = new byte[SAMPLE_COUNT];
    private boolean dirty;
    private int revision;

    public TradeMapTile(int tileX, int tileZ) {
        this.tileX = tileX;
        this.tileZ = tileZ;
        Arrays.fill(this.surfaceHeights, TradeMapSample.NO_SURFACE);
    }

    public int tileX() { return this.tileX; }
    public int tileZ() { return this.tileZ; }
    public boolean dirty() { return this.dirty; }
    public int revision() { return this.revision; }

    public TradeMapSample get(int localX, int localZ) {
        int index = index(localX, localZ);
        return new TradeMapSample(
            TradeMapFillRegion.fromPersistentId(Byte.toUnsignedInt(this.regions[index])),
            this.surfaceHeights[index], TradeMapClimate.temperature(this.climates[index]),
            TradeMapClimate.downfall(this.climates[index]),
            TradeMapPrecipitation.fromPersistentId(
                Byte.toUnsignedInt(this.precipitations[index])));
    }

    void copyRenderRow(int localX, int localZ, int length, byte[] targetRegions,
                       int[] targetHeights, int[] targetClimates,
                       byte[] targetPrecipitations, int targetOffset) {
        if (length < 0 || localX < 0 || localX + length > SIZE
            || localZ < 0 || localZ >= SIZE) {
            throw new IndexOutOfBoundsException(localX + "," + localZ + "+" + length);
        }
        int sourceOffset = localZ * SIZE + localX;
        System.arraycopy(this.regions, sourceOffset, targetRegions, targetOffset, length);
        System.arraycopy(this.surfaceHeights, sourceOffset, targetHeights, targetOffset, length);
        System.arraycopy(this.climates, sourceOffset, targetClimates, targetOffset, length);
        System.arraycopy(this.precipitations, sourceOffset, targetPrecipitations,
            targetOffset, length);
    }

    public void set(int localX, int localZ, TradeMapSample sample) {
        int index = index(localX, localZ);
        byte region = (byte) sample.region().persistentId();
        int climate = TradeMapClimate.pack(sample.temperature(), sample.downfall());
        byte precipitation = (byte) sample.precipitation().persistentId();
        if (this.regions[index] == region
            && this.surfaceHeights[index] == sample.surfaceY()
            && this.climates[index] == climate
            && this.precipitations[index] == precipitation) return;
        this.regions[index] = region;
        this.surfaceHeights[index] = sample.surfaceY();
        this.climates[index] = climate;
        this.precipitations[index] = precipitation;
        this.dirty = true;
        this.revision++;
    }

    public void write(DataOutput output) throws IOException {
        output.writeInt(this.tileX);
        output.writeInt(this.tileZ);
        output.writeInt(SAMPLE_COUNT);
        output.write(this.regions);
        for (int height : this.surfaceHeights) output.writeInt(height);
        for (int climate : this.climates) output.writeInt(climate);
        output.write(this.precipitations);
    }

    void markClean() { this.dirty = false; }

    public static TradeMapTile read(DataInput input) throws IOException {
        TradeMapTile tile = new TradeMapTile(input.readInt(), input.readInt());
        int count = input.readInt();
        if (count != SAMPLE_COUNT) {
            throw new IOException("Unsupported trade-map tile size: " + count);
        }
        input.readFully(tile.regions);
        for (int i = 0; i < SAMPLE_COUNT; i++) tile.surfaceHeights[i] = input.readInt();
        for (int i = 0; i < SAMPLE_COUNT; i++) tile.climates[i] = input.readInt();
        input.readFully(tile.precipitations);
        return tile;
    }

    private static int index(int localX, int localZ) {
        if (localX < 0 || localX >= SIZE || localZ < 0 || localZ >= SIZE) {
            throw new IndexOutOfBoundsException(localX + "," + localZ);
        }
        return localZ * SIZE + localX;
    }
}
