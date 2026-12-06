package cn.or15.cargoverse.network;

import cn.or15.cargoverse.trade.TradePointSupplyService;
import cn.or15.cargoverse.trade.resource.TradePointSupplyTable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Read-only snapshot for the supply catalogue. */
public record SupplyCatalogPacket(List<Row> rows) implements CustomPacketPayload {
    public static final Type<SupplyCatalogPacket> TYPE = new Type<>(ResourceLocation.parse("cargoverse:supply_catalog"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SupplyCatalogPacket> STREAM_CODEC = StreamCodec.of(
        (buffer, packet) -> {
            buffer.writeVarInt(packet.rows.size());
            for (var row : packet.rows) {
                buffer.writeResourceLocation(row.good());
                buffer.writeVarInt(row.delivered()).writeVarInt(row.target());
            }
        }, buffer -> {
            int size = buffer.readVarInt();
            if (size < 0 || size > TradePointSupplyTable.MAX_DEMANDS) throw new IllegalArgumentException("Invalid supply list length");
            var rows = new ArrayList<Row>(size);
            for (int i = 0; i < size; i++) rows.add(new Row(buffer.readResourceLocation(), buffer.readVarInt(), buffer.readVarInt()));
            return new SupplyCatalogPacket(rows);
        });

    public SupplyCatalogPacket {
        rows = List.copyOf(rows);
    }

    public record Row(ResourceLocation good, int delivered, int target) {}

    @Override public Type<SupplyCatalogPacket> type() { return TYPE; }

    public static void open(ServerPlayer player, String station) {
        var rows = TradePointSupplyService.requirements(player.serverLevel(), station).stream()
            .map(row -> new Row(row.demand().cargoGood(), row.delivered(), row.demand().target())).toList();
        PacketDistributor.sendToPlayer(player, new SupplyCatalogPacket(rows));
    }

    public static void handle(SupplyCatalogPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.openSupplyCatalog(packet));
    }
}
