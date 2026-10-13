package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Synchronizes the connector's transient, server-authoritative core selection. */
public record PlayerTradePointConnectorSelectionPacket(boolean selected,
    UUID coreId, ResourceLocation dimension, BlockPos corePos)
    implements CustomPacketPayload {
    public static final Type<PlayerTradePointConnectorSelectionPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "player_trade_point_connector_selection"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        PlayerTradePointConnectorSelectionPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            PlayerTradePointConnectorSelectionPacket::decode);

    public static PlayerTradePointConnectorSelectionPacket clear() {
        return new PlayerTradePointConnectorSelectionPacket(false,
            new UUID(0L, 0L), ResourceLocation.withDefaultNamespace(
                "overworld"), BlockPos.ZERO);
    }

    @Override public Type<PlayerTradePointConnectorSelectionPacket> type() {
        return TYPE;
    }

    private static void encode(PlayerTradePointConnectorSelectionPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.selected);
        if (!packet.selected) return;
        buffer.writeUUID(packet.coreId);
        buffer.writeResourceLocation(packet.dimension);
        buffer.writeBlockPos(packet.corePos);
    }

    private static PlayerTradePointConnectorSelectionPacket decode(
        FriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) return clear();
        return new PlayerTradePointConnectorSelectionPacket(true,
            buffer.readUUID(), buffer.readResourceLocation(),
            buffer.readBlockPos());
    }

    public static void handle(PlayerTradePointConnectorSelectionPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .syncPlayerTradePointConnectorSelection(packet));
    }
}
