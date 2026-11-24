package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.NaturalCargoAcquisitionRow;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class NaturalCargoAcquisitionSnapshotPacketTest {
    @Test void quotaSnapshotsRoundTripWithoutASelectedCargoOrTransactionAction() {
        var packet=new NaturalCargoAcquisitionSnapshotPacket(31,List.of(
            new NaturalCargoAcquisitionRow("minecraft:apple",0,64,10,8,false,0),
            new NaturalCargoAcquisitionRow("minecraft:bread",0,64,20,18,true,2),
            new NaturalCargoAcquisitionRow("minecraft:water",500,1000,3,4,false,0)));
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            NaturalCargoAcquisitionSnapshotPacket.STREAM_CODEC.encode(buffer,packet);
            assertEquals(packet,NaturalCargoAcquisitionSnapshotPacket.STREAM_CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void malformedCountsAndRowsAreRejectedBeforeAllocatingTheCatalogue() {
        for(int count:new int[]{-1,NaturalCargoAcquisitionSnapshotPacket.MAX_ROWS+1}) {
            var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
            try {
                buffer.writeVarInt(1).writeVarInt(count);
                assertThrows(IllegalArgumentException.class,()->NaturalCargoAcquisitionSnapshotPacket.STREAM_CODEC.decode(buffer));
            } finally {buffer.release();}
        }
        assertThrows(IllegalArgumentException.class,()->new NaturalCargoAcquisitionRow("minecraft:apple",-1,64,1,1,false,0));
        assertThrows(IllegalArgumentException.class,()->new NaturalCargoAcquisitionRow("minecraft:apple",1,0,1,1,false,0));
    }
}
