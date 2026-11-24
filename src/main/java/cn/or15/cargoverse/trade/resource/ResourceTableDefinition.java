package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.content.CargoIdentity;
import cn.or15.cargoverse.cargo.content.CargoKey;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.resources.ResourceLocation;

/** Station quotation terms with typed native identities; stock projection is supplied by implemented media. */
public record ResourceTableDefinition(ResourceLocation id, List<Sale> sales, List<Acquisition> acquisitions) {
    public static final String DIRECTORY = "trade_points/resource_tables";
    public static final int SCHEMA_VERSION = 3;
    public static final int MAX_ENTRIES = 256;
    public static final double MAX_PRICE_MULTIPLIER = 1000.0D;

    public ResourceTableDefinition {
        sales = List.copyOf(sales);
        acquisitions = List.copyOf(acquisitions);
        if (sales.size() > MAX_ENTRIES || acquisitions.size() > MAX_ENTRIES)
            throw new IllegalArgumentException("Too many station quotes");
        catalog(sales, acquisitions);
    }
    public record Sale(String ruleId, CargoIdentity identity, int unitPrice,
                       boolean tracked, int initial, int capacity, int dailyRestock, int minProsperityLevel) {
        public Sale(String ruleId, CargoIdentity identity, int unitPrice, boolean tracked, int initial, int capacity, int dailyRestock) {
            this(ruleId, identity, unitPrice, tracked, initial, capacity, dailyRestock, 0);
        }
        public CargoKey subject() { return identity.typedKey(); }
    }
    public record Acquisition(String ruleId, CargoIdentity identity, int unitPrice, int dailyLimit,
                              int licenseExperiencePerItem, int prosperityExperiencePerItem, int minProsperityLevel) {
        public Acquisition(String ruleId, CargoIdentity identity, int unitPrice, int dailyLimit,
                           int licenseExperiencePerItem, int prosperityExperiencePerItem) {
            this(ruleId, identity, unitPrice, dailyLimit, licenseExperiencePerItem, prosperityExperiencePerItem, 0);
        }
        public CargoKey subject() { return identity.typedKey(); }
    }

    public static ResourceTableDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "station quotes " + id;
        fields(json, Set.of("schema_version", "sales", "acquisitions"), context);
        if (CargoDataJson.requiredInt(json, "schema_version", 1, Integer.MAX_VALUE, context) != SCHEMA_VERSION)
            throw new IllegalArgumentException("Unsupported station quote schema: " + id);
        var sales = new ArrayList<Sale>();
        for (var value : entries(json, "sales")) {
            if (!value.isJsonObject()) throw new IllegalArgumentException("Sale must be an object: " + id);
            var row = value.getAsJsonObject();
            fields(row, Set.of("rule_id", "type", "item", "fluid", "entity", "components", "unit_price", "stock", "min_prosperity_level"), context);
            var stock = CargoDataJson.optionalObject(row, "stock", context);
            fields(stock, Set.of("initial", "capacity", "daily_restock"), context);
            sales.add(new Sale(rule(row, context), CargoQuoteIdentities.decode(row, context), price(row, context), row.has("stock"),
                optionalInt(stock, "initial", context), optionalInt(stock, "capacity", context),
                optionalInt(stock, "daily_restock", context), optionalInt(row, "min_prosperity_level", context)));
        }
        var acquisitions = new ArrayList<Acquisition>();
        for (var value : entries(json, "acquisitions")) {
            if (!value.isJsonObject()) throw new IllegalArgumentException("Acquisition must be an object: " + id);
            var row = value.getAsJsonObject();
            fields(row, Set.of("rule_id", "type", "item", "fluid", "entity", "components", "unit_price", "daily_limit",
                "license_experience_per_item", "prosperity_experience_per_item", "min_prosperity_level"), context);
            acquisitions.add(new Acquisition(rule(row, context), CargoQuoteIdentities.decode(row, context), price(row, context),
                optionalInt(row, "daily_limit", context), optionalInt(row, "license_experience_per_item", context),
                optionalInt(row, "prosperity_experience_per_item", context), optionalInt(row, "min_prosperity_level", context)));
        }
        return new ResourceTableDefinition(id, sales, acquisitions);
    }
    public ResourceTableDefinition mapIdentities(UnaryOperator<CargoIdentity> mapper) {
        return new ResourceTableDefinition(id, sales.stream().map(row -> new Sale(row.ruleId(), mapper.apply(row.identity()),
            row.unitPrice(), row.tracked(), row.initial(), row.capacity(), row.dailyRestock(), row.minProsperityLevel())).toList(),
            acquisitions.stream().map(row -> new Acquisition(row.ruleId(), mapper.apply(row.identity()), row.unitPrice(),
                row.dailyLimit(), row.licenseExperiencePerItem(), row.prosperityExperiencePerItem(), row.minProsperityLevel())).toList());
    }
    public TradePointResourceCatalog catalog() { return catalog(sales, acquisitions); }
    private static TradePointResourceCatalog catalog(List<Sale> sales, List<Acquisition> acquisitions) {
        sales.forEach(row -> CargoQuoteIdentities.requireStockProjection(row.identity()));
        acquisitions.forEach(row -> CargoQuoteIdentities.requireStockProjection(row.identity()));
        var saleIds = new java.util.HashSet<String>();
        var acquisitionIds = new java.util.HashSet<String>();
        for (var row : sales) if (!saleIds.add(row.ruleId())) throw new IllegalArgumentException("Duplicate sale rule ID");
        for (var row : acquisitions) if (!acquisitionIds.add(row.ruleId())) throw new IllegalArgumentException("Duplicate acquisition rule ID");
        return new TradePointResourceCatalog(sales.stream().map(row -> new TradePointResourceCatalog.SaleEntry(
            row.ruleId(), row.identity().key(), row.tracked(), row.initial(), row.capacity(), row.dailyRestock(), 1, row.unitPrice(), row.minProsperityLevel())).toList(),
            acquisitions.stream().map(row -> new TradePointResourceCatalog.AcquisitionEntry(row.ruleId(), row.identity().key(),
                row.dailyLimit() > 0, row.dailyLimit(), 1, row.unitPrice(), row.licenseExperiencePerItem(),
                row.prosperityExperiencePerItem(), row.minProsperityLevel())).toList());
    }
    private static com.google.gson.JsonArray entries(JsonObject json, String name) {
        if (!json.has(name) || !json.get(name).isJsonArray()) throw new IllegalArgumentException("Missing quote list " + name);
        var result = json.getAsJsonArray(name);
        if (result.size() > MAX_ENTRIES) throw new IllegalArgumentException("Too many quotes");
        return result;
    }
    private static String rule(JsonObject row, String context) {
        String value = CargoDataJson.requiredString(row, "rule_id", context);
        if (value.length() > 64 || !value.matches("[a-z0-9_.-]+")) throw new IllegalArgumentException("Invalid quote rule ID");
        return value;
    }
    private static int price(JsonObject row, String context) {
        return CargoDataJson.requiredInt(row, "unit_price", 0, Integer.MAX_VALUE, context);
    }
    private static int optionalInt(JsonObject row, String name, String context) {
        return row.has(name) ? CargoDataJson.requiredInt(row, name, 0, Integer.MAX_VALUE, context) : 0;
    }
    private static void fields(JsonObject json, Set<String> allowed, String context) {
        if (!allowed.containsAll(json.keySet())) throw new IllegalArgumentException("Unknown fields in " + context);
    }
}
