package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.CargoTestFixtures;

import org.junit.jupiter.api.BeforeAll;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeGoodsSnapshotPacketTest {
    @BeforeAll
    static void bootstrap() { CargoTestFixtures.bootstrapNameCodec(); }

    @Test void roundTripsNativeFluidReadingsWithIndependentConnectionBits() {
        var water = new PlayerWarehouseRow("minecraft:water", 5000, 32000, 0, 0, false, false, Component.translatable("block.minecraft.water"));
        var packet = new PlayerTradeGoodsSnapshotPacket(4, List.of(water), PlayerWarehouseType.LIQUID,
            PlayerWarehouseType.SOLID.bit() | PlayerWarehouseType.LIQUID.bit());
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.encode(buffer, packet);
            assertEquals(packet, PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.decode(buffer));
            assertTrue(packet.warehouseType().connected(packet.connectedWarehouses()));
            assertFalse(packet.rows().getFirst().salesEnabled());
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }
    @Test
    void roundTripsFullProjectionWithTranslationKeysAndWithoutTrailingBytes() {
        var row = new PlayerWarehouseRow("minecraft:iron_ingot", 75, 4096, 4, 7, true, true, Component.translatable("item.minecraft.iron_ingot"),16);
        var packet = new PlayerTradeGoodsSnapshotPacket(42, Collections.nCopies(512, row), PlayerWarehouseType.SOLID, 1);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.encode(buffer, packet);
            buffer.writeInt(54321);
            assertEquals(packet, PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.decode(buffer));
            assertEquals(54321, buffer.readInt());
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }
    @Test
    void rejectsOversizedOrNegativeRowCounts() {
        for (int count : new int[]{-1, 513, Integer.MAX_VALUE}) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                buffer.writeVarInt(42);
                buffer.writeUtf("solid", 16);
                buffer.writeVarInt(0);
                buffer.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.decode(buffer));
            } finally { buffer.release(); }
        }
    }
    @Test
    void copiesRowsAndSupportsDisconnectedEmptyVault() {
        var rows = new java.util.ArrayList<PlayerWarehouseRow>();
        var packet = new PlayerTradeGoodsSnapshotPacket(1, rows, PlayerWarehouseType.LIQUID, 1);
        rows.add(new PlayerWarehouseRow("minecraft:stone", 0, 0, 3, 3, false, false, Component.translatable("block.minecraft.stone")));
        assertEquals(List.of(), packet.rows());
        assertFalse(packet.warehouseType().connected(packet.connectedWarehouses()));
        assertTrue(PlayerWarehouseType.SOLID.connected(packet.connectedWarehouses()));
        assertThrows(IllegalArgumentException.class, () -> new PlayerTradeGoodsSnapshotPacket(1,
            Collections.nCopies(513, rows.getFirst()), PlayerWarehouseType.SOLID, 1));
    }

    @Test void roundTripsEverySelectedTypeAndRejectsInvalidConnectionBits() {
        for (var type : PlayerWarehouseType.values()) {
            var packet = new PlayerTradeGoodsSnapshotPacket(3, List.of(), type, 1);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.encode(buffer, packet);
                assertEquals(packet, PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
        for (int mask : new int[]{-1, 8, 16, Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> new PlayerTradeGoodsSnapshotPacket(3, List.of(), PlayerWarehouseType.LIVING, mask));
    }
}
