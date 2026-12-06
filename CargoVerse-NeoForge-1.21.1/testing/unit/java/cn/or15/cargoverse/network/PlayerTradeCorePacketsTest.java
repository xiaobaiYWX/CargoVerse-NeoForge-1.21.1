package cn.or15.cargoverse.network;

import cn.or15.cargoverse.playertrade.PlayerTradeCoreSnapshot;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeCorePacketsTest {
    private RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    }
    @Test void snapshotRoundTripsNamesAndManagers() {
        var p = new PlayerTradeCoreSnapshotPacket(42, new PlayerTradeCoreSnapshot(UUID.randomUUID(),
            UUID.randomUUID(), "Owner", "Owner的贸易点",
            List.of(new PlayerTradeManager(UUID.randomUUID(), "Manager"))));
        var b = buffer();
        try {
            PlayerTradeCoreSnapshotPacket.STREAM_CODEC.encode(b, p); b.writeInt(42);
            assertEquals(p, PlayerTradeCoreSnapshotPacket.STREAM_CODEC.decode(b));
            assertEquals(42, b.readInt()); assertFalse(b.isReadable());
        } finally { b.release(); }
    }
    @Test void forgedManagerCountsAreRejectedNotClamped() {
        for (int count : new int[]{-1,65,Integer.MAX_VALUE}) {
            var b = buffer();
            try {
                b.writeVarInt(1); b.writeUUID(UUID.randomUUID()); b.writeUUID(UUID.randomUUID());
                b.writeUtf("owner"); b.writeUtf("name"); b.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> PlayerTradeCoreSnapshotPacket.STREAM_CODEC.decode(b));
            } finally { b.release(); }
        }
    }
    @Test void renameAndPermissionOperationsRoundTripTheirMenuAndIdentity() {
        var rename = new UpdatePlayerTradeCorePacket(8, UUID.randomUUID(), " New name ");
        var buffer = buffer();
        try {
            UpdatePlayerTradeCorePacket.STREAM_CODEC.encode(buffer, rename);
            assertEquals(rename, UpdatePlayerTradeCorePacket.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable()); assertEquals("New name", rename.name());
        } finally { buffer.release(); }
        for (var op : UpdatePlayerTradePermissionPacket.Operation.values()) {
            var p = new UpdatePlayerTradePermissionPacket(9, UUID.randomUUID(), op, UUID.randomUUID().toString());
            var b = buffer();
            try {
                UpdatePlayerTradePermissionPacket.STREAM_CODEC.encode(b,p);
                assertEquals(p, UpdatePlayerTradePermissionPacket.STREAM_CODEC.decode(b)); assertFalse(b.isReadable());
            } finally { b.release(); }
        }
    }
}
