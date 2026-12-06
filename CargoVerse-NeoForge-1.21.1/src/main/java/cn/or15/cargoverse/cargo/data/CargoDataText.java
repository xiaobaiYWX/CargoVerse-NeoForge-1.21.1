package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/** Immutable JSON representation of a Minecraft text component. */
public final class CargoDataText {
    public static final CargoDataText EMPTY = new CargoDataText(new JsonPrimitive(""));

    private final JsonElement value;

    private CargoDataText(JsonElement value) {
        this.value = value.deepCopy();
    }

    public static CargoDataText fromJson(JsonElement value, String field, String context) {
        if (value == null || value.isJsonNull()) {
            throw new IllegalArgumentException("Missing component field " + field + " in " + context);
        }
        if ((value.isJsonPrimitive() && value.getAsJsonPrimitive().isString())
            || (value.isJsonObject() && !value.getAsJsonObject().isEmpty())
            || (value.isJsonArray() && !value.getAsJsonArray().isEmpty())) {
            return new CargoDataText(value);
        }
        throw new IllegalArgumentException(field + " must be a non-empty Minecraft component in " + context);
    }

    public JsonElement toJson() {
        return this.value.deepCopy();
    }

    public Component toComponent() {
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, this.value).getOrThrow();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof CargoDataText text && this.value.equals(text.value);
    }

    @Override
    public int hashCode() {
        return this.value.hashCode();
    }

    @Override
    public String toString() {
        return this.value.toString();
    }
}
