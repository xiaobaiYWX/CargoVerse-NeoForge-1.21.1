package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.PlayerCargoSalesRow;
import cn.or15.cargoverse.playertrade.PlayerCargoArea;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PlayerCargoSalesPacketsTest {
    @Test void snapshotsAndStableKeyActionsRoundTripWithNativeTailsAndPermissions() {
        var snapshot = new PlayerCargoSalesSnapshotPacket(1, List.of(
            new PlayerCargoSalesRow("minecraft:bread",65,64,10),
            new PlayerCargoSalesRow("cargoverse:liquid/minecraft/water",500,1000,3)),
            "minecraft:bread",true,PlayerCargoArea.Alignment.RIGHT);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            PlayerCargoSalesSnapshotPacket.STREAM_CODEC.encode(buffer,snapshot);
            assertEquals(snapshot,PlayerCargoSalesSnapshotPacket.STREAM_CODEC.decode(buffer));
            var action = new PlayerCargoSalesActionPacket(1,"minecraft:bread");
            PlayerCargoSalesActionPacket.STREAM_CODEC.encode(buffer,action);
            assertEquals(action,PlayerCargoSalesActionPacket.STREAM_CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        } finally { buffer.release(); }
    }
    @Test void overlargeCataloguesAreRejectedBeforeRowAllocation() {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            buffer.writeVarInt(1).writeVarInt(PlayerCargoSalesSnapshotPacket.MAX_ROWS+1);
            assertThrows(IllegalArgumentException.class,()->PlayerCargoSalesSnapshotPacket.STREAM_CODEC.decode(buffer));
        } finally {buffer.release();}
    }
}
