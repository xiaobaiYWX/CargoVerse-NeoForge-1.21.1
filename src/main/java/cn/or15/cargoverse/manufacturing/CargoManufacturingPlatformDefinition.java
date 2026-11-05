package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoDataText;
import cn.or15.cargoverse.currency.CurrencyIds;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Strict v3 listing definition for player-supplied cargo-container manufacturing. */
public record CargoManufacturingPlatformDefinition(
        ResourceLocation id, int schemaVersion, CargoDataText displayName, List<Recipe> recipes) {
    public static final String DIRECTORY =
            "trade_points/trade_points_subfunctions/cargo_manufacturing_platform_definitions";
    public static final int SCHEMA_VERSION = 3;
    public static final int MAX_RECIPES = 256;
    public static final int MAX_ITEM_COSTS = 8;
    public static final int MAX_ITEM_COUNT = 4096;

    private static final Set<String> TOP_LEVEL_FIELDS =
            Set.of("schema_version", "display_name", "recipes");
    private static final Set<String> RECIPE_FIELDS =
            Set.of(
                    "id",
                    "min_prosperity_level",
                    "required_license_level",
                    "cargo_container_definition",
                    "currency_cost");
    private static final Set<String> CURRENCY_FIELDS = Set.of("currency", "amount");
    private static final Set<String> ITEM_COST_FIELDS = Set.of("ingredient", "count");
    private static final Set<String> INGREDIENT_FIELDS = Set.of("item", "tag");
    private static final Set<String> LICENSE_LEVELS = Set.of("S", "M", "L", "X", "XL", "SP");

    public CargoManufacturingPlatformDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        recipes = List.copyOf(recipes);
    }

    public static CargoManufacturingPlatformDefinition fromJson(
            ResourceLocation id, JsonObject json, CargoDataSet cargo) {
        String context = "cargo manufacturing platform " + id;
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(cargo, "cargo");
        requireOnlyFields(json, TOP_LEVEL_FIELDS, context);
        int schemaVersion =
                CargoDataJson.requiredInt(json, "schema_version", 1, Integer.MAX_VALUE, context);
        if (schemaVersion != SCHEMA_VERSION) {
            throw new IllegalArgumentException(
                    "Unsupported schema_version "
                            + schemaVersion
                            + " in "
                            + context
                            + "; expected "
                            + SCHEMA_VERSION
                            + " (v1 stock_costs are not supported)");
        }
        CargoDataText displayName =
                CargoDataText.fromJson(json.get("display_name"), "display_name", context);

        JsonArray recipeArray = requiredArray(json, "recipes", context);
        if (recipeArray.size() > MAX_RECIPES) {
            throw new IllegalArgumentException(
                    "recipes must contain 0.." + MAX_RECIPES + " entries in " + context);
        }
        List<Recipe> recipes = new ArrayList<>();
        Set<String> recipeIds = new HashSet<>();
        Set<ResourceLocation> containerIds = new HashSet<>();
        for (JsonElement element : recipeArray) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException("recipes entries must be objects in " + context);
            }
            Recipe recipe = parseRecipe(element.getAsJsonObject(), cargo, context);
            if (!recipeIds.add(recipe.id())) {
                throw new IllegalArgumentException(
                        "Duplicate recipe ID " + recipe.id() + " in " + context);
            }
            if (!containerIds.add(recipe.cargoContainerDefinition())) {
                throw new IllegalArgumentException(
                        "Duplicate cargo_container_definition "
                                + recipe.cargoContainerDefinition()
                                + " in "
                                + context);
            }
            recipes.add(recipe);
        }
        return new CargoManufacturingPlatformDefinition(id, schemaVersion, displayName, recipes);
    }

    private static Recipe parseRecipe(JsonObject json, CargoDataSet cargo, String parentContext) {
        requireOnlyFields(json, RECIPE_FIELDS, parentContext + " recipe");
        String recipeId = CargoDataJson.requiredString(json, "id", parentContext + " recipe");
        if (!recipeId.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException(
                    "Invalid recipe ID " + recipeId + " in " + parentContext);
        }
        String context = parentContext + " recipe " + recipeId;
        int prosperity =
                CargoDataJson.requiredInt(
                        json, "min_prosperity_level", 0, Integer.MAX_VALUE, context);
        String license =
                CargoDataJson.requiredString(json, "required_license_level", context)
                        .toUpperCase(Locale.ROOT);
        if (!LICENSE_LEVELS.contains(license)) {
            throw new IllegalArgumentException(
                    "Unknown license level " + license + " in " + context);
        }
        ResourceLocation container =
                CargoDataJson.requiredResourceLocation(json, "cargo_container_definition", context);
        if (cargo.container(container).isEmpty()) {
            throw new IllegalArgumentException(
                    "Unknown cargo container " + container + " in " + context);
        }
        CurrencyCost currency =
                parseCurrency(requiredObject(json, "currency_cost", context), context);
        var shared =
                cargo.manufacturingForContainer(container)
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "Missing manufacturing recipe for " + container));
        return new Recipe(
                recipeId, prosperity, license, container, currency, shared.materials().itemCosts());
    }

    public static List<ItemCost> parseItemCosts(JsonObject json, String context) {
        JsonArray itemArray = requiredArray(json, "item_costs", context);
        if (itemArray.isEmpty() || itemArray.size() > MAX_ITEM_COSTS) {
            throw new IllegalArgumentException(
                    "item_costs must contain 1.." + MAX_ITEM_COSTS + " entries in " + context);
        }
        List<ItemCost> itemCosts = new ArrayList<>();
        for (int index = 0; index < itemArray.size(); index++) {
            JsonElement element = itemArray.get(index);
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException(
                        "item_costs entries must be objects in " + context);
            }
            itemCosts.add(parseItemCost(element.getAsJsonObject(), context, index));
        }
        return List.copyOf(itemCosts);
    }

    private static CurrencyCost parseCurrency(JsonObject json, String context) {
        String nested = context + " currency_cost";
        requireOnlyFields(json, CURRENCY_FIELDS, nested);
        ResourceLocation currency =
                CargoDataJson.requiredResourceLocation(json, "currency", nested);
        if (!CurrencyIds.VOID_BYTE.equals(currency)) {
            throw new IllegalArgumentException(
                    "Unsupported currency " + currency + " in " + nested);
        }
        return new CurrencyCost(
                currency, CargoDataJson.requiredInt(json, "amount", 0, Integer.MAX_VALUE, nested));
    }

    private static ItemCost parseItemCost(JsonObject json, String context, int index) {
        String nested = context + " item_costs[" + index + "]";
        requireOnlyFields(json, ITEM_COST_FIELDS, nested);
        Ingredient ingredient = parseIngredient(requiredObject(json, "ingredient", nested), nested);
        int count = CargoDataJson.requiredInt(json, "count", 1, MAX_ITEM_COUNT, nested);
        return new ItemCost(ingredient, count);
    }

    private static Ingredient parseIngredient(JsonObject json, String context) {
        String nested = context + " ingredient";
        requireOnlyFields(json, INGREDIENT_FIELDS, nested);
        boolean hasItem = json.has("item");
        boolean hasTag = json.has("tag");
        if (hasItem == hasTag) {
            throw new IllegalArgumentException(
                    "ingredient must contain exactly one of item or tag in " + nested);
        }
        if (hasItem) {
            ResourceLocation itemId = CargoDataJson.requiredResourceLocation(json, "item", nested);
            return Ingredient.item(itemId);
        }
        ResourceLocation tagId = CargoDataJson.requiredResourceLocation(json, "tag", nested);
        return Ingredient.tag(tagId);
    }

    /** Resolves registry-backed material references during the live data reload. */
    public void validateIngredients() {
        recipes.forEach(CargoManufacturingPlatformDefinition::validateIngredients);
    }

    public static void validateIngredients(Recipe recipe) {
        validateCosts(recipe.itemCosts(), recipe.id());
    }

    public static void validateIngredients(CargoManufacturingRecipes.Materials materials) {
        validateCosts(materials.itemCosts(), "shared");
    }

    private static void validateCosts(List<ItemCost> costs, String recipeId) {
        for (int index = 0; index < costs.size(); index++) {
            Ingredient ingredient = costs.get(index).ingredient();
            String context =
                    "cargo manufacturing recipe "
                            + recipeId
                            + " item_costs["
                            + index
                            + "]";
            if (ingredient.item() != null) {
                ResourceLocation itemId = ingredient.item();
                if (!BuiltInRegistries.ITEM.containsKey(itemId)
                        || !supportedCandidate(BuiltInRegistries.ITEM.get(itemId))) {
                    throw new IllegalArgumentException(
                            "Unknown or unsupported item " + itemId + " in " + context);
                }
            } else if (ingredient.candidates().isEmpty()) {
                throw new IllegalArgumentException(
                        "Unknown, empty, or unsupported item tag "
                                + ingredient.tag()
                                + " in "
                                + context);
            }
        }
    }

    private static boolean supportedCandidate(Item item) {
        return item != null
                && item != Items.AIR
                && !item.hasCraftingRemainingItem(new ItemStack(item));
    }

    private static JsonObject requiredObject(JsonObject json, String field, String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonObject()) {
            throw new IllegalArgumentException("Expected object " + field + " in " + context);
        }
        return value.getAsJsonObject();
    }

    private static JsonArray requiredArray(JsonObject json, String field, String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonArray()) {
            throw new IllegalArgumentException("Expected array " + field + " in " + context);
        }
        return value.getAsJsonArray();
    }

    private static void requireOnlyFields(JsonObject json, Set<String> allowed, String context) {
        Set<String> unknown = new LinkedHashSet<>(json.keySet());
        unknown.removeAll(allowed);
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Unknown fields " + unknown + " in " + context);
        }
    }

    public record Recipe(
            String id,
            int minProsperityLevel,
            String requiredLicenseLevel,
            ResourceLocation cargoContainerDefinition,
            CurrencyCost currencyCost,
            List<ItemCost> itemCosts) {
        public Recipe {
            itemCosts = List.copyOf(itemCosts);
        }
    }

    public record CurrencyCost(ResourceLocation currency, int amount) {}

    public record ItemCost(Ingredient ingredient, int count) {
        public ItemCost {
            Objects.requireNonNull(ingredient, "ingredient");
            if (count < 1 || count > MAX_ITEM_COUNT) {
                throw new IllegalArgumentException("count must be in [1, " + MAX_ITEM_COUNT + "]");
            }
        }
    }

    public record Ingredient(ResourceLocation item, ResourceLocation tag) {
        public Ingredient {
            if ((item == null) == (tag == null)) {
                throw new IllegalArgumentException(
                        "Ingredient must contain exactly one item or tag");
            }
        }

        public static Ingredient item(ResourceLocation id) {
            return new Ingredient(Objects.requireNonNull(id), null);
        }

        public static Ingredient tag(ResourceLocation id) {
            return new Ingredient(null, Objects.requireNonNull(id));
        }

        public boolean matches(net.minecraft.world.item.ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            if (item != null) {
                return item.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            }
            return stack.is(TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag));
        }

        public List<ResourceLocation> candidates() {
            if (item != null) return List.of(item);
            var key = TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag);
            return BuiltInRegistries.ITEM.getTag(key).stream()
                    .flatMap(holders -> holders.stream())
                    .map(holder -> holder.value())
                    .filter(CargoManufacturingPlatformDefinition::supportedCandidate)
                    .map(BuiltInRegistries.ITEM::getKey)
                    .filter(Objects::nonNull)
                    .sorted()
                    .toList();
        }

        public ResourceLocation representative() {
            List<ResourceLocation> values = candidates();
            return values.isEmpty()
                    ? ResourceLocation.withDefaultNamespace("air")
                    : values.getFirst();
        }

        public String displayLabel() {
            return item != null ? item.toString() : "#" + tag;
        }
    }
}
