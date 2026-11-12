package cn.or15.cargoverse.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoDockingFrequencyPacketTest {
    @Test void bandAndChannelCombinationSurvivesNetworkEncoding() {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var packet = new UpdateCargoDockingFrequencyPacket(87, 259);
            UpdateCargoDockingFrequencyPacket.STREAM_CODEC.encode(buffer, packet);
            assertEquals(packet, UpdateCargoDockingFrequencyPacket.STREAM_CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
}
