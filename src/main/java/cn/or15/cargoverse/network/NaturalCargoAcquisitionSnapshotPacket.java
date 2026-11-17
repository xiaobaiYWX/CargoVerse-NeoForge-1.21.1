package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.NaturalCargoAcquisitionMenu;
import cn.or15.cargoverse.menu.NaturalCargoAcquisitionRow;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.ArrayList;
import java.util.List;

public record NaturalCargoAcquisitionSnapshotPacket(int menuId,List<NaturalCargoAcquisitionRow> rows) implements CustomPacketPayload {
    public static final int MAX_ROWS=256;
    public static final Type<NaturalCargoAcquisitionSnapshotPacket> TYPE=new Type<>(ResourceLocation.parse("cargoverse:natural_cargo_acquisition_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf,NaturalCargoAcquisitionSnapshotPacket> STREAM_CODEC=StreamCodec.of(
        (buffer,packet)->{
            buffer.writeVarInt(packet.menuId).writeVarInt(packet.rows.size());
            packet.rows.forEach(row->row.write(buffer));
        },buffer->{
            int id=buffer.readVarInt(),count=buffer.readVarInt();
            if(count<0||count>MAX_ROWS)throw new IllegalArgumentException("Invalid acquisition row count");
            var rows=new ArrayList<NaturalCargoAcquisitionRow>(count);
            for(int i=0;i<count;i++)rows.add(NaturalCargoAcquisitionRow.read(buffer));
            return new NaturalCargoAcquisitionSnapshotPacket(id,rows);
        });
    public NaturalCargoAcquisitionSnapshotPacket {
        rows=List.copyOf(rows);
        if(rows.size()>MAX_ROWS)throw new IllegalArgumentException("Too many acquisition rows");
    }
    @Override public Type<NaturalCargoAcquisitionSnapshotPacket> type() { return TYPE; }
    public static void handle(NaturalCargoAcquisitionSnapshotPacket packet,IPayloadContext context) {
        context.enqueueWork(()->{
            if(context.player().containerMenu instanceof NaturalCargoAcquisitionMenu menu && menu.containerId==packet.menuId)
                menu.acceptSnapshot(packet.rows);
        });
    }
}
