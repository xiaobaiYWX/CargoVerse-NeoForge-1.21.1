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

/** Opens the administrator-only item vending machine binding editor. */
public record OpenItemVendingMachineAdminScreenPacket(
    BlockPos pos, String tradePointId
) implements CustomPacketPayload {
    public static final Type<OpenItemVendingMachineAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_item_vending_machine_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenItemVendingMachineAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenItemVendingMachineAdminScreenPacket::decode);

    public OpenItemVendingMachineAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
    }

    @Override
    public Type<OpenItemVendingMachineAdminScreenPacket> type() {
        return TYPE;
    }

    private static void encode(OpenItemVendingMachineAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
    }

    private static OpenItemVendingMachineAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenItemVendingMachineAdminScreenPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH));
    }

    public static void handle(OpenItemVendingMachineAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openItemVendingMachineAdminScreen(packet.pos, packet.tradePointId));
    }
}
