package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.PlayerCargoSalesMenu;
import cn.or15.cargoverse.menu.PlayerCargoSalesRow;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.ArrayList;
import java.util.List;

public record PlayerCargoSalesSnapshotPacket(int menuId, List<PlayerCargoSalesRow> rows, String selected) implements CustomPacketPayload {
    public static final int MAX_ROWS = 512;
    public static final Type<PlayerCargoSalesSnapshotPacket> TYPE = new Type<>(ResourceLocation.parse("cargoverse:player_cargo_sales_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerCargoSalesSnapshotPacket> STREAM_CODEC = StreamCodec.of(
        (buffer, packet) -> {
            buffer.writeVarInt(packet.menuId).writeVarInt(packet.rows.size());
            packet.rows.forEach(row -> row.write(buffer));
            buffer.writeUtf(packet.selected,256);
        }, buffer -> {
            int id = buffer.readVarInt(), count = buffer.readVarInt();
            if (count < 0 || count > MAX_ROWS) throw new IllegalArgumentException("Invalid sales row count");
            var rows = new ArrayList<PlayerCargoSalesRow>(count);
            for (int i = 0; i < count; i++) rows.add(PlayerCargoSalesRow.read(buffer));
            return new PlayerCargoSalesSnapshotPacket(id, rows, buffer.readUtf(256));
        });
    public PlayerCargoSalesSnapshotPacket {
        rows = List.copyOf(rows);
        if (rows.size() > MAX_ROWS || selected.length() > 256) throw new IllegalArgumentException("Too many sales rows");
    }
    @Override public Type<PlayerCargoSalesSnapshotPacket> type() { return TYPE; }
    public static void handle(PlayerCargoSalesSnapshotPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof PlayerCargoSalesMenu menu && menu.containerId == packet.menuId)
                menu.acceptSnapshot(packet);
        });
    }
}
