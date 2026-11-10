package cn.or15.cargoverse.network;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

class UpdatePlayerTradeListingPacketTest {
    @Test void carriesExactlyOneItemOneModeAndAnExplicitEnableFlag() {
        for (boolean sale : new boolean[]{true, false}) for (boolean enabled : new boolean[]{true, false}) {
            var packet = new UpdatePlayerTradeListingPacket(new BlockPos(1, 2, 3), "minecraft:wheat", sale, 37, enabled);
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                UpdatePlayerTradeListingPacket.STREAM_CODEC.encode(buf, packet);
                buf.writeInt(12345);
                assertEquals(packet, UpdatePlayerTradeListingPacket.STREAM_CODEC.decode(buf));
                assertEquals(12345, buf.readInt());
                assertEquals(0, buf.readableBytes());
                assertEquals(enabled ? 37 : 0, packet.unitPrice());
            } finally { buf.release(); }
        }
    }
    @Test void zeroPriceCanBeListedButInvalidIdsAndNegativePricesAreRejected() {
        assertTrue(new UpdatePlayerTradeListingPacket(BlockPos.ZERO, "minecraft:wheat", false, 0, true).enabled());
        assertThrows(IllegalArgumentException.class,
            () -> new UpdatePlayerTradeListingPacket(BlockPos.ZERO, "", true, 0, true));
        assertThrows(IllegalArgumentException.class,
            () -> new UpdatePlayerTradeListingPacket(BlockPos.ZERO, "minecraft:wheat", true, -1, true));
    }
}
