package cn.or15.cargoverse.network;
import cn.or15.cargoverse.menu.PlayerTerminalBindingMenu;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
public record BindPlayerTerminalPacket(int menuId,UUID station) implements CustomPacketPayload {
    public static final Type<BindPlayerTerminalPacket> TYPE=new Type<>(ResourceLocation.parse("cargoverse:bind_terminal"));
    public static final StreamCodec<RegistryFriendlyByteBuf,BindPlayerTerminalPacket> STREAM_CODEC=StreamCodec.of((b,p)->{b.writeVarInt(p.menuId);b.writeBoolean(p.station!=null);if(p.station!=null)b.writeUUID(p.station);},b->new BindPlayerTerminalPacket(b.readVarInt(),b.readBoolean()?b.readUUID():null));
    @Override public Type<BindPlayerTerminalPacket> type(){return TYPE;}
    public static void handle(BindPlayerTerminalPacket p,IPayloadContext context){context.enqueueWork(()->{if(context.player() instanceof ServerPlayer player&&player.containerMenu.containerId==p.menuId&&player.containerMenu instanceof PlayerTerminalBindingMenu menu)menu.bind(player,p.station);});}
}
