package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public record CargoInfoResponsePacket(boolean found, List<String> lines) implements CustomPacketPayload {
    private static final String TRANSLATION_PREFIX = "\u001FTR\u001F";
    private static final String TRANSLATION_LIST_PREFIX = "\u001FTL\u001F";
    private static final String TRANSLATION_TICKS_PREFIX = "\u001FTT\u001F";
    private static final String SEPARATOR = "\u001F";
    private static final String TRANSLATABLE_ARG_PREFIX = "@@";

    public static final Type<CargoInfoResponsePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "cargo_info_response"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CargoInfoResponsePacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), CargoInfoResponsePacket::decode);

    public static CargoInfoResponsePacket empty() {
        return new CargoInfoResponsePacket(false, List.of());
    }

    public static String tr(String key, Object... args) {
        StringBuilder out = new StringBuilder(TRANSLATION_PREFIX).append(encodePart(key));
        for (Object arg : args) {
            out.append(SEPARATOR).append(encodePart(String.valueOf(arg == null ? "" : arg)));
        }
        return out.toString();
    }

    public static String trList(String key, List<String> itemTranslationKeys) {
        StringBuilder out = new StringBuilder(TRANSLATION_LIST_PREFIX).append(encodePart(key));
        for (String itemKey : itemTranslationKeys == null ? List.<String>of() : itemTranslationKeys) {
            out.append(SEPARATOR).append(encodePart(itemKey));
        }
        return out.toString();
    }

    public static String trTicks(String key, long remainingTicks) {
        return new StringBuilder(TRANSLATION_TICKS_PREFIX)
            .append(encodePart(key))
            .append(SEPARATOR)
            .append(encodePart(String.valueOf(remainingTicks)))
            .toString();
    }

    public static String argKey(String key) {
        return TRANSLATABLE_ARG_PREFIX + key;
    }

    public static boolean isArgKey(String value) {
        return value != null && value.startsWith(TRANSLATABLE_ARG_PREFIX);
    }

    public static String argKeyValue(String value) {
        return isArgKey(value) ? value.substring(TRANSLATABLE_ARG_PREFIX.length()) : value;
    }

    public static boolean isTranslationLine(String line) {
        return line != null && line.startsWith(TRANSLATION_PREFIX);
    }

    public static boolean isTranslationListLine(String line) {
        return line != null && line.startsWith(TRANSLATION_LIST_PREFIX);
    }

    public static boolean isTranslationTicksLine(String line) {
        return line != null && line.startsWith(TRANSLATION_TICKS_PREFIX);
    }

    public static String translationKey(String line) {
        List<String> parts = translationParts(line);
        return parts.isEmpty() ? "" : parts.get(0);
    }

    public static List<String> translationArgs(String line) {
        List<String> parts = translationParts(line);
        return parts.size() <= 1 ? List.of() : parts.subList(1, parts.size());
    }

    public static long translationTicks(String line) {
        List<String> args = translationArgs(line);
        if (args.isEmpty()) {
            return -1L;
        }
        try {
            return Long.parseLong(args.getFirst());
        } catch (NumberFormatException ignored) {
            return -1L;
        }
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
            Class<?> hudClass = Class.forName("cn.or15.cargoverse.client.CargoInfoHud");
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

    private static List<String> translationParts(String line) {
        if (!isTranslationLine(line) && !isTranslationListLine(line) && !isTranslationTicksLine(line)) {
            return List.of();
        }
        int prefixLength = isTranslationLine(line)
            ? TRANSLATION_PREFIX.length()
            : isTranslationListLine(line) ? TRANSLATION_LIST_PREFIX.length() : TRANSLATION_TICKS_PREFIX.length();
        String payload = line.substring(prefixLength);
        String[] rawParts = payload.split(SEPARATOR, -1);
        List<String> out = new ArrayList<>();
        for (String rawPart : rawParts) {
            out.add(decodePart(rawPart));
        }
        return out;
    }

    private static String encodePart(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
    }

    private static String decodePart(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }
}
