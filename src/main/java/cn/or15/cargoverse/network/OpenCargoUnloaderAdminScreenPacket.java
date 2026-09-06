package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the unloader binding editor; scan geometry belongs to locator blocks. */
public record OpenCargoUnloaderAdminScreenPacket(
    BlockPos pos, String tradePointId, String locatorBindings
) implements CustomPacketPayload {
    public static final Type<OpenCargoUnloaderAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_cargo_unloader_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenCargoUnloaderAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenCargoUnloaderAdminScreenPacket::decode);

    public OpenCargoUnloaderAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
        locatorBindings = locatorBindings == null ? "" : locatorBindings;
    }

    @Override public Type<OpenCargoUnloaderAdminScreenPacket> type() { return TYPE; }

    private static void encode(OpenCargoUnloaderAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.locatorBindings,
            CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }

    private static OpenCargoUnloaderAdminScreenPacket decode(FriendlyByteBuf buffer) {
        return new OpenCargoUnloaderAdminScreenPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_BINDING_TEXT_LENGTH));
    }

    public static void handle(OpenCargoUnloaderAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openCargoUnloaderAdminScreen(packet.pos, packet.tradePointId,
                packet.locatorBindings));
    }
}
