package cn.or15.cargoverse.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UpdatePlayerTradeBeaconSettingsPacketTest {
    @Test void roundTripsMenuIdentityAndBoundedNormalizedName() {
        var packet = new UpdatePlayerTradeBeaconSettingsPacket(17, new BlockPos(12, 34, -56), "  Harbor\nName  ");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            UpdatePlayerTradeBeaconSettingsPacket.STREAM_CODEC.encode(buffer, packet);
            buffer.writeInt(1234);
            assertEquals(packet, UpdatePlayerTradeBeaconSettingsPacket.STREAM_CODEC.decode(buffer));
            assertEquals("HarborName", packet.name());
            assertEquals(1234, buffer.readInt());
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
        assertEquals(64, new UpdatePlayerTradeBeaconSettingsPacket(1, BlockPos.ZERO, "a".repeat(200)).name().length());
    }
}
