package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;

public record NaturalCargoSalesSnapshotPacket(int menuId,List<NaturalCargoSalesRow> rows,String selected) implements CustomPacketPayload {
    public static final int MAX_ROWS=512;
    public static final Type<NaturalCargoSalesSnapshotPacket> TYPE=new Type<>(ResourceLocation.parse("cargoverse:natural_cargo_sales_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf,NaturalCargoSalesSnapshotPacket> STREAM_CODEC=StreamCodec.of(
        (buffer,packet)->{
            buffer.writeVarInt(packet.menuId).writeUtf(packet.selected,256).writeVarInt(packet.rows.size());
            packet.rows.forEach(row->row.write(buffer));
        },buffer->{
            int id=buffer.readVarInt();String selected=buffer.readUtf(256);int count=buffer.readVarInt();
            if(count<0||count>MAX_ROWS)throw new IllegalArgumentException("Invalid natural sales row count");
            var rows=new ArrayList<NaturalCargoSalesRow>(count);
            for(int i=0;i<count;i++)rows.add(NaturalCargoSalesRow.read(buffer));
            return new NaturalCargoSalesSnapshotPacket(id,rows,selected);
        });
    public NaturalCargoSalesSnapshotPacket {
        rows=List.copyOf(rows);
        if(rows.size()>MAX_ROWS)throw new IllegalArgumentException("Too many natural sales rows");
        Objects.requireNonNull(selected);
    }
    @Override public Type<NaturalCargoSalesSnapshotPacket> type() {return TYPE;}
    public static void handle(NaturalCargoSalesSnapshotPacket packet,IPayloadContext context) {
        context.enqueueWork(()->{
            if(context.player().containerMenu instanceof NaturalCargoSalesMenu menu && menu.containerId==packet.menuId)
                menu.acceptSnapshot(packet.rows,packet.selected);
        });
    }
}
