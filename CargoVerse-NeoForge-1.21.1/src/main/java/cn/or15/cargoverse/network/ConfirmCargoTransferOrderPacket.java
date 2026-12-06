package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** Consumes one server-issued cargo-transfer confirmation token. */
public record ConfirmCargoTransferOrderPacket(BlockPos terminalPos, UUID token)
    implements CustomPacketPayload {
    public static final Type<ConfirmCargoTransferOrderPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "confirm_cargo_transfer_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        ConfirmCargoTransferOrderPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> {
                buffer.writeBlockPos(packet.terminalPos);
                buffer.writeUUID(packet.token);
            }, buffer -> new ConfirmCargoTransferOrderPacket(
                buffer.readBlockPos(), buffer.readUUID()));

    public ConfirmCargoTransferOrderPacket {
        terminalPos = terminalPos == null ? BlockPos.ZERO
            : terminalPos.immutable();
        token = token == null ? new UUID(0L, 0L) : token;
    }

    @Override
    public Type<ConfirmCargoTransferOrderPacket> type() {
        return TYPE;
    }

    public static void handle(ConfirmCargoTransferOrderPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                CargoTransferOrderService.confirm(player, packet.terminalPos,
                    packet.token);
            }
        });
    }
}
