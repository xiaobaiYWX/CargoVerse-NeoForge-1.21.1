package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.resource.TradePointSupplyTable;
import cn.or15.cargoverse.trade.resource.ResourceTables;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Read facade over the atomically published cargo, resource-table and trade-point definitions. */
public final class TradePointDefinitionReloadListener {
    public static final TradePointDefinitionReloadListener INSTANCE = new TradePointDefinitionReloadListener();
    private TradePointDefinitionReloadListener() {}
    public static Map<ResourceLocation, TradePointDefinition> parseDefinitions(Map<ResourceLocation, JsonElement> resources,
        ResourceTables tables, Map<ResourceLocation, TradePointSupplyTable> supplyTables) {
        Map<ResourceLocation, TradePointDefinition> out = new LinkedHashMap<>();
        resources.forEach((id, json) -> {
            if (json == null || !json.isJsonObject()) throw new IllegalArgumentException("Trade point must be an object: " + id);
            var value = TradePointDefinition.fromJson(id, json.getAsJsonObject());
            var supply = supplyTables.get(id);
            if (supply != null) value = value.withSupplyTable(supply);
            value.validateResourceTable(tables);
            if (value.supplyTable() != null) {
                int max = value.maxProsperityLevel();
                var quotes = tables.get(value.resourceTable()).orElseThrow();
                if (quotes.sales().stream().anyMatch(row -> row.minProsperityLevel() > max)
                    || quotes.acquisitions().stream().anyMatch(row -> row.minProsperityLevel() > max)) {
                    throw new IllegalArgumentException("Unreachable quotation: " + id);
                }
            }
            var registration = value.registration();
            if (value.initialProsperityLevel() > value.maxProsperityLevel()
                || (registration != null && (value.manufacturer() == null
                    || registration.minProsperityLevel() > value.maxProsperityLevel()))) {
                throw new IllegalArgumentException("Invalid prosperity or registration configuration in " + id);
            }
            out.put(id, value);
        });
        return Map.copyOf(out);
    }
    public TradePointDefinition get(String raw) {
        ResourceLocation id = ResourceLocation.tryParse(raw == null || raw.isBlank() ? TradePointIds.DEFAULT : raw.trim());
        if (id == null) id = ResourceLocation.parse(TradePointIds.DEFAULT);
        return CargoDataReloadListener.INSTANCE.snapshot().tradePoints().getOrDefault(id,TradePointDefinition.fallback(id));
    }
    public boolean contains(ResourceLocation id) { return CargoDataReloadListener.INSTANCE.snapshot().tradePoints().containsKey(id); }
    public long revision() { return CargoDataReloadListener.INSTANCE.revision(); }
}
