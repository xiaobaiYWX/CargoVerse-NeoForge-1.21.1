package cn.or15.cargoverse.shop;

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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Strict data-pack definition consumed by the large item vending machine. */
public record ItemShopDefinition(
    ResourceLocation id,
    int schemaVersion,
    CargoDataText displayName,
    Catalog catalog,
    List<Offer> offers
) {
    public static final String DIRECTORY =
        "trade_points/trade_points_subfunctions/shop_definitions";
    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_OFFERS = 256;

    private static final Set<String> TOP_LEVEL_FIELDS = Set.of(
        "schema_version", "display_name", "catalog", "offers");
    private static final Set<String> CATALOG_FIELDS = Set.of(
        "draw_count", "allow_duplicates");
    private static final Set<String> OFFER_FIELDS = Set.of(
        "id", "weight", "unlock_prosperity_level", "result", "price",
        "output_costs");
    private static final Set<String> RESULT_FIELDS = Set.of(
        "type", "item", "count");
    private static final Set<String> PRICE_FIELDS = Set.of(
        "currency", "amount");
    private static final Set<String> OUTPUT_COST_FIELDS = Set.of(
        "match_mode", "tags", "amount");

    public ItemShopDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(catalog, "catalog");
        offers = List.copyOf(offers);
    }

    public static ItemShopDefinition fromJson(ResourceLocation id,
                                              JsonObject json,
                                              CargoDataSet cargo) {
        String context = "item shop " + id;
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(cargo, "cargo");
        requireOnlyFields(json, TOP_LEVEL_FIELDS, context);
        CargoDataJson.requireSchemaVersion(json, context);
        CargoDataText displayName = CargoDataText.fromJson(
            json.get("display_name"), "display_name", context);
        Catalog catalog = parseCatalog(requiredObject(json, "catalog", context),
            context);
        JsonArray offerArray = requiredArray(json, "offers", context);
        if (offerArray.isEmpty() || offerArray.size() > MAX_OFFERS) {
            throw new IllegalArgumentException("offers must contain 1.."
                + MAX_OFFERS + " entries in " + context);
        }
        List<Offer> offers = new ArrayList<>();
        Set<String> offerIds = new HashSet<>();
        for (JsonElement element : offerArray) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException(
                    "offers entries must be objects in " + context);
            }
            Offer offer = parseOffer(element.getAsJsonObject(), cargo, context);
            if (!offerIds.add(offer.id())) {
                throw new IllegalArgumentException("Duplicate offer ID "
                    + offer.id() + " in " + context);
            }
            offers.add(offer);
        }
        return new ItemShopDefinition(id, SCHEMA_VERSION, displayName, catalog,
            offers);
    }

    public List<Offer> resolveSelectedOffers(List<String> selectedOfferIds) {
        if (selectedOfferIds == null || selectedOfferIds.isEmpty()) {
            return List.of();
        }
        Map<String, Offer> indexed = new LinkedHashMap<>();
        offers.forEach(offer -> indexed.put(offer.id(), offer));
        return selectedOfferIds.stream().map(indexed::get)
            .filter(Objects::nonNull).toList();
    }

    private static Catalog parseCatalog(JsonObject json, String context) {
        String nested = context + " catalog";
        requireOnlyFields(json, CATALOG_FIELDS, nested);
        int drawCount = CargoDataJson.requiredInt(json, "draw_count", 0,
            MAX_OFFERS, nested);
        JsonElement duplicates = json.get("allow_duplicates");
        if (duplicates == null || !duplicates.isJsonPrimitive()
            || !duplicates.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(
                "allow_duplicates must be a boolean in " + nested);
        }
        return new Catalog(drawCount, duplicates.getAsBoolean());
    }

    private static Offer parseOffer(JsonObject json, CargoDataSet cargo,
                                    String parentContext) {
        requireOnlyFields(json, OFFER_FIELDS, parentContext + " offer");
        String offerId = CargoDataJson.requiredString(json, "id",
            parentContext + " offer");
        if (!offerId.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid offer ID " + offerId
                + " in " + parentContext);
        }
        String context = parentContext + " offer " + offerId;
        double weight = CargoDataJson.requiredDouble(json, "weight",
            -1_000_000_000.0D, 1_000_000_000.0D, context);
        int prosperity = CargoDataJson.requiredInt(json,
            "unlock_prosperity_level", 0, Integer.MAX_VALUE, context);
        Result result = parseResult(requiredObject(json, "result", context),
            context);
        Price price = parsePrice(requiredObject(json, "price", context), cargo,
            context);
        JsonArray costs = requiredArray(json, "output_costs", context);
        if (costs.size() > 64) {
            throw new IllegalArgumentException(
                "output_costs exceeds 64 entries in " + context);
        }
        List<OutputCost> outputCosts = new ArrayList<>();
        for (JsonElement element : costs) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException(
                    "output_costs entries must be objects in " + context);
            }
            outputCosts.add(parseOutputCost(element.getAsJsonObject(), context));
        }
        return new Offer(offerId, weight, prosperity, result, price,
            outputCosts);
    }

    private static Result parseResult(JsonObject json, String context) {
        String nested = context + " result";
        requireOnlyFields(json, RESULT_FIELDS, nested);
        String type = CargoDataJson.requiredString(json, "type", nested);
        if (!"item".equals(type)) {
            throw new IllegalArgumentException("Unsupported result type " + type
                + " in " + nested);
        }
        ResourceLocation item = CargoDataJson.requiredResourceLocation(json,
            "item", nested);
        int count = CargoDataJson.requiredInt(json, "count", 1,
            Integer.MAX_VALUE, nested);
        return new Result(item, count);
    }

    private static Price parsePrice(JsonObject json, CargoDataSet cargo,
                                    String context) {
        String nested = context + " price";
        requireOnlyFields(json, PRICE_FIELDS, nested);
        ResourceLocation currency = CargoDataJson.requiredResourceLocation(json,
            "currency", nested);
        if (!CurrencyIds.VOID_BYTE.equals(currency)) {
            throw new IllegalArgumentException("Unsupported currency " + currency
                + " in " + nested);
        }
        double amount = CargoDataJson.requiredDouble(json, "amount", 0.0D,
            1_000_000_000_000.0D, nested);
        return new Price(currency, amount);
    }

    private static OutputCost parseOutputCost(JsonObject json,
                                              String context) {
        String nested = context + " output_cost";
        requireOnlyFields(json, OUTPUT_COST_FIELDS, nested);
        String rawMode = CargoDataJson.requiredString(json, "match_mode",
            nested);
        MatchMode mode = switch (rawMode) {
            case "any" -> MatchMode.ANY;
            case "all" -> MatchMode.ALL;
            default -> throw new IllegalArgumentException(
                "Unknown match_mode " + rawMode + " in " + nested);
        };
        Set<String> tags = CargoDataJson.stringSet(json, "tags", nested);
        if (tags.isEmpty()) {
            throw new IllegalArgumentException(
                "tags must contain at least one entry in " + nested);
        }
        for (String tag : tags) {
            if (!tag.matches("[a-z0-9_.-]+")) {
                throw new IllegalArgumentException("Invalid cargo tag " + tag
                    + " in " + nested);
            }
        }
        double amount = CargoDataJson.requiredDouble(json, "amount",
            Double.MIN_NORMAL, 1_000_000_000.0D, nested);
        return new OutputCost(mode, tags, amount);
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

    private static void requireOnlyFields(JsonObject json, Set<String> allowed,
                                          String context) {
        Set<String> unknown = new LinkedHashSet<>(json.keySet());
        unknown.removeAll(allowed);
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Unknown fields " + unknown
                + " in " + context);
        }
    }

    public record Catalog(int drawCount, boolean allowDuplicates) {
    }

    public record Offer(String id, double weight,
                        int unlockProsperityLevel, Result result, Price price,
                        List<OutputCost> outputCosts) {
        public Offer {
            outputCosts = List.copyOf(outputCosts);
        }

        public boolean isEligibleForOutputs(
            List<CargoGoodDefinition> outputGoods) {
            return outputCosts.stream().allMatch(cost -> outputGoods.stream()
                .anyMatch(cost::matches));
        }
    }

    public record Result(ResourceLocation item, int count) {
    }

    public record Price(ResourceLocation currency, double amount) {
    }

    public record OutputCost(MatchMode matchMode, Set<String> tags,
                             double amount) {
        public OutputCost {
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
