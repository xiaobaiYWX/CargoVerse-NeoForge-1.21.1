package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Resolved supply plans with a stable native denominator for each demand. */
public record TradePointSupplyTable(ResourceLocation id, List<List<Demand>> stages, List<Demand> repeatable) {
    public static final String DIRECTORY = "trade_points/supply_tables";
    public static final int MAX_DEMANDS = 64;

    public TradePointSupplyTable {
        stages = stages.stream().map(TradePointSupplyTable::validate).toList();
        repeatable = repeatable.isEmpty() ? List.of() : validate(repeatable);
        if (stages.isEmpty() || stages.size() > 100) throw new IllegalArgumentException("Expected 1 to 100 supply stages: " + id);
    }

    public List<Demand> demandsAt(int level, boolean affiliated) {
        return level < stages.size() ? stages.get(level) : affiliated ? repeatable : List.of();
    }

    public static Map<ResourceLocation, TradePointSupplyTable> parse(Map<ResourceLocation, JsonElement> source, CargoDataSet data) {
        var tables = new LinkedHashMap<ResourceLocation, TradePointSupplyTable>();
        source.forEach((id, value) -> {
            var json = value.getAsJsonObject();
            String context = "supply table " + id;
            CargoDataJson.requireSchemaVersion(json, context);
            var stages = new ArrayList<List<Demand>>();
            for (var stage : CargoDataJson.optionalArray(json, "stages", context)) {
                if (!stage.isJsonArray()) throw new IllegalArgumentException("Expected a demand array: " + context);
                stages.add(read(stage.getAsJsonArray(), data, context));
            }
            tables.put(id, new TradePointSupplyTable(id, stages,
                read(CargoDataJson.optionalArray(json, "repeatable", context), data, context)));
        });
        return Map.copyOf(tables);
    }

    private static List<Demand> read(JsonArray array, CargoDataSet data, String context) {
        if (array.size() > MAX_DEMANDS) throw new IllegalArgumentException("Too many demands: " + context);
        var demands = new ArrayList<Demand>();
        for (var value : array) {
            var row = value.getAsJsonObject();
            var identity = CargoQuoteIdentities.validate(CargoQuoteIdentities.decode(row, context), data);
            int step = identity instanceof ItemCargoIdentity item ? item.restore(data.registries()).getMaxStackSize()
                : identity.kind().measure().transferStep();
            int operations = CargoDataJson.requiredInt(row, "quantity", 1, Integer.MAX_VALUE / step, context);
            double reputation = row.has("reputation")
                ? CargoDataJson.requiredDouble(row, "reputation", 0, Integer.MAX_VALUE, context) : 0;
            demands.add(new Demand(CargoDataJson.requiredString(row, "id", context), identity.key(),
                step, operations * step, reputation));
        }
        return demands;
    }

    public static List<Demand> validate(List<Demand> demands) {
        if (demands.isEmpty() || demands.size() > MAX_DEMANDS) throw new IllegalArgumentException("Invalid supply demand count");
        Set<String> ids = new HashSet<>();
        Set<ResourceLocation> goods = new HashSet<>();
        for (var demand : demands) {
            if (!ids.add(demand.id()) || !goods.add(demand.cargoGood())) {
                throw new IllegalArgumentException("Duplicate supply demand: " + demand.id());
            }
        }
        return List.copyOf(demands);
    }

    public record Demand(String id, ResourceLocation cargoGood, int operationStep, int target, double reputation) {
        public Demand {
            if (!id.matches("[a-z0-9_.-]{1,64}") || cargoGood == null || operationStep < 1 || target < 1
                || !Double.isFinite(reputation) || reputation < 0 || reputation > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Invalid supply demand: " + id);
            }
        }
    }
}
