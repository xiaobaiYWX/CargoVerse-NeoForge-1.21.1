package cn.or15.cargoverse.trade;

import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Groups station files by filename while retaining the station's registered resource ID. */
public record TradePointFiles(Map<ResourceLocation, JsonElement> definitions,
                              Map<ResourceLocation, JsonElement> trades,
                              Map<ResourceLocation, JsonElement> supplies,
                              Map<ResourceLocation, JsonElement> blueprints) {
    public static final String DIRECTORY = "trade_points/stations";

    public static TradePointFiles fromFiles(Map<ResourceLocation, JsonElement> files) {
        var definitions = new LinkedHashMap<ResourceLocation, JsonElement>();
        var trades = new LinkedHashMap<ResourceLocation, JsonElement>();
        var supplies = new LinkedHashMap<ResourceLocation, JsonElement>();
        var blueprints = new LinkedHashMap<ResourceLocation, JsonElement>();

        files.forEach((file, value) -> {
            String path = file.getPath();
            int separator = path.lastIndexOf('/');
            if (separator < 0) throw new IllegalArgumentException("Missing station directory for " + file);
            ResourceLocation id = file.withPath(path.substring(0, separator));
            var target = switch (path.substring(separator + 1)) {
                case "definition" -> definitions;
                case "trade" -> trades;
                case "supply" -> supplies;
                case "blueprints" -> blueprints;
                default -> throw new IllegalArgumentException("Unknown station file " + file);
            };
            target.put(id, value);
        });

        for (var id : definitions.keySet()) {
            if (!trades.containsKey(id)) throw new IllegalArgumentException("Missing trade.json for " + id);
        }
        for (var contents : List.of(trades, supplies, blueprints)) {
            for (var id : contents.keySet()) {
                if (!definitions.containsKey(id)) throw new IllegalArgumentException("Missing definition.json for " + id);
            }
        }
        return new TradePointFiles(Map.copyOf(definitions), Map.copyOf(trades),
            Map.copyOf(supplies), Map.copyOf(blueprints));
    }
}
