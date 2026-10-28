package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.CargoInspectionView;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.UUID;

public record CargoInspectionPacket(ResourceLocation dimension, BlockPos pos, UUID session, UUID hold,
    boolean open, CargoInspectionView view) implements CustomPacketPayload {
    public static final UUID NONE = cn.or15.cargoverse.cargo.CargoInspectionHold.NONE;
    public static final Type<CargoInspectionPacket> TYPE=new Type<>(ResourceLocation.parse("cargoverse:cargo_inspection"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CargoInspectionPacket> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeResourceLocation(p.dimension);b.writeBlockPos(p.pos);b.writeUUID(p.session);b.writeUUID(p.hold);
        b.writeBoolean(p.open);b.writeBoolean(p.view!=null);if(p.view!=null)p.view.write(b);
    },b->new CargoInspectionPacket(b.readResourceLocation(),b.readBlockPos(),b.readUUID(),b.readUUID(),b.readBoolean(),
        b.readBoolean()?CargoInspectionView.read(b):null));
    @Override public Type<CargoInspectionPacket> type(){return TYPE;}
    public static void handle(CargoInspectionPacket p,IPayloadContext c){c.enqueueWork(()->ClientPacketDispatcher.inspectCargo(p));}
}
