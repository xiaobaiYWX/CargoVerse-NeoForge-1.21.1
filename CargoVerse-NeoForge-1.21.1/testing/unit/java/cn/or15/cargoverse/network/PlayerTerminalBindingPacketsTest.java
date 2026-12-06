package cn.or15.cargoverse.network;
import cn.or15.cargoverse.menu.PlayerTerminalBindingMenu;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PlayerTerminalBindingPacketsTest {
    @Test void boundedPrivateStationListsAndNullableBindingRoundTrip() {
        var uuid=UUID.randomUUID();var packet=new PlayerTerminalStationsPacket(11,List.of(new PlayerTerminalBindingMenu.Station(uuid,"Station","Owner",15)),uuid);
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            PlayerTerminalStationsPacket.STREAM_CODEC.encode(buffer,packet);assertEquals(packet,PlayerTerminalStationsPacket.STREAM_CODEC.decode(buffer));
            for(var id:Arrays.asList(uuid,null)) {var action=new BindPlayerTerminalPacket(11,id);BindPlayerTerminalPacket.STREAM_CODEC.encode(buffer,action);assertEquals(action,BindPlayerTerminalPacket.STREAM_CODEC.decode(buffer));}
            assertEquals(0,buffer.readableBytes());
        }finally{buffer.release();}
    }
    @Test void oversizedListsAreRejectedBeforeReadingRows() {
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {buffer.writeVarInt(1);buffer.writeBoolean(false);buffer.writeVarInt(129);assertThrows(IllegalArgumentException.class,()->PlayerTerminalStationsPacket.STREAM_CODEC.decode(buffer));}
        finally{buffer.release();}
    }
}
