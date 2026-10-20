package cn.or15.cargoverse.network;

import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeGoodsSnapshotPacketTest {
    @Test
    void roundTripsFullProjectionWithoutComponentPayloadOrTrailingBytes() {
        var row = new PlayerWarehouseRow("minecraft:iron_ingot", 75, 4096, 4, 7, true, true, "铁锭");
        var packet = new PlayerTradeGoodsSnapshotPacket(42, Collections.nCopies(512, row), true);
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
                buffer.writeBoolean(false);
                buffer.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> PlayerTradeGoodsSnapshotPacket.STREAM_CODEC.decode(buffer));
            } finally { buffer.release(); }
        }
    }
    @Test
    void copiesRowsAndSupportsDisconnectedEmptyVault() {
        var rows = new java.util.ArrayList<PlayerWarehouseRow>();
        var packet = new PlayerTradeGoodsSnapshotPacket(1, rows, false);
        rows.add(new PlayerWarehouseRow("minecraft:stone", 0, 0, 3, 3, false, false, "Stone"));
        assertEquals(List.of(), packet.rows());
        assertFalse(packet.vaultAvailable());
        assertThrows(IllegalArgumentException.class, () -> new PlayerTradeGoodsSnapshotPacket(1,
            Collections.nCopies(513, rows.getFirst()), true));
    }
}
