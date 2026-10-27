package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.CargoInspectionService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.UUID;

public record CargoInspectionActionPacket(UUID session,UUID hold,Action action) implements CustomPacketPayload {
    public enum Action { REFRESH, BEGIN_CLEAR, CANCEL_CLEAR, CONFIRM_CLEAR, CLOSE }
    public static final Type<CargoInspectionActionPacket> TYPE=new Type<>(ResourceLocation.parse("cargoverse:cargo_inspection_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CargoInspectionActionPacket> STREAM_CODEC=StreamCodec.of(
        (b,p)->{b.writeUUID(p.session);b.writeUUID(p.hold);b.writeEnum(p.action);},
        b->new CargoInspectionActionPacket(b.readUUID(),b.readUUID(),b.readEnum(Action.class)));
    @Override public Type<CargoInspectionActionPacket> type(){return TYPE;}
    public static void handle(CargoInspectionActionPacket p,IPayloadContext c) {
        c.enqueueWork(()->{if(c.player() instanceof ServerPlayer player)CargoInspectionService.action(player,p);});
    }
}
