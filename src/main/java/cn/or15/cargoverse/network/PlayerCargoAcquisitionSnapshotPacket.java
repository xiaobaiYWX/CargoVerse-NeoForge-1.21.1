package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.PlayerCargoAcquisitionMenu;
import cn.or15.cargoverse.menu.PlayerCargoAcquisitionRow;
import cn.or15.cargoverse.playertrade.PlayerCargoArea;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record PlayerCargoAcquisitionSnapshotPacket(int menuId, List<PlayerCargoAcquisitionRow> rows,
                                            boolean manager, PlayerCargoArea.Alignment alignment) implements CustomPacketPayload {
    public static final int MAX_ROWS = 512;
    public static final Type<PlayerCargoAcquisitionSnapshotPacket> TYPE = new Type<>(ResourceLocation.parse("cargoverse:player_cargo_acquisition_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerCargoAcquisitionSnapshotPacket> STREAM_CODEC = StreamCodec.of(
        (buffer, packet) -> {
            buffer.writeVarInt(packet.menuId).writeVarInt(packet.rows.size());
            packet.rows.forEach(row -> row.write(buffer));
            buffer.writeBoolean(packet.manager).writeEnum(packet.alignment);
        }, buffer -> {
            int id = buffer.readVarInt(), count = buffer.readVarInt();
            if (count < 0 || count > MAX_ROWS) throw new IllegalArgumentException("Invalid acquisition row count");
            var rows = new ArrayList<PlayerCargoAcquisitionRow>(count);
            for (int i = 0; i < count; i++) rows.add(PlayerCargoAcquisitionRow.read(buffer));
            return new PlayerCargoAcquisitionSnapshotPacket(id, rows, buffer.readBoolean(),
                buffer.readEnum(PlayerCargoArea.Alignment.class));
        });
    public PlayerCargoAcquisitionSnapshotPacket {
        rows = List.copyOf(rows);
        if (rows.size() > MAX_ROWS) throw new IllegalArgumentException("Too many acquisition rows");
        Objects.requireNonNull(alignment);
    }
    @Override public Type<PlayerCargoAcquisitionSnapshotPacket> type() { return TYPE; }
    public static void handle(PlayerCargoAcquisitionSnapshotPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof PlayerCargoAcquisitionMenu menu && menu.containerId == packet.menuId)
                menu.acceptSnapshot(packet);
        });
    }
}
