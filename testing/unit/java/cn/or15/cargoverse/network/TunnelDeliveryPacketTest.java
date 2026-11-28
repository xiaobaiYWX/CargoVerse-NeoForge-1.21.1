package cn.or15.cargoverse.network;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TunnelDeliveryPacketTest {
    @Test
    void preservesTheDeliveryDirectionAndSlope() {
        var path = List.of(new BlockPos(3, 63, -6), new BlockPos(4, 63, -6),
            new BlockPos(5, 64, -6), new BlockPos(5, 64, -5));
        var packet = new TunnelDeliveryPacket(Level.OVERWORLD.location(), 120L, path.reversed());
        var wire = RegistryFriendlyByteBuf.decorator(RegistryAccess.EMPTY).apply(Unpooled.buffer());
        try {
            TunnelDeliveryPacket.STREAM_CODEC.encode(wire, packet);
            assertEquals(packet, TunnelDeliveryPacket.STREAM_CODEC.decode(wire));
            assertFalse(wire.isReadable());
        } finally {
            wire.release();
        }
    }

    @Test
    void rejectsOversizedPathsBeforeReadingTheirPositions() {
        var wire = RegistryFriendlyByteBuf.decorator(RegistryAccess.EMPTY).apply(Unpooled.buffer());
        try {
            wire.writeResourceLocation(Level.OVERWORLD.location());
            wire.writeVarLong(120L);
            wire.writeVarInt(131);
            assertThrows(IllegalArgumentException.class, () -> TunnelDeliveryPacket.STREAM_CODEC.decode(wire));
        } finally {
            wire.release();
        }
    }
}
