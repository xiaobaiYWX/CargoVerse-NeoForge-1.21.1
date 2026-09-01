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

/** Opens the administrator-only cargo-unloader configuration editor. */
public record OpenCargoUnloaderAdminScreenPacket(
    BlockPos pos, String tradePointId,
    int scanOffsetX, int scanOffsetY, int scanOffsetZ,
    int scanWidthX, int scanWidthY, int scanWidthZ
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
    }

    @Override
    public Type<OpenCargoUnloaderAdminScreenPacket> type() { return TYPE; }

    private static void encode(OpenCargoUnloaderAdminScreenPacket packet,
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

    private static OpenCargoUnloaderAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenCargoUnloaderAdminScreenPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH), buffer.readInt(),
            buffer.readInt(), buffer.readInt(), buffer.readInt(),
            buffer.readInt(), buffer.readInt());
    }

    public static void handle(OpenCargoUnloaderAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openCargoUnloaderAdminScreen(packet.pos, packet.tradePointId,
                packet.scanOffsetX, packet.scanOffsetY, packet.scanOffsetZ,
                packet.scanWidthX, packet.scanWidthY, packet.scanWidthZ));
    }
}
