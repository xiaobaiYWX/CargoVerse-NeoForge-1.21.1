package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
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
        List<CargoGoodDefinition> candidates = goods.goods().stream()
            .sorted(Comparator.comparing(good -> good.id().toString())).toList();
        for (var sourceEntry : source.entrySet()) {
            if (!sourceEntry.getValue().isJsonObject())
                throw new IllegalArgumentException("Resource table " + sourceEntry.getKey() + " must be an object");
            ResourceTableDefinition definition = ResourceTableDefinition.fromJson(sourceEntry.getKey(), sourceEntry.getValue().getAsJsonObject());
            List<TradePointResourceCatalog.SaleEntry> sales = new ArrayList<>();
            for (var rule : definition.sales()) {
                List<CargoGoodDefinition> matches = candidates.stream().filter(rule.selector()::matches).toList();
                if (matches.isEmpty()) throw new IllegalArgumentException("Sale rule " + rule.id() + " in " + definition.id() + " matches no cargo goods");
                matches.forEach(good -> sales.add(new TradePointResourceCatalog.SaleEntry(rule.id(), good.id(), rule.createInventory(),
                    rule.initialAmount(), rule.capacityPerGood(), rule.dailyRestockPerGood(),
                    rule.priceMultiplier())));
            }
            List<TradePointResourceCatalog.AcquisitionEntry> acquisitions = new ArrayList<>();
            for (var rule : definition.acquisitions()) {
                List<CargoGoodDefinition> matches = candidates.stream().filter(rule.selector()::matches).toList();
                if (matches.isEmpty()) throw new IllegalArgumentException("Acquisition rule " + rule.id() + " in " + definition.id() + " matches no cargo goods");
                matches.forEach(good -> acquisitions.add(
                    new TradePointResourceCatalog.AcquisitionEntry(rule.id(),
                        good.id(), rule.dailyLimitEnabled(),
                        rule.dailyLimitPerGood(), rule.priceMultiplier())));
            }
            TradePointResourceCatalog catalog = new TradePointResourceCatalog(sales, acquisitions);
            definitions.put(definition.id(), definition);
            catalogs.put(definition.id(), catalog);
        }
        return new ResourceTables(definitions, catalogs);
    }

    public Collection<ResourceTableDefinition> all() { return definitions.values(); }
    public Optional<ResourceTableDefinition> get(ResourceLocation id) { return Optional.ofNullable(definitions.get(id)); }
    public Optional<TradePointResourceCatalog> resolve(ResourceLocation id) { return Optional.ofNullable(catalogs.get(id)); }
}
