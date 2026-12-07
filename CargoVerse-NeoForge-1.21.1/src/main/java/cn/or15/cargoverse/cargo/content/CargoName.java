package cn.or15.cargoverse.cargo.content;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/** Bounded presentation data that retains Minecraft translation keys and custom names. */
public final class CargoName {
    private static final int MAX_JSON_LENGTH = 512;

    private CargoName() {}

    public static String encode(Component name) {
        if (name.equals(Component.empty())) return "";
        // An empty payload lets the client fall back to the cargo selector for oversized names.
        String json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, name)
            .result().map(Object::toString).orElse("");
        return json.length() <= MAX_JSON_LENGTH ? json : "";
    }

    public static Component decode(String json) {
        if (json.isEmpty() || json.length() > MAX_JSON_LENGTH) return Component.empty();
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
            .getOrThrow();
    }

    public static void write(FriendlyByteBuf buffer, Component name) {
        buffer.writeUtf(encode(name), MAX_JSON_LENGTH);
    }

    public static Component read(FriendlyByteBuf buffer) {
        return decode(buffer.readUtf(MAX_JSON_LENGTH));
    }
}
