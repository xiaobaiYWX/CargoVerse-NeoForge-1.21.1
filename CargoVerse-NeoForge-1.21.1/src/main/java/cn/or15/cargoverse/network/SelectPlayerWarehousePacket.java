package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A menu-scoped owner request, never a client-authored connection state. */
public record SelectPlayerWarehousePacket(int containerId, BlockPos pos, PlayerWarehouseType warehouseType)
    implements CustomPacketPayload {
    public static final Type<SelectPlayerWarehousePacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "select_player_warehouse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectPlayerWarehousePacket> STREAM_CODEC = StreamCodec.of(
        (buffer, packet) -> {
            buffer.writeVarInt(packet.containerId);
            buffer.writeBlockPos(packet.pos);
            buffer.writeUtf(packet.warehouseType.id(), 16);
        }, buffer -> new SelectPlayerWarehousePacket(buffer.readVarInt(), buffer.readBlockPos(),
            PlayerWarehouseType.require(buffer.readUtf(16))));
    public SelectPlayerWarehousePacket {
        pos = pos.immutable();
        java.util.Objects.requireNonNull(warehouseType);
    }
    @Override public Type<SelectPlayerWarehousePacket> type() { return TYPE; }
    public static void handle(SelectPlayerWarehousePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof PlayerTradeInventoryMenu menu
                && menu.containerId == packet.containerId && menu.blockPos().equals(packet.pos)
                && ServerPacketValidation.loaded(player, packet.pos) && menu.stillValid(player))
                menu.selectWarehouse(player, packet.warehouseType);
        });
    }
}
