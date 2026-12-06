package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** Releases an unused cargo-transfer preview and its short asset claim. */
public record CancelCargoTransferOrderPacket(UUID token)
    implements CustomPacketPayload {
    public static final Type<CancelCargoTransferOrderPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "cancel_cargo_transfer_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        CancelCargoTransferOrderPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> buffer.writeUUID(packet.token),
            buffer -> new CancelCargoTransferOrderPacket(buffer.readUUID()));

    public CancelCargoTransferOrderPacket {
        token = token == null ? new UUID(0L, 0L) : token;
    }

    @Override
    public Type<CancelCargoTransferOrderPacket> type() {
        return TYPE;
    }

    public static void handle(CancelCargoTransferOrderPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                CargoTransferOrderService.cancel(player, packet.token);
            }
        });
    }
}
