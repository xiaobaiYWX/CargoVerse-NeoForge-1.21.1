package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.trade.CargoGood;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Arrays;

public record ShopDefinition(
    ResourceLocation id,
    int[] catalogSizeByLevel,
    List<Commodity> commodities
) {
    private static final int[] DEFAULT_CATALOG_SIZE_BY_LEVEL = {3, 5, 9, 13, 20, 30};

    public ShopDefinition {
        catalogSizeByLevel = catalogSizeByLevel == null || catalogSizeByLevel.length == 0
            ? Arrays.copyOf(DEFAULT_CATALOG_SIZE_BY_LEVEL, DEFAULT_CATALOG_SIZE_BY_LEVEL.length)
            : Arrays.copyOf(catalogSizeByLevel, catalogSizeByLevel.length);
        commodities = commodities == null ? List.of() : List.copyOf(commodities);
    }

    public static ShopDefinition fromJson(ResourceLocation id, JsonObject json) {
        List<Commodity> commodities = new ArrayList<>();
        Set<String> stableIds = new HashSet<>();
        if (json != null && json.has("commodity") && json.get("commodity").isJsonArray()) {
            JsonArray array = json.getAsJsonArray("commodity");
            for (JsonElement element : array) {
                if (element != null && element.isJsonObject()) {
                    Commodity commodity = Commodity.fromJson(element.getAsJsonObject());
                    if (!commodity.id().isBlank()
                        && stableIds.add(commodity.id())
                        && !commodity.itemId().isBlank()
                        && !commodity.currencyId().isBlank()) {
                        commodities.add(commodity);
                    }
                }
            }
        }
        return new ShopDefinition(id, intArray(json, "catalog_size_by_level"), commodities);
    }

    public int catalogSizeForLevel(int prosperityLevel) {
        int index = Math.max(0, Math.min(this.catalogSizeByLevel.length - 1, prosperityLevel));
        return Math.max(0, this.catalogSizeByLevel[index]);
    }

    public void validateGoods(cn.or15.cargoverse.cargo.data.CargoDataSet data) {
        for (Commodity commodity : commodities) {
            if (!CargoGood.NONE.id().equals(commodity.cargoGood())
                && data.good(ResourceLocation.tryParse(commodity.cargoGood())).isEmpty()) {
                throw new com.google.gson.JsonParseException("Unknown cargo good " + commodity.cargoGood()
                    + " referenced by shop " + id + " commodity " + commodity.id());
            }
        }
    }

    private static int[] intArray(JsonObject json, String key) {
        if (json == null || !json.has(key) || !json.get(key).isJsonArray()
            || json.getAsJsonArray(key).isEmpty()) {
            return Arrays.copyOf(DEFAULT_CATALOG_SIZE_BY_LEVEL, DEFAULT_CATALOG_SIZE_BY_LEVEL.length);
        }
        JsonArray array = json.getAsJsonArray(key);
        int[] values = new int[array.size()];
        for (int index = 0; index < values.length; index++) {
            try {
                values[index] = Math.max(0, array.get(index).getAsInt());
            } catch (RuntimeException ignored) {
                values[index] = DEFAULT_CATALOG_SIZE_BY_LEVEL[Math.min(index, DEFAULT_CATALOG_SIZE_BY_LEVEL.length - 1)];
            }
        }
        return values;
    }

    public record Commodity(
        String id,
        String itemId,
        String cargoGood,
        String displayName,
        int count,
        int cargoUnits,
        int price,
        String currencyId,
        String requiredLicense,
        double requiredProsperity,
        int weight
    ) {
        public static Commodity fromJson(JsonObject json) {
            if (json != null && json.has("cargo_type")) {
                throw new com.google.gson.JsonParseException("Removed field cargo_type; use cargo_good");
            }
            String rawGood = string(json, "cargo_good", "");
            String good = CargoGood.normalize(rawGood);
            if (!rawGood.isBlank() && !"none".equals(rawGood) && CargoGood.NONE.id().equals(good)) {
                throw new com.google.gson.JsonParseException("Expected cargo good ID namespace:class/good, got " + rawGood);
            }
            return new Commodity(
                string(json, "id", string(json, "item", "")),
                string(json, "item", ""),
                good,
                string(json, "display_name", ""),
                nonNegativeInt(json, "count", 1, 1),
                nonNegativeInt(json, "cargo_units", 1, 1),
                nonNegativeInt(json, "price", 0, 0),
                string(json, "currency_id", "minecraft:emerald"),
                string(json, "required_license", "S"),
                Math.floor(nonNegativeDouble(json, "required_prosperity", 0.0D)),
                nonNegativeInt(json, "weight", 1, 1)
            );
        }

        private static String string(JsonObject json, String key, String fallback) {
            if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
                return fallback;
            }
            try {
                String value = json.get(key).getAsString();
                return value == null ? fallback : value.trim();
            } catch (RuntimeException ignored) {
                return fallback;
            }
        }

        private static int nonNegativeInt(JsonObject json, String key, int fallback, int min) {
            if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
                return fallback;
            }
            try {
                return Math.max(min, json.get(key).getAsInt());
            } catch (RuntimeException ignored) {
                return fallback;
            }
        }

        private static double nonNegativeDouble(JsonObject json, String key, double fallback) {
            if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
                return fallback;
            }
            try {
                return Math.max(0.0D, json.get(key).getAsDouble());
            } catch (RuntimeException ignored) {
                return fallback;
            }
        }
    }
}
