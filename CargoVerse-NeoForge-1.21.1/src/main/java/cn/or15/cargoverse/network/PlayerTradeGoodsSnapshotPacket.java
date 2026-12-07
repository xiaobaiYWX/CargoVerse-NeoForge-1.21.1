package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.content.CargoName;
import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.AutomaticCargoLoaderMenu;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Read-only goods projection sent only to the owner with an open editor, never BE-wide. */
public record PlayerTradeGoodsSnapshotPacket(int containerId, List<PlayerWarehouseRow> rows,
                                            PlayerWarehouseType warehouseType, int connectedWarehouses) implements CustomPacketPayload {
    public static final int MAX_ROWS = 512;
    public static final Type<PlayerTradeGoodsSnapshotPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "player_trade_goods_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerTradeGoodsSnapshotPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> {
            buffer.writeVarInt(packet.containerId);
            buffer.writeUtf(packet.warehouseType.id(), 16);
            buffer.writeVarInt(packet.connectedWarehouses);
            buffer.writeVarInt(packet.rows.size());
            for (var row : packet.rows) {
                buffer.writeUtf(row.cargoGoodId(), 256);
                CargoName.write(buffer, row.displayName());
                buffer.writeVarInt(row.units());
                buffer.writeVarInt(row.capacity());
                buffer.writeVarInt(row.purchasePrice());
                buffer.writeVarInt(row.salePrice());
                buffer.writeBoolean(row.purchasesEnabled());
                buffer.writeBoolean(row.salesEnabled());
                buffer.writeVarInt(row.operationStep());
            }
        }, buffer -> {
            int menu = buffer.readVarInt();
            var type = PlayerWarehouseType.require(buffer.readUtf(16));
            int connections = buffer.readVarInt();
            int count = buffer.readVarInt();
            if (count < 0 || count > MAX_ROWS) throw new IllegalArgumentException("Invalid goods row count");
            var rows = new ArrayList<PlayerWarehouseRow>(count);
            for (int i = 0; i < count; i++) {
                String key = buffer.readUtf(256);
                var name = CargoName.read(buffer);
                rows.add(new PlayerWarehouseRow(key, buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readBoolean(), name,buffer.readVarInt()));
            }
            return new PlayerTradeGoodsSnapshotPacket(menu, rows, type, connections);
        });
    public PlayerTradeGoodsSnapshotPacket {
        rows = List.copyOf(rows);
        java.util.Objects.requireNonNull(warehouseType);
        if (connectedWarehouses < 0 || connectedWarehouses >= (1 << PlayerWarehouseType.values().length)) throw new IllegalArgumentException("Invalid warehouse connections");
        if (rows.size() > MAX_ROWS) throw new IllegalArgumentException("Too many goods rows");
    }
    @Override public Type<PlayerTradeGoodsSnapshotPacket> type() { return TYPE; }
    public static void handle(PlayerTradeGoodsSnapshotPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof PlayerTradeInventoryMenu menu
                && menu.containerId == packet.containerId)
                menu.acceptSnapshot(packet.rows, packet.warehouseType, packet.connectedWarehouses);
            else if (context.player().containerMenu instanceof AutomaticCargoLoaderMenu menu
                && menu.containerId == packet.containerId)
                menu.acceptSnapshot(packet.rows, packet.warehouseType, packet.connectedWarehouses);
        });
    }
}
