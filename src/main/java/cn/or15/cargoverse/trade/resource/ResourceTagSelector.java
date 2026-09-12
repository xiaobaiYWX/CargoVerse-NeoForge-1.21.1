package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import com.google.gson.JsonObject;

import java.util.Objects;
import java.util.Set;

/** Selects the concrete goods captured by one resource-table rule. */
public record ResourceTagSelector(MatchMode matchMode, Set<String> tags) {
    public ResourceTagSelector {
        Objects.requireNonNull(matchMode, "matchMode");
        tags = Set.copyOf(tags);
        if (tags.isEmpty() || tags.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("Resource selectors require at least one non-blank tag");
        }
    }

    public static ResourceTagSelector fromJson(JsonObject json, String context) {
        json.keySet().stream()
            .filter(field -> !Set.of("match_mode", "tags").contains(field))
            .findFirst().ifPresent(field -> {
                throw new IllegalArgumentException("Unknown field " + field + " in " + context);
            });
        String rawMode = CargoDataJson.requiredString(json, "match_mode", context);
        MatchMode mode = switch (rawMode) {
            case "any" -> MatchMode.ANY;
            case "all" -> MatchMode.ALL;
            default -> throw new IllegalArgumentException("Unknown match_mode '" + rawMode + "' in " + context);
        };
        return new ResourceTagSelector(mode, CargoDataJson.stringSet(json, "tags", context));
    }

    public boolean matches(CargoGoodDefinition good) {
        if (good == null) return false;
        return matchMode == MatchMode.ALL
            ? good.tags().containsAll(tags)
            : tags.stream().anyMatch(good.tags()::contains);
    }

    public enum MatchMode { ANY, ALL }
}
