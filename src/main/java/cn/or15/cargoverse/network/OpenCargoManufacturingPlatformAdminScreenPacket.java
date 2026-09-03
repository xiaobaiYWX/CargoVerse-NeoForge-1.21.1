package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the administrator panel for the cargo manufacturing platform. */
public record OpenCargoManufacturingPlatformAdminScreenPacket(
    BlockPos pos, String tradePointId,
    int spawnOffsetX, int spawnOffsetY, int spawnOffsetZ
) implements CustomPacketPayload {
    public static final Type<OpenCargoManufacturingPlatformAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_cargo_manufacturing_platform_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenCargoManufacturingPlatformAdminScreenPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> encode(packet, buffer),
            OpenCargoManufacturingPlatformAdminScreenPacket::decode);

    public OpenCargoManufacturingPlatformAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
    }

    @Override
    public Type<OpenCargoManufacturingPlatformAdminScreenPacket> type() {
        return TYPE;
    }

    private static void encode(
        OpenCargoManufacturingPlatformAdminScreenPacket packet,
        FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeInt(packet.spawnOffsetX);
        buffer.writeInt(packet.spawnOffsetY);
        buffer.writeInt(packet.spawnOffsetZ);
    }

    private static OpenCargoManufacturingPlatformAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenCargoManufacturingPlatformAdminScreenPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    public static void handle(OpenCargoManufacturingPlatformAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openCargoManufacturingPlatformAdminScreen(packet.pos,
                packet.tradePointId, packet.spawnOffsetX,
                packet.spawnOffsetY, packet.spawnOffsetZ));
    }
}
