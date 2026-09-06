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

/** Opens the loader binding editor; scan geometry belongs to locator blocks. */
public record OpenContainerLoaderAdminScreenPacket(
    BlockPos pos, String tradePointId, String locatorBindings
) implements CustomPacketPayload {
    public static final Type<OpenContainerLoaderAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_container_loader_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenContainerLoaderAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenContainerLoaderAdminScreenPacket::decode);

    public OpenContainerLoaderAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
        locatorBindings = locatorBindings == null ? "" : locatorBindings;
    }

    @Override public Type<OpenContainerLoaderAdminScreenPacket> type() { return TYPE; }

    private static void encode(OpenContainerLoaderAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.locatorBindings,
            CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }

    private static OpenContainerLoaderAdminScreenPacket decode(FriendlyByteBuf buffer) {
        return new OpenContainerLoaderAdminScreenPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_BINDING_TEXT_LENGTH));
    }

    public static void handle(OpenContainerLoaderAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openContainerLoaderAdminScreen(packet.pos, packet.tradePointId,
                packet.locatorBindings));
    }
}
