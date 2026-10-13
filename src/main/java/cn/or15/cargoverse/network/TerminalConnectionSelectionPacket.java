package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Synchronizes the connection tool's transient selected controller. */
public record TerminalConnectionSelectionPacket(boolean selected,
    ResourceLocation dimension, BlockPos corePos)
    implements CustomPacketPayload {
    public static final Type<TerminalConnectionSelectionPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "terminal_connection_selection"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        TerminalConnectionSelectionPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            TerminalConnectionSelectionPacket::decode);

    public static TerminalConnectionSelectionPacket clear() {
        return new TerminalConnectionSelectionPacket(false,
            ResourceLocation.withDefaultNamespace("overworld"), BlockPos.ZERO);
    }

    @Override public Type<TerminalConnectionSelectionPacket> type() {
        return TYPE;
    }

    private static void encode(TerminalConnectionSelectionPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.selected);
        if (!packet.selected) return;
        buffer.writeResourceLocation(packet.dimension);
        buffer.writeBlockPos(packet.corePos);
    }

    private static TerminalConnectionSelectionPacket decode(
        FriendlyByteBuf buffer) {
        if (!buffer.readBoolean()) return clear();
        return new TerminalConnectionSelectionPacket(true,
            buffer.readResourceLocation(), buffer.readBlockPos());
    }

    public static void handle(TerminalConnectionSelectionPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .syncTerminalConnectionSelection(packet));
    }
}
