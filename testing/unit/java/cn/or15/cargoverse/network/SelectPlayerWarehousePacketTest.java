package cn.or15.cargoverse.network;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

class SelectPlayerWarehousePacketTest {
    @Test void selectionRoundTripsWithMenuAndPositionAndNoTrailingBytes() {
        for (var type : PlayerWarehouseType.values()) {
            var packet = new SelectPlayerWarehousePacket(7, new BlockPos(-12, 80, 120), type);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                SelectPlayerWarehousePacket.STREAM_CODEC.encode(buffer, packet);
                assertEquals(packet, SelectPlayerWarehousePacket.STREAM_CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }
    @Test void oldSaveDefaultsToSolidButNetworkRejectsUnknownTypes() {
        assertEquals(PlayerWarehouseType.SOLID, PlayerWarehouseType.fromSaved(""));
        assertEquals(PlayerWarehouseType.SOLID, PlayerWarehouseType.fromSaved("bad"));
        assertEquals(PlayerWarehouseType.SOLID, PlayerWarehouseType.fromSaved("gas"));
        assertThrows(IllegalArgumentException.class, () -> PlayerWarehouseType.require("gas"));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            buffer.writeVarInt(7); buffer.writeBlockPos(BlockPos.ZERO); buffer.writeUtf("bad");
            assertThrows(IllegalArgumentException.class, () -> SelectPlayerWarehousePacket.STREAM_CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
}
