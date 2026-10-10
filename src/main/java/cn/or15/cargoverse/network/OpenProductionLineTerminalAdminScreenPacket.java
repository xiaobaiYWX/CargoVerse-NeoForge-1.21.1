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

/** Opens the admin-only lightweight UUID binding screen. */
public record OpenProductionLineTerminalAdminScreenPacket(BlockPos pos,
                                                           String tradePointId,
                                                           String locatorBindings)
    implements CustomPacketPayload {
    public static final Type<OpenProductionLineTerminalAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_production_line_terminal_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenProductionLineTerminalAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenProductionLineTerminalAdminScreenPacket::decode);

    public OpenProductionLineTerminalAdminScreenPacket {
        tradePointId = TradePointIds.effective(tradePointId);
        locatorBindings = locatorBindings == null ? "" : locatorBindings;
    }

    @Override
    public Type<OpenProductionLineTerminalAdminScreenPacket> type() {
        return TYPE;
    }

    private static void encode(OpenProductionLineTerminalAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.locatorBindings, CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }

    private static OpenProductionLineTerminalAdminScreenPacket decode(FriendlyByteBuf buffer) {
        return new OpenProductionLineTerminalAdminScreenPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_BINDING_TEXT_LENGTH));
    }

    public static void handle(OpenProductionLineTerminalAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openProductionLineTerminalAdminScreen(packet.pos, packet.tradePointId,
                packet.locatorBindings));
    }
}
