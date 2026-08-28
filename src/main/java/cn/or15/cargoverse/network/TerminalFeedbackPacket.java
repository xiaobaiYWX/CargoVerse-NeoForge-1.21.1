package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalFeedbackPacket(String terminal, boolean success, String message,
                                     int transferredUnits) implements CustomPacketPayload {
    public static final String SELL_TERMINAL = "sell";
    public static final String SHIPPING_TERMINAL = "shipping";
    public static final String SHOP_TERMINAL = "shop";
    public static final String CARGO_HANDLING_TERMINAL = "handling";
    public static final String CARGO_LOADING_TERMINAL = "loading";

    public static final Type<TerminalFeedbackPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "terminal_feedback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalFeedbackPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TerminalFeedbackPacket::decode);

    public TerminalFeedbackPacket(String terminal, boolean success, String message) {
        this(terminal, success, message, 0);
    }

    @Override
    public Type<TerminalFeedbackPacket> type() {
        return TYPE;
    }

    public static void encode(TerminalFeedbackPacket packet, FriendlyByteBuf buf) {
        buf.writeUtf(limit(packet.terminal(), 16), 16);
        buf.writeBoolean(packet.success());
        buf.writeUtf(limit(packet.message(), 512), 512);
        buf.writeVarInt(Math.max(0, packet.transferredUnits()));
    }

    public static TerminalFeedbackPacket decode(FriendlyByteBuf buf) {
        return new TerminalFeedbackPacket(buf.readUtf(16), buf.readBoolean(), buf.readUtf(512), buf.readVarInt());
    }

    public static void handle(TerminalFeedbackPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.terminalFeedback(packet.terminal(), packet.success(),
            packet.message(), packet.transferredUnits()));
    }

    private static String limit(String value, int maxLength) {
        String safe = value == null ? "" : value;
        if (safe.length() <= maxLength) {
            return safe;
        }
        return safe.substring(0, Math.max(0, maxLength - 3)) + "...";
    }
}
