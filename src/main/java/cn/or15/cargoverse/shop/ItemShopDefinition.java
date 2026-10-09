package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.data.CargoDataText;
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
    public static final int SCHEMA_VERSION = 3;
    public static final int MAX_OFFERS = 256;
    public static final int MAX_STOCK = 1_000_000_000;

    private static final Set<String> TOP_LEVEL_FIELDS = Set.of(
        "schema_version", "display_name", "catalog", "offers");
    private static final Set<String> CATALOG_FIELDS = Set.of(
        "draw_count", "allow_duplicates");
    private static final Set<String> OFFER_FIELDS = Set.of(
        "id", "weight", "unlock_prosperity_level", "result", "price",
        "stock");
    private static final Set<String> RESULT_FIELDS = Set.of(
        "type", "item", "count");
    private static final Set<String> STOCK_FIELDS = Set.of(
        "type", "maximum");

    public ItemShopDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(catalog, "catalog");
        offers = List.copyOf(offers);
    }

    public static ItemShopDefinition fromJson(ResourceLocation id,
                                               JsonObject json) {
        String context = "item shop " + id;
        Objects.requireNonNull(json, "json");
        requireOnlyFields(json, TOP_LEVEL_FIELDS, context);
        int version = CargoDataJson.requiredInt(json, "schema_version", 1,
            Integer.MAX_VALUE, context);
        if (version != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported schema_version "
                + version + " in " + context + "; expected " + SCHEMA_VERSION);
        }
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
            Offer offer = parseOffer(element.getAsJsonObject(), context);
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

    private static Offer parseOffer(JsonObject json, String parentContext) {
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
        double price = CargoDataJson.requiredDouble(json, "price", 0.0D,
            1_000_000_000_000.0D, context);
        Stock stock = parseStock(requiredObject(json, "stock", context),
            context);
        return new Offer(offerId, weight, prosperity, result, price, stock);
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

    private static Stock parseStock(JsonObject json, String context) {
        String nested = context + " stock";
        requireOnlyFields(json, STOCK_FIELDS, nested);
        String type = CargoDataJson.requiredString(json, "type", nested);
        if ("unlimited".equals(type)) {
            if (json.has("maximum")) {
                throw new IllegalArgumentException(
                    "Unlimited stock must not define maximum in " + nested);
            }
            return Stock.unlimitedStock();
        }
        if (!"limited".equals(type)) {
            throw new IllegalArgumentException("Unsupported stock type " + type
                + " in " + nested);
        }
        return Stock.limitedStock(CargoDataJson.requiredInt(json, "maximum", 1,
            MAX_STOCK, nested));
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
                        int unlockProsperityLevel, Result result, double price,
                        Stock stock) {
        public Offer {
            Objects.requireNonNull(result, "result");
            Objects.requireNonNull(stock, "stock");
        }
    }

    public record Result(ResourceLocation item, int count) {
    }

    public record Stock(boolean unlimited, int maximum) {
        public Stock {
            if (unlimited) {
                maximum = 0;
            } else if (maximum <= 0 || maximum > MAX_STOCK) {
                throw new IllegalArgumentException("Invalid finite shop stock "
                    + maximum);
            }
        }

        public static Stock unlimitedStock() {
            return new Stock(true, 0);
        }

        public static Stock limitedStock(int maximum) {
            return new Stock(false, maximum);
        }

        public int remaining(int soldToday) {
            return unlimited ? Integer.MAX_VALUE
                : Math.max(0, maximum - Math.max(0, soldToday));
        }
    }
}
