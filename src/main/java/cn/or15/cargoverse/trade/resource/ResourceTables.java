package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Resource tables compiled atomically against the current cargo-good registry. */
public final class ResourceTables {
    public static final int MAX_TABLES = 4096;
    public static final ResourceTables EMPTY = new ResourceTables(Map.of(), Map.of());
    private final Map<ResourceLocation, ResourceTableDefinition> definitions;
    private final Map<ResourceLocation, TradePointResourceCatalog> catalogs;

    private ResourceTables(Map<ResourceLocation, ResourceTableDefinition> definitions,
                           Map<ResourceLocation, TradePointResourceCatalog> catalogs) {
        this.definitions = Map.copyOf(definitions);
        this.catalogs = Map.copyOf(catalogs);
    }

    public static ResourceTables fromJson(Map<ResourceLocation, JsonElement> source, CargoDataSet goods) {
        if (source.size() > MAX_TABLES) {
            throw new IllegalArgumentException("Too many resource tables: " + source.size());
        }
        Map<ResourceLocation, ResourceTableDefinition> definitions = new LinkedHashMap<>();
        Map<ResourceLocation, TradePointResourceCatalog> catalogs = new LinkedHashMap<>();
        for (var sourceEntry : source.entrySet()) {
            if (!sourceEntry.getValue().isJsonObject())
                throw new IllegalArgumentException("Resource table " + sourceEntry.getKey() + " must be an object");
            ResourceTableDefinition definition = ResourceTableDefinition.fromJson(sourceEntry.getKey(), sourceEntry.getValue().getAsJsonObject());
            var sales = definition.sales().stream().map(rule -> {
                validateGood(goods, definition.id(), rule.cargoGood());
                var inventory = rule.inventory();
                return new TradePointResourceCatalog.SaleEntry(
                    ruleId(rule.cargoGood()), rule.cargoGood(), inventory != null,
                    inventory == null ? 0.0D : inventory.initial(),
                    inventory == null ? 0.0D : inventory.capacity(),
                    inventory == null ? 0.0D : inventory.dailyRestock(),
                    rule.priceMultiplier());
            }).toList();
            var acquisitions = definition.acquisitions().stream().map(rule -> {
                validateGood(goods, definition.id(), rule.cargoGood());
                return new TradePointResourceCatalog.AcquisitionEntry(
                    ruleId(rule.cargoGood()), rule.cargoGood(),
                    rule.dailyLimitEnabled(), rule.dailyLimit(),
                    rule.priceMultiplier());
            }).toList();
            TradePointResourceCatalog catalog = new TradePointResourceCatalog(sales, acquisitions);
            definitions.put(definition.id(), definition);
            catalogs.put(definition.id(), catalog);
        }
        return new ResourceTables(definitions, catalogs);
    }

    public Collection<ResourceTableDefinition> all() { return definitions.values(); }
    public Optional<ResourceTableDefinition> get(ResourceLocation id) { return Optional.ofNullable(definitions.get(id)); }
    public Optional<TradePointResourceCatalog> resolve(ResourceLocation id) { return Optional.ofNullable(catalogs.get(id)); }

    private static void validateGood(CargoDataSet goods,
                                     ResourceLocation table,
                                     ResourceLocation id) {
        var good = goods.good(id).orElseThrow(() ->
            new IllegalArgumentException("Unknown cargo_good " + id
                + " in resource table " + table));
        if (good.cargoClass() == CargoClass.NONE) {
            throw new IllegalArgumentException("Reserved cargo_good " + id
                + " is not tradeable in resource table " + table);
        }
    }

    private static String ruleId(ResourceLocation cargoGood) {
        return cargoGood.getNamespace() + "."
            + cargoGood.getPath().replace('/', '.');
    }
}
