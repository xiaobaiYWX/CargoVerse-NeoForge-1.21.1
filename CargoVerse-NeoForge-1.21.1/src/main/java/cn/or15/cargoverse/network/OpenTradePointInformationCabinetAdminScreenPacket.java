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

/** Opens the administrator-only UUID viewer and definition binding editor. */
public record OpenTradePointInformationCabinetAdminScreenPacket(
    BlockPos pos, String tradePointId, String tradePointDefinitionId)
    implements CustomPacketPayload {
    public static final Type<OpenTradePointInformationCabinetAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_trade_point_information_cabinet_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenTradePointInformationCabinetAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenTradePointInformationCabinetAdminScreenPacket::decode);

    public OpenTradePointInformationCabinetAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
        tradePointDefinitionId = normalizeDefinition(tradePointDefinitionId);
    }

    @Override
    public Type<OpenTradePointInformationCabinetAdminScreenPacket> type() {
        return TYPE;
    }

    private static void encode(OpenTradePointInformationCabinetAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.tradePointDefinitionId, 256);
    }

    private static OpenTradePointInformationCabinetAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenTradePointInformationCabinetAdminScreenPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(256));
    }

    public static void handle(OpenTradePointInformationCabinetAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openTradePointInformationCabinetAdminScreen(packet.pos,
                packet.tradePointId, packet.tradePointDefinitionId));
    }

    private static String normalizeDefinition(String value) {
        String normalized = value == null ? "" : value.trim();
        return normalized.length() <= 256 ? normalized
            : normalized.substring(0, 256);
    }
}
