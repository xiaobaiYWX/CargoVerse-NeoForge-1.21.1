package cn.or15.cargoverse.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UpdatePlayerTradeBeaconSettingsPacketTest {
    @Test void bothActionsRoundTripMenuIdentityAndBoundedNormalizedName() {
        for(var operation:UpdatePlayerTradeBeaconSettingsPacket.Operation.values()) {
            var packet = new UpdatePlayerTradeBeaconSettingsPacket(17,new BlockPos(12,34,-56),operation,"  Harbor\nName  ");
            var b = new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
            try {
                UpdatePlayerTradeBeaconSettingsPacket.STREAM_CODEC.encode(b,packet); b.writeInt(1234);
                assertEquals(packet,UpdatePlayerTradeBeaconSettingsPacket.STREAM_CODEC.decode(b));
                assertEquals("HarborName",packet.name());
                assertEquals(1234,b.readInt()); assertFalse(b.isReadable());
            } finally { b.release(); }
        }
        var packet = new UpdatePlayerTradeBeaconSettingsPacket(1,BlockPos.ZERO,
            UpdatePlayerTradeBeaconSettingsPacket.Operation.SAVE_NAME,"a".repeat(200));
        assertEquals(64,packet.name().length());
    }
}
