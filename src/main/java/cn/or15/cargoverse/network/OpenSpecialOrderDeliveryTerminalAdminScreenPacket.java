package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.locator.CargoLocatorId;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the administrator binding editor for a delivery terminal controller. */
public record OpenSpecialOrderDeliveryTerminalAdminScreenPacket(
    BlockPos pos, String tradePointId, String locatorBindings) implements CustomPacketPayload {
    public static final Type<OpenSpecialOrderDeliveryTerminalAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_special_order_delivery_terminal_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenSpecialOrderDeliveryTerminalAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenSpecialOrderDeliveryTerminalAdminScreenPacket::decode);

    public OpenSpecialOrderDeliveryTerminalAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
        locatorBindings = locatorBindings == null ? "" : locatorBindings;
    }
    @Override public Type<OpenSpecialOrderDeliveryTerminalAdminScreenPacket> type() { return TYPE; }
    private static void encode(OpenSpecialOrderDeliveryTerminalAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.locatorBindings, CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }
    private static OpenSpecialOrderDeliveryTerminalAdminScreenPacket decode(FriendlyByteBuf buffer) {
        return new OpenSpecialOrderDeliveryTerminalAdminScreenPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_BINDING_TEXT_LENGTH));
    }
    public static void handle(OpenSpecialOrderDeliveryTerminalAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openSpecialOrderDeliveryTerminalAdminScreen(packet.pos, packet.tradePointId,
                packet.locatorBindings));
    }
}
