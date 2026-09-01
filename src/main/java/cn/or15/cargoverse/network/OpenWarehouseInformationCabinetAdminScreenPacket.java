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

/** Opens the administrator-only warehouse UUID binding editor. */
public record OpenWarehouseInformationCabinetAdminScreenPacket(
    BlockPos pos, String tradePointId
) implements CustomPacketPayload {
    public static final Type<OpenWarehouseInformationCabinetAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_warehouse_information_cabinet_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenWarehouseInformationCabinetAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenWarehouseInformationCabinetAdminScreenPacket::decode);

    public OpenWarehouseInformationCabinetAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
    }

    @Override
    public Type<OpenWarehouseInformationCabinetAdminScreenPacket> type() {
        return TYPE;
    }

    private static void encode(OpenWarehouseInformationCabinetAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
    }

    private static OpenWarehouseInformationCabinetAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenWarehouseInformationCabinetAdminScreenPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH));
    }

    public static void handle(OpenWarehouseInformationCabinetAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openWarehouseInformationCabinetAdminScreen(
                packet.pos, packet.tradePointId));
    }
}
