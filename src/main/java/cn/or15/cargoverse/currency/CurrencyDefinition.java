package cn.or15.cargoverse.currency;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record CurrencyDefinition(ResourceLocation id, String displayName, ResourceLocation baseItem, List<Denomination> denominations) {
    public static final int MAX_DENOMINATIONS = 16;
    public static final long MAX_DENOMINATION_VALUE = 1_000_000_000_000L;

    public CurrencyDefinition {
        displayName = displayName == null || displayName.isBlank() ? id.toString() : displayName.trim();
        denominations = denominations == null ? List.of() : denominations.stream()
            .sorted(Comparator.comparingLong(Denomination::value).reversed())
            .toList();
    }

    public static CurrencyDefinition fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation baseItem = ResourceLocation.tryParse(string(json, "base_item", ""));
        if (baseItem == null) {
            throw new IllegalArgumentException("Missing or invalid base_item");
        }
        JsonArray array = json.has("denominations") && json.get("denominations").isJsonArray()
            ? json.getAsJsonArray("denominations")
            : new JsonArray();
        if (array.isEmpty() || array.size() > MAX_DENOMINATIONS) {
            throw new IllegalArgumentException("denominations must contain 1.." + MAX_DENOMINATIONS + " entries");
        }
        List<Denomination> values = new ArrayList<>();
        Set<ResourceLocation> items = new HashSet<>();
        Set<Long> denominationValues = new HashSet<>();
        boolean hasBase = false;
        for (JsonElement element : array) {
            if (!element.isJsonObject()) continue;
            JsonObject row = element.getAsJsonObject();
            ResourceLocation item = ResourceLocation.tryParse(string(row, "item", ""));
            long value = longValue(row, "value", 0L);
            if (item == null || value <= 0L || value > MAX_DENOMINATION_VALUE || !items.add(item) || !denominationValues.add(value)) {
                throw new IllegalArgumentException("Invalid, duplicate item, or duplicate denomination value");
            }
            if (item.equals(baseItem)) {
                if (value != 1L) throw new IllegalArgumentException("base_item denomination value must be 1");
                hasBase = true;
            }
            values.add(new Denomination(item, value));
        }
        if (!hasBase) throw new IllegalArgumentException("denominations must include base_item with value 1");
        List<Denomination> ascending = values.stream().sorted(Comparator.comparingLong(Denomination::value)).toList();
        for (int i = 1; i < ascending.size(); i++) {
            if (ascending.get(i).value() % ascending.get(i - 1).value() != 0L) {
                throw new IllegalArgumentException("denomination values must form an integer multiple chain");
            }
        }
        return new CurrencyDefinition(id, string(json, "display_name", id.toString()), baseItem, values);
    }

    private static String string(JsonObject json, String key, String fallback) {
        return json != null && json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : fallback;
    }

    private static long longValue(JsonObject json, String key, long fallback) {
        try {
            return json != null && json.has(key) ? json.get(key).getAsLong() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    public record Denomination(ResourceLocation item, long value) {
    }
}
