package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.CargoTestFixtures;

import org.junit.jupiter.api.BeforeAll;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.menu.PlayerCargoAcquisitionRow;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PlayerCargoAcquisitionPacketsTest {
    @BeforeAll
    static void bootstrap() { CargoTestFixtures.bootstrapNameCodec(); }

    @Test void quoteSnapshotsAndAlignmentRequestsRoundTripWithoutServerProductSelection() {
        var packet=new PlayerCargoAcquisitionSnapshotPacket(8,List.of(
            new PlayerCargoAcquisitionRow("minecraft:bread",0,64,5,false, Component.translatable("item.minecraft.bread")),
            new PlayerCargoAcquisitionRow("cargoverse:liquid/minecraft/water",500,1000,7,false, Component.translatable("block.minecraft.water")),
            new PlayerCargoAcquisitionRow("cargoverse:living/minecraft/sheep",0,1,3,true, Component.translatable("entity.minecraft.sheep"))));
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            PlayerCargoAcquisitionSnapshotPacket.STREAM_CODEC.encode(buffer,packet);
            assertEquals(packet,PlayerCargoAcquisitionSnapshotPacket.STREAM_CODEC.decode(buffer));
            var alignment=new PlayerCargoAreaAlignmentPacket(8,2);
            PlayerCargoAreaAlignmentPacket.STREAM_CODEC.encode(buffer,alignment);
            assertEquals(alignment,PlayerCargoAreaAlignmentPacket.STREAM_CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
        assertTrue(packet.rows().getFirst().soldOut());assertFalse(packet.rows().getLast().soldOut());
    }
    @Test void excessiveRowsFailBeforeAllocation() {
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            buffer.writeVarInt(1).writeVarInt(PlayerCargoAcquisitionSnapshotPacket.MAX_ROWS+1);
            assertThrows(IllegalArgumentException.class,()->PlayerCargoAcquisitionSnapshotPacket.STREAM_CODEC.decode(buffer));
        } finally {buffer.release();}
    }
}
