package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the administrator-only, read-only trade-point UUID viewer. */
public record OpenTradePointInformationCabinetAdminScreenPacket(String tradePointId)
    implements CustomPacketPayload {
    public static final Type<OpenTradePointInformationCabinetAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_trade_point_information_cabinet_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenTradePointInformationCabinetAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenTradePointInformationCabinetAdminScreenPacket::decode);

    public OpenTradePointInformationCabinetAdminScreenPacket {
        tradePointId = TradePointIds.effective(tradePointId);
    }

    @Override
    public Type<OpenTradePointInformationCabinetAdminScreenPacket> type() {
        return TYPE;
    }

    private static void encode(OpenTradePointInformationCabinetAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
    }

    private static OpenTradePointInformationCabinetAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenTradePointInformationCabinetAdminScreenPacket(
            buffer.readUtf(TradePointIds.MAX_LENGTH));
    }

    public static void handle(OpenTradePointInformationCabinetAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openTradePointInformationCabinetAdminScreen(packet.tradePointId));
    }
}
