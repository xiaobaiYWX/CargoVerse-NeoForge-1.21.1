package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoDataText;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.currency.CurrencyIds;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Immutable, strictly validated definition for one cargo manufacturing platform. */
public record CargoManufacturingPlatformDefinition(
    ResourceLocation id,
    int schemaVersion,
    CargoDataText displayName,
    List<Recipe> recipes
) {
    public static final String DIRECTORY =
        "trade_points/trade_points_subfunctions/cargo_manufacturing_platform_definitions";
    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_RECIPES = 256;

    private static final Set<String> TOP_LEVEL_FIELDS = Set.of(
        "schema_version", "display_name", "recipes");
    private static final Set<String> RECIPE_FIELDS = Set.of(
        "id", "min_prosperity_level", "required_license_level",
        "cargo_container_definition", "currency_cost", "stock_costs");
    private static final Set<String> CURRENCY_FIELDS = Set.of(
        "currency", "amount");
    private static final Set<String> STOCK_FIELDS = Set.of(
        "match_mode", "tags", "amount");
    private static final Set<String> LICENSE_LEVELS = Set.of(
        "S", "M", "L", "X", "XL", "SP");

    public CargoManufacturingPlatformDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        recipes = List.copyOf(recipes);
    }

    public static CargoManufacturingPlatformDefinition fromJson(
        ResourceLocation id,
        JsonObject json,
        CargoDataSet cargo
    ) {
        String context = "cargo manufacturing platform " + id;
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(cargo, "cargo");
        requireOnlyFields(json, TOP_LEVEL_FIELDS, context);
        CargoDataJson.requireSchemaVersion(json, context);
        CargoDataText displayName = CargoDataText.fromJson(
            json.get("display_name"), "display_name", context);

        JsonArray recipeArray = requiredArray(json, "recipes", context);
        if (recipeArray.isEmpty() || recipeArray.size() > MAX_RECIPES) {
            throw new IllegalArgumentException("recipes must contain 1.."
                + MAX_RECIPES + " entries in " + context);
        }
        List<Recipe> recipes = new ArrayList<>();
        Set<String> recipeIds = new HashSet<>();
        for (JsonElement element : recipeArray) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException(
                    "recipes entries must be objects in " + context);
            }
            Recipe recipe = parseRecipe(element.getAsJsonObject(), cargo,
                context);
            if (!recipeIds.add(recipe.id())) {
                throw new IllegalArgumentException("Duplicate recipe ID "
                    + recipe.id() + " in " + context);
            }
            recipes.add(recipe);
        }
        return new CargoManufacturingPlatformDefinition(id, SCHEMA_VERSION,
            displayName, recipes);
    }

    private static Recipe parseRecipe(JsonObject json, CargoDataSet cargo,
                                      String parentContext) {
        String context = parentContext + " recipe";
        requireOnlyFields(json, RECIPE_FIELDS, context);
        String recipeId = CargoDataJson.requiredString(json, "id", context);
        if (!recipeId.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid recipe ID " + recipeId
                + " in " + parentContext);
        }
        context = parentContext + " recipe " + recipeId;
        int prosperity = CargoDataJson.requiredInt(json,
            "min_prosperity_level", 0, Integer.MAX_VALUE, context);
        String license = CargoDataJson.requiredString(json,
            "required_license_level", context).toUpperCase(Locale.ROOT);
        if (!LICENSE_LEVELS.contains(license)) {
            throw new IllegalArgumentException("Unknown license level "
                + license + " in " + context);
        }
        ResourceLocation container = CargoDataJson.requiredResourceLocation(
            json, "cargo_container_definition", context);
        if (cargo.container(container).isEmpty()) {
            throw new IllegalArgumentException("Unknown cargo container "
                + container + " in " + context);
        }
        CurrencyCost currency = parseCurrency(requiredObject(json,
            "currency_cost", context), cargo, context);
        JsonArray stockArray = requiredArray(json, "stock_costs", context);
        if (stockArray.size() > 64) {
            throw new IllegalArgumentException(
                "stock_costs exceeds 64 entries in " + context);
        }
        List<StockCost> stockCosts = new ArrayList<>();
        for (JsonElement element : stockArray) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException(
                    "stock_costs entries must be objects in " + context);
            }
            stockCosts.add(parseStockCost(element.getAsJsonObject(), context));
        }
        return new Recipe(recipeId, prosperity, license, container, currency,
            stockCosts);
    }

    private static CurrencyCost parseCurrency(JsonObject json,
                                              CargoDataSet cargo,
                                              String context) {
        requireOnlyFields(json, CURRENCY_FIELDS, context + " currency_cost");
        ResourceLocation currency = CargoDataJson.requiredResourceLocation(
            json, "currency", context);
        if (!CurrencyIds.VOID_BYTE.equals(currency)) {
            throw new IllegalArgumentException("Unsupported currency " + currency
                + " in " + context);
        }
        return new CurrencyCost(currency, CargoDataJson.requiredDouble(json,
            "amount", 0.0D, 1_000_000_000_000.0D, context));
    }

    private static StockCost parseStockCost(JsonObject json, String context) {
        requireOnlyFields(json, STOCK_FIELDS, context + " stock_cost");
        String rawMode = CargoDataJson.requiredString(json, "match_mode",
            context);
        MatchMode mode = switch (rawMode) {
            case "any" -> MatchMode.ANY;
            case "all" -> MatchMode.ALL;
            default -> throw new IllegalArgumentException("Unknown match_mode "
                + rawMode + " in " + context);
        };
        Set<String> tags = CargoDataJson.stringSet(json, "tags", context);
        if (tags.isEmpty()) {
            throw new IllegalArgumentException(
                "tags must contain at least one entry in " + context);
        }
        for (String tag : tags) {
            if (!tag.matches("[a-z0-9_.-]+")) {
                throw new IllegalArgumentException("Invalid cargo tag " + tag
                    + " in " + context);
            }
        }
        double amount = CargoDataJson.requiredDouble(json, "amount",
            Double.MIN_NORMAL, 1_000_000_000.0D, context);
        return new StockCost(mode, tags, amount);
    }

    private static JsonObject requiredObject(JsonObject json, String field,
                                             String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonObject()) {
            throw new IllegalArgumentException("Expected object " + field
                + " in " + context);
        }
        return value.getAsJsonObject();
    }

    private static JsonArray requiredArray(JsonObject json, String field,
                                           String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonArray()) {
            throw new IllegalArgumentException("Expected array " + field
                + " in " + context);
        }
        return value.getAsJsonArray();
    }

    private static void requireOnlyFields(JsonObject json,
                                          Set<String> allowed,
                                          String context) {
        Set<String> unknown = new LinkedHashSet<>(json.keySet());
        unknown.removeAll(allowed);
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Unknown fields " + unknown
                + " in " + context);
        }
    }

    public record Recipe(
        String id,
        int minProsperityLevel,
        String requiredLicenseLevel,
        ResourceLocation cargoContainerDefinition,
        CurrencyCost currencyCost,
        List<StockCost> stockCosts
    ) {
        public Recipe {
            stockCosts = List.copyOf(stockCosts);
        }
    }

    public record CurrencyCost(ResourceLocation currency, double amount) {
    }

    public record StockCost(MatchMode matchMode, Set<String> tags,
                            double amount) {
        public StockCost {
            tags = Set.copyOf(tags);
        }

        public boolean matches(CargoGoodDefinition good) {
            if (good == null) return false;
            return matchMode == MatchMode.ALL
                ? good.tags().containsAll(tags)
                : tags.stream().anyMatch(good.tags()::contains);
        }
    }

    public enum MatchMode {
        ANY,
        ALL
    }
}
