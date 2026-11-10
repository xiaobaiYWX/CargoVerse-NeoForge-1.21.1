package cn.or15.cargoverse.menu;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

class CargoStructurePreviewSnapshotTest {
    @Test
    void invalidWireGeometryAndMassAreRejectedRatherThanRepaired() {
        for (int x : new int[]{0, -1, CargoStructurePreviewSnapshot.MAX_DIMENSION + 1}) {
            assertInvalidWire(x, 0);
        }
        for (double mass : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertInvalidWire(1, mass);
            assertThrows(IllegalArgumentException.class,
                () -> new CargoStructurePreviewSnapshot(1, 1, 1, mass, List.of()));
        }
    }

    private static void assertInvalidWire(int sizeX, double mass) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(sizeX); buffer.writeVarInt(1); buffer.writeVarInt(1);
            buffer.writeDouble(mass); buffer.writeVarInt(-1);
            buffer.writeVarInt(0); buffer.writeVarInt(0);
            assertThrows(IllegalArgumentException.class, () -> CargoStructurePreviewSnapshot.read(buffer));
        } finally { buffer.release(); }
    }

    @Test
    void geometryIsImmutableAndRetainsAnExactStableHash() {
        var source = new java.util.ArrayList<CargoStructurePreviewSnapshot.PreviewBlock>();
        source.add(new CargoStructurePreviewSnapshot.PreviewBlock(0, 0, 0, 17));
        var snapshot = new CargoStructurePreviewSnapshot(1, 1, 1, 0, source);
        int hash = source.hashCode();
        source.clear();
        assertEquals(1, snapshot.blocks().size());
        assertEquals(hash, snapshot.blocks().hashCode());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.blocks().clear());
    }

    @Test
    void largePreviewsKeepEveryBlockAcrossBothTransports() {
        var blocks = java.util.stream.IntStream.range(0, 8192)
            .mapToObj(i -> new CargoStructurePreviewSnapshot.PreviewBlock(i % 32, i / 1024, i / 32 % 32, 17 + i % 3)).toList();
        var snapshot = new CargoStructurePreviewSnapshot(32, 8, 32, 42, blocks);
        var tag = snapshot.saveToTag();
        assertTrue(tag.contains("BlockData"));
        assertFalse(tag.contains("Blocks"));
        assertEquals(snapshot, CargoStructurePreviewSnapshot.readFromTag(tag));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            CargoStructurePreviewSnapshot.write(buffer, snapshot);
            assertTrue(buffer.readableBytes() < 35_000);
            buffer.writeInt(0x12345678);
            assertEquals(snapshot, CargoStructurePreviewSnapshot.read(buffer));
            assertEquals(0x12345678, buffer.readInt(), "Preview must consume exactly its own fields");
        } finally { buffer.release(); }
    }

    @Test
    void compactPayloadAtTheSafetyBoundStaysBelowOneMiB() {
        var blocks = java.util.stream.IntStream.range(0, CargoStructurePreviewSnapshot.MAX_PREVIEW_BLOCKS)
            .mapToObj(i -> new CargoStructurePreviewSnapshot.PreviewBlock(4095, i / 4096, i % 4096, i)).toList();
        var snapshot = new CargoStructurePreviewSnapshot(4096, 16, 4096, 42, blocks);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            CargoStructurePreviewSnapshot.write(buffer, snapshot);
            assertTrue(buffer.readableBytes() < 1024 * 1024);
            assertEquals(snapshot, CargoStructurePreviewSnapshot.read(buffer));
        } finally { buffer.release(); }
    }

    @Test
    void legacyNbtRemainsReadableAndOversizeOrMalformedInputsAreRejectedInsteadOfTruncated() {
        var legacy = new CompoundTag();
        legacy.putInt("SizeX", 1); legacy.putInt("SizeY", 1); legacy.putInt("SizeZ", 1);
        var list = new net.minecraft.nbt.ListTag();
        var block = new CompoundTag(); block.putInt("State", 17); list.add(block);
        legacy.put("Blocks", list);
        assertEquals(1, CargoStructurePreviewSnapshot.readFromTag(legacy).blocks().size());
        var malformed = legacy.copy();
        malformed.putInt("PreviewFormat", 1);
        malformed.putIntArray("Palette", new int[]{17});
        malformed.putIntArray("BlockData", new int[]{0, 0, 0, 2});
        assertThrows(IllegalArgumentException.class, () -> CargoStructurePreviewSnapshot.readFromTag(malformed));
        assertThrows(IllegalArgumentException.class, () -> new CargoStructurePreviewSnapshot(1, 1, 1, 0,
            java.util.Collections.nCopies(CargoStructurePreviewSnapshot.MAX_PREVIEW_BLOCKS + 1,
                new CargoStructurePreviewSnapshot.PreviewBlock(0, 0, 0, 17))));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(1); buffer.writeVarInt(1); buffer.writeVarInt(1); buffer.writeDouble(0);
            buffer.writeVarInt(CargoStructurePreviewSnapshot.MAX_PREVIEW_BLOCKS + 1);
            assertThrows(IllegalArgumentException.class, () -> CargoStructurePreviewSnapshot.read(buffer));
        } finally { buffer.release(); }
    }

    @Test
    void nbtRoundTripPreservesClientPreviewGeometry() {
        CargoStructurePreviewSnapshot snapshot =
            new CargoStructurePreviewSnapshot(5, 3, 2, 22.5D, List.of(
                new CargoStructurePreviewSnapshot.PreviewBlock(1, 2, 0, 17),
                new CargoStructurePreviewSnapshot.PreviewBlock(4, 0, 1, 29)));

        CompoundTag tag = snapshot.saveToTag();

        assertEquals(snapshot,
            CargoStructurePreviewSnapshot.readFromTag(tag));
    }
}
