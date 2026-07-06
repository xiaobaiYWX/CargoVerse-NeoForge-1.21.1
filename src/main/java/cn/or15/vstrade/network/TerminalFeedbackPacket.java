package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Method;

public record TerminalFeedbackPacket(String terminal, boolean success, String message) implements CustomPacketPayload {
    public static final String BUY_TERMINAL = "buy";
    public static final String SELL_TERMINAL = "sell";
    public static final String SHIPPING_TERMINAL = "shipping";
    public static final String SHOP_TERMINAL = "shop";

    public static final Type<TerminalFeedbackPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "terminal_feedback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalFeedbackPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TerminalFeedbackPacket::decode);

    @Override
    public Type<TerminalFeedbackPacket> type() {
        return TYPE;
    }

    public static void encode(TerminalFeedbackPacket packet, FriendlyByteBuf buf) {
        buf.writeUtf(limit(packet.terminal(), 16), 16);
        buf.writeBoolean(packet.success());
        buf.writeUtf(limit(packet.message(), 512), 512);
    }

    public static TerminalFeedbackPacket decode(FriendlyByteBuf buf) {
        return new TerminalFeedbackPacket(buf.readUtf(16), buf.readBoolean(), buf.readUtf(512));
    }

    public static void handle(TerminalFeedbackPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                handleClient(packet);
            }
        });
    }

    private static void handleClient(TerminalFeedbackPacket packet) {
        try {
            Class<?> clientClass = Class.forName("cn.or15.vstrade.client.screen.TerminalFeedbackClient");
            Method handle = clientClass.getMethod("handle", String.class, boolean.class, String.class);
            handle.invoke(null, packet.terminal(), packet.success(), packet.message());
        } catch (ReflectiveOperationException ignored) {
            // Client-only screen code is intentionally resolved lazily.
        }
    }

    private static String limit(String value, int maxLength) {
        String safe = value == null ? "" : value;
        if (safe.length() <= maxLength) {
            return safe;
        }
        return safe.substring(0, Math.max(0, maxLength - 3)) + "...";
    }
}
