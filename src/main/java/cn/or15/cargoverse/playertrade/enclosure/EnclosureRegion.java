package cn.or15.cargoverse.playertrade.enclosure;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Immutable interior columns; the AABB is only a broad-phase entity query. */
public final class EnclosureRegion {
    public static final int AREA_PER_CREATURE = 4;
    private final List<BlockPos> boundary;
    private final AABB bounds;
    private final BitSet columns = new BitSet();
    private final int minX, minZ, width;
    private final int hash, area;

    public EnclosureRegion(List<BlockPos> boundary, int height) {
        this.boundary = List.copyOf(boundary);
        minX = boundary.stream().mapToInt(BlockPos::getX).min().orElseThrow();
        minZ = boundary.stream().mapToInt(BlockPos::getZ).min().orElseThrow();
        int maxX = boundary.stream().mapToInt(BlockPos::getX).max().orElseThrow();
        int maxZ = boundary.stream().mapToInt(BlockPos::getZ).max().orElseThrow();
        width = maxX - minX + 1;
        int y = boundary.getFirst().getY();
        bounds = new AABB(minX, y, minZ, maxX + 1, y + height, maxZ + 1);
        hash = 31 * this.boundary.hashCode() + height;
        var perimeter = new HashSet<>(boundary);
        // Scanline rasterization at block centres. Boundary columns are deliberately excluded.
        for (int z = minZ; z <= maxZ; z++) {
            var crossings = new ArrayList<Integer>();
            for (int index = 0; index < boundary.size(); index++) {
                var a = boundary.get(index); var b = boundary.get((index + 1) % boundary.size());
                if ((a.getZ() > z) != (b.getZ() > z)) crossings.add(a.getX());
            }
            crossings.sort(Integer::compareTo);
            for (int index = 0; index + 1 < crossings.size(); index += 2)
                for (int x = crossings.get(index); x < crossings.get(index + 1); x++)
                    if (!perimeter.contains(new BlockPos(x, y, z))) columns.set((z - minZ) * width + x - minX);
        }
        area = columns.cardinality();
    }

    public List<BlockPos> boundary() { return boundary; }
    @Override public int hashCode() { return hash; }
    @Override public boolean equals(Object other) {
        return this == other || other instanceof EnclosureRegion region
            && hash == region.hash && bounds.equals(region.bounds) && boundary.equals(region.boundary);
    }
    public AABB bounds() { return bounds; }
    public int columnCount() { return area; }
    public int capacity() { return columnCount()/AREA_PER_CREATURE; }
    public Iterable<BlockPos> floorPositions() {
        return () -> new Iterator<>() {
            private int index = columns.nextSetBit(0);
            @Override public boolean hasNext() { return index >= 0; }
            @Override public BlockPos next() {
                if (index < 0) throw new NoSuchElementException();
                var pos = new BlockPos(minX + index % width, (int)bounds.minY, minZ + index / width);
                index = columns.nextSetBit(index + 1);
                return pos;
            }
        };
    }
    public boolean contains(Vec3 position) {
        return bounds.contains(position) && column((int)Math.floor(position.x), (int)Math.floor(position.z));
    }
    public boolean contains(AABB box) {
        if (box.minY < bounds.minY || box.maxY > bounds.maxY || box.minX < bounds.minX || box.maxX > bounds.maxX
            || box.minZ < bounds.minZ || box.maxZ > bounds.maxZ) return false;
        for (int z = (int)Math.floor(box.minZ); z <= (int)Math.ceil(box.maxZ) - 1; z++)
            for (int x = (int)Math.floor(box.minX); x <= (int)Math.ceil(box.maxX) - 1; x++) if (!column(x, z)) return false;
        return true;
    }
    private boolean column(int x, int z) {
        return x >= bounds.minX && x < bounds.maxX && z >= bounds.minZ && z < bounds.maxZ
            && columns.get((z - minZ) * width + x - minX);
    }
}
