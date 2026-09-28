package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.CargoManufacturingOrderService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** Consumes one server-issued manufacturing confirmation token. */
public record ConfirmCargoManufacturingOrderPacket(BlockPos platformPos, UUID token)
    implements CustomPacketPayload {
    public static final Type<ConfirmCargoManufacturingOrderPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "confirm_cargo_manufacturing_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        ConfirmCargoManufacturingOrderPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> {
                buffer.writeBlockPos(packet.platformPos);
                buffer.writeUUID(packet.token);
            }, buffer -> new ConfirmCargoManufacturingOrderPacket(
                buffer.readBlockPos(), buffer.readUUID()));

    public ConfirmCargoManufacturingOrderPacket {
        platformPos = platformPos == null ? BlockPos.ZERO : platformPos.immutable();
        token = token == null ? new UUID(0L, 0L) : token;
    }

    @Override public Type<ConfirmCargoManufacturingOrderPacket> type() { return TYPE; }

    public static void handle(ConfirmCargoManufacturingOrderPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                CargoManufacturingOrderService.confirm(player,
                    packet.platformPos, packet.token);
            }
        });
    }
}
