package cn.or15.cargoverse.network;

import cn.or15.cargoverse.playertrade.CoreRegistrationHold;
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
    @Test void snapshotRoundTripsNamesManagersAndHoldAcknowledgement() {
        var p = new PlayerTradeCoreSnapshotPacket(42, new PlayerTradeCoreSnapshot(UUID.randomUUID(),
            UUID.randomUUID(), "Owner", "Owner的贸易点", false,
            List.of(new PlayerTradeManager(UUID.randomUUID(), "Manager")),
            CoreRegistrationHold.Operation.DEREGISTER, UUID.randomUUID()));
        var b = buffer();
        try {
            PlayerTradeCoreSnapshotPacket.STREAM_CODEC.encode(b, p); b.writeInt(42);
            assertEquals(p, PlayerTradeCoreSnapshotPacket.STREAM_CODEC.decode(b));
            assertEquals(42, b.readInt()); assertFalse(b.isReadable());
        } finally { b.release(); }
    }
    @Test void unclaimedQuotaAvailabilityRoundTripsInBothStates() {
        for (boolean allowed : new boolean[]{true, false}) {
            var p = new PlayerTradeCoreSnapshotPacket(8, new PlayerTradeCoreSnapshot(UUID.randomUUID(),
                new UUID(0, 0), "", "", allowed, List.of(), CoreRegistrationHold.Operation.NONE,
                CoreRegistrationHold.NO_TOKEN));
            var b = buffer();
            try {
                PlayerTradeCoreSnapshotPacket.STREAM_CODEC.encode(b,p);
                var decoded = PlayerTradeCoreSnapshotPacket.STREAM_CODEC.decode(b);
                assertEquals(p, decoded);
                assertEquals(allowed, decoded.snapshot().registrationAllowed());
                assertFalse(decoded.snapshot().hasOwner());
                assertFalse(b.isReadable());
            } finally { b.release(); }
        }
    }
    @Test void forgedManagerCountsAreRejectedNotClamped() {
        for (int count : new int[]{-1,65,Integer.MAX_VALUE}) {
            var b = buffer();
            try {
                b.writeVarInt(1); b.writeUUID(UUID.randomUUID()); b.writeUUID(UUID.randomUUID());
                b.writeUtf("owner"); b.writeUtf("name"); b.writeBoolean(true); b.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> PlayerTradeCoreSnapshotPacket.STREAM_CODEC.decode(b));
            } finally { b.release(); }
        }
    }
    @Test void allLifecycleAndPermissionOperationsRoundTripTheirMenuAndIdentity() {
        for (var action : UpdatePlayerTradeCorePacket.Action.values()) {
            var p = new UpdatePlayerTradeCorePacket(8, UUID.randomUUID(), action, UUID.randomUUID(), " New name ");
            var b = buffer();
            try {
                UpdatePlayerTradeCorePacket.STREAM_CODEC.encode(b, p);
                assertEquals(p, UpdatePlayerTradeCorePacket.STREAM_CODEC.decode(b)); assertFalse(b.isReadable());
                assertEquals("New name", p.name());
            } finally { b.release(); }
        }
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
