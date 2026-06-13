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
import java.util.ArrayList;
import java.util.List;

public record CargoInfoResponsePacket(boolean found, List<String> lines) implements CustomPacketPayload {
    public static final Type<CargoInfoResponsePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "cargo_info_response"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CargoInfoResponsePacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), CargoInfoResponsePacket::decode);

    public static CargoInfoResponsePacket empty() {
        return new CargoInfoResponsePacket(false, List.of());
    }

    @Override
    public Type<CargoInfoResponsePacket> type() {
        return TYPE;
    }

    public static void encode(CargoInfoResponsePacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.found());
        buf.writeVarInt(packet.lines().size());
        for (String line : packet.lines()) {
            buf.writeUtf(limit(line, 512), 512);
        }
    }

    public static CargoInfoResponsePacket decode(FriendlyByteBuf buf) {
        boolean found = buf.readBoolean();
        int size = Math.max(0, Math.min(32, buf.readVarInt()));
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            lines.add(buf.readUtf(512));
        }
        return new CargoInfoResponsePacket(found, lines);
    }

    public static void handle(CargoInfoResponsePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                handleClient(packet);
            }
        });
    }

    private static void handleClient(CargoInfoResponsePacket packet) {
        try {
            Class<?> hudClass = Class.forName("cn.or15.vstrade.client.CargoInfoHud");
            Method update = hudClass.getMethod("update", boolean.class, List.class);
            update.invoke(null, packet.found(), packet.lines());
        } catch (ReflectiveOperationException ignored) {
            // Client-only HUD class is intentionally resolved lazily.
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
