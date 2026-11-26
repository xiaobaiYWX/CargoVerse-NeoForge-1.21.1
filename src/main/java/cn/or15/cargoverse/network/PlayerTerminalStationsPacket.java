package cn.or15.cargoverse.network;
import cn.or15.cargoverse.menu.PlayerTerminalBindingMenu;
import cn.or15.cargoverse.menu.PlayerTerminalBindingMenu.Station;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
/** Bounded private station discovery, sent only while an authorized device menu is open. */
public record PlayerTerminalStationsPacket(int menuId,List<Station> stations,UUID bound) implements CustomPacketPayload {
    public static final int MAX_STATIONS = 128;
    public static final Type<PlayerTerminalStationsPacket> TYPE=new Type<>(ResourceLocation.parse("cargoverse:terminal_stations"));
    public PlayerTerminalStationsPacket {stations=List.copyOf(stations);if(stations.size()>MAX_STATIONS)throw new IllegalArgumentException("Too many stations");}
    public static final StreamCodec<RegistryFriendlyByteBuf,PlayerTerminalStationsPacket> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeVarInt(p.menuId);b.writeBoolean(p.bound!=null);if(p.bound!=null)b.writeUUID(p.bound);b.writeVarInt(p.stations.size());
        for(var row:p.stations){b.writeUUID(row.id());b.writeUtf(row.name(),128);b.writeUtf(row.owner(),128);b.writeVarInt(row.distance());}
    },b->{int id=b.readVarInt();UUID bound=b.readBoolean()?b.readUUID():null;int n=b.readVarInt();if(n<0||n>MAX_STATIONS)throw new IllegalArgumentException("Invalid station count");
        var rows=new ArrayList<Station>();for(int i=0;i<n;i++)rows.add(new Station(b.readUUID(),b.readUtf(128),b.readUtf(128),b.readVarInt()));return new PlayerTerminalStationsPacket(id,rows,bound);});
    @Override public Type<PlayerTerminalStationsPacket> type(){return TYPE;}
    public static void handle(PlayerTerminalStationsPacket p,IPayloadContext context){context.enqueueWork(()->{if(context.player().containerMenu.containerId==p.menuId&&context.player().containerMenu instanceof PlayerTerminalBindingMenu menu)menu.acceptStations(p.stations,p.bound);});}
}
