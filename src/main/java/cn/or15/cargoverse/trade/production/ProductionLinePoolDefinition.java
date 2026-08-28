package cn.or15.cargoverse.trade.production;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record ProductionLinePoolDefinition(ResourceLocation id, int schemaVersion, List<ProductionLineDefinition> lines) {
    public static final int MAX_LINES = 1024;
    public static final String SUBDIRECTORY = "production_line_pools";
    public static final String DIRECTORY = "trade_points/type/" + SUBDIRECTORY;
    private static final Set<String> GROUPS = Set.of("resource", "factory", "market");

    public ProductionLinePoolDefinition {
        String[] parts = id.getPath().split("/", -1);
        if (schemaVersion != 1 || parts.length < 3 || !GROUPS.contains(parts[0])
            || java.util.Arrays.stream(parts).anyMatch(String::isEmpty)) {
            throw new IllegalArgumentException("Production pool requires resource|factory|market/category/name: " + id);
        }
        lines = List.copyOf(lines);
        if (lines.size() > MAX_LINES) throw new IllegalArgumentException("Too many lines in production pool " + id);
        Set<String> ids = new HashSet<>();
        for (ProductionLineDefinition line : lines) {
            if (!ids.add(line.id())) throw new IllegalArgumentException("Duplicate line '" + line.id() + "' in pool " + id);
        }
    }

    public static ProductionLinePoolDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "production line pool " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        List<ProductionLineDefinition> lines = new ArrayList<>();
        for (JsonElement element : ProductionLineDefinition.array(json, "lines", context)) {
            lines.add(ProductionLineDefinition.fromJson(ProductionLineDefinition.object(element, context), context));
        }
        return new ProductionLinePoolDefinition(id, 1, lines);
    }

}
