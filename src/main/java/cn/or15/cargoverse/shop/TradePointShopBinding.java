package cn.or15.cargoverse.shop;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Weighted shop-definition pool bound to one mirrored trade-point id. */
public record TradePointShopBinding(
    ResourceLocation tradePointDefinitionId,
    List<WeightedDefinition> definitionPool
) {
    private static final int MAX_WEIGHT = 1_000_000;

    public TradePointShopBinding {
        definitionPool = definitionPool == null ? List.of() : List.copyOf(definitionPool);
    }

    public static TradePointShopBinding fromJson(ResourceLocation tradePointDefinitionId, JsonObject json) {
        JsonArray array = json != null && json.has("definition_pool") && json.get("definition_pool").isJsonArray()
            ? json.getAsJsonArray("definition_pool")
            : null;
        List<WeightedDefinition> definitions = new ArrayList<>();
        if (array != null) {
            for (JsonElement element : array) {
                if (element == null || !element.isJsonObject()) continue;
                JsonObject row = element.getAsJsonObject();
                ResourceLocation id = ResourceLocation.tryParse(string(row, "id"));
                if (id == null) continue;
                definitions.add(new WeightedDefinition(id, clamp(intValue(row, "weight", 1), 1, MAX_WEIGHT)));
            }
        }
        return new TradePointShopBinding(tradePointDefinitionId, definitions);
    }

    public ResourceLocation select(long seed, Predicate<ResourceLocation> validDefinition) {
        Predicate<ResourceLocation> validator = validDefinition == null ? ignored -> true : validDefinition;
        List<WeightedDefinition> valid = this.definitionPool.stream()
            .filter(entry -> validator.test(entry.id()))
            .toList();
        if (valid.isEmpty()) return null;

        long totalWeight = 0L;
        for (WeightedDefinition entry : valid) {
            totalWeight = totalWeight > Long.MAX_VALUE - entry.weight()
                ? Long.MAX_VALUE
                : totalWeight + entry.weight();
        }
        long roll = Math.floorMod(mix64(seed), Math.max(1L, totalWeight));
        for (WeightedDefinition entry : valid) {
            roll -= entry.weight();
            if (roll < 0L) return entry.id();
        }
        return valid.getLast().id();
    }

    private static String string(JsonObject json, String key) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) return "";
        try {
            return json.get(key).getAsString().trim();
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    private static int intValue(JsonObject json, String key, int fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) return fallback;
        try {
            return json.get(key).getAsInt();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static long mix64(long value) {
        long mixed = value;
        mixed = (mixed ^ (mixed >>> 30)) * 0xbf58476d1ce4e5b9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94d049bb133111ebL;
        return mixed ^ (mixed >>> 31);
    }

    public record WeightedDefinition(ResourceLocation id, int weight) {
        public WeightedDefinition {
            weight = clamp(weight, 1, MAX_WEIGHT);
        }
    }
}
