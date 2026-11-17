package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.NaturalCargoSalesRow;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NaturalCargoSalesSnapshotPacketTest {
    @Test void roundTripPreservesNativeRemaindersZeroStockAndUnlimitedStock() {
        var rows=List.of(new NaturalCargoSalesRow("minecraft:apple",65,64,100,95,false),
            new NaturalCargoSalesRow("minecraft:bread",0,64,12,13,false),
            new NaturalCargoSalesRow("minecraft:stone",0,64,1,1,true));
        var packet=new NaturalCargoSalesSnapshotPacket(17,rows,"minecraft:apple");
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            NaturalCargoSalesSnapshotPacket.STREAM_CODEC.encode(buffer,packet);
            assertEquals(packet,NaturalCargoSalesSnapshotPacket.STREAM_CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
        assertTrue(rows.get(1).soldOut());
        assertFalse(rows.get(2).soldOut());
    }
    @Test void decoderRejectsOversizedSnapshotsBeforeReadingRows() {
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            buffer.writeVarInt(1).writeUtf("").writeVarInt(NaturalCargoSalesSnapshotPacket.MAX_ROWS+1);
            assertThrows(IllegalArgumentException.class,()->NaturalCargoSalesSnapshotPacket.STREAM_CODEC.decode(buffer));
        } finally {buffer.release();}
        assertThrows(IllegalArgumentException.class,()->new NaturalCargoSalesRow("minecraft:apple",-1,64,1,1,false));
        assertThrows(IllegalArgumentException.class,()->new NaturalCargoSalesRow("minecraft:apple",1,0,1,1,false));
    }
}
