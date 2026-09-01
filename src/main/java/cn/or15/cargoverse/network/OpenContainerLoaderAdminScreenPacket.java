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

/** Opens the administrator-only container-loader UUID binding editor. */
public record OpenContainerLoaderAdminScreenPacket(
    BlockPos pos, String tradePointId,
    int scanOffsetX, int scanOffsetY, int scanOffsetZ,
    int scanWidthX, int scanWidthY, int scanWidthZ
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
    }

    @Override
    public Type<OpenContainerLoaderAdminScreenPacket> type() {
        return TYPE;
    }

    private static void encode(OpenContainerLoaderAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeInt(packet.scanOffsetX);
        buffer.writeInt(packet.scanOffsetY);
        buffer.writeInt(packet.scanOffsetZ);
        buffer.writeInt(packet.scanWidthX);
        buffer.writeInt(packet.scanWidthY);
        buffer.writeInt(packet.scanWidthZ);
    }

    private static OpenContainerLoaderAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenContainerLoaderAdminScreenPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH), buffer.readInt(),
            buffer.readInt(), buffer.readInt(), buffer.readInt(),
            buffer.readInt(), buffer.readInt());
    }

    public static void handle(OpenContainerLoaderAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openContainerLoaderAdminScreen(packet.pos, packet.tradePointId,
                packet.scanOffsetX, packet.scanOffsetY, packet.scanOffsetZ,
                packet.scanWidthX, packet.scanWidthY, packet.scanWidthZ));
    }
}
