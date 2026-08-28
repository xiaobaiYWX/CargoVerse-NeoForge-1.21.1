package cn.or15.cargoverse.trade.production;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import com.google.gson.JsonObject;

import java.util.Objects;
import java.util.Set;

/** ALL means exact tag-set equality, not merely containing all requested tags. */
public record CargoGoodSelector(MatchMode matchMode, Set<String> tags, int minTechLevel, int maxTechLevel) {
    public CargoGoodSelector {
        Objects.requireNonNull(matchMode, "matchMode");
        tags = Set.copyOf(tags);
        if (tags.stream().anyMatch(String::isBlank) || minTechLevel < 0 || maxTechLevel < minTechLevel) {
            throw new IllegalArgumentException("Invalid production input selector tags or technology range");
        }
    }

    public static CargoGoodSelector fromJson(JsonObject json, String context) {
        String mode = json.has("match_mode") ? CargoDataJson.requiredString(json, "match_mode", context) : "all";
        MatchMode matchMode = switch (mode) {
            case "all" -> MatchMode.ALL;
            case "any" -> MatchMode.ANY;
            default -> throw new IllegalArgumentException("Unknown match_mode '" + mode + "' in " + context);
        };
        int min = CargoDataJson.requiredInt(json, "min_tech_level", 0, Integer.MAX_VALUE, context);
        int max = CargoDataJson.requiredInt(json, "max_tech_level", min, Integer.MAX_VALUE, context);
        return new CargoGoodSelector(matchMode, CargoDataJson.stringSet(json, "tags", context), min, max);
    }

    public boolean matches(CargoGoodDefinition good) {
        if (good == null || good.techLevel() < minTechLevel || good.techLevel() > maxTechLevel) return false;
        if (tags.isEmpty()) return true;
        return matchMode == MatchMode.ALL ? tags.equals(good.tags()) : tags.stream().anyMatch(good.tags()::contains);
    }

    public enum MatchMode { ALL, ANY }
}
