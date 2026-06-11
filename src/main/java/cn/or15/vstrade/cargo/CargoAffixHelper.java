package cn.or15.vstrade.cargo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class CargoAffixHelper {
    private CargoAffixHelper() {
    }

    public static List<String> parseAffixIds(String raw) {
        Set<String> ids = new LinkedHashSet<>();
        if (raw == null || raw.isBlank()) {
            return List.of();
        }

        for (String token : raw.split("[,\\s]+")) {
            String id = token == null ? "" : token.trim();
            if (!id.isBlank()) {
                ids.add(id);
            }
        }
        return new ArrayList<>(ids);
    }

    public static String serializeAffixIds(List<String> affixIds) {
        if (affixIds == null || affixIds.isEmpty()) {
            return "";
        }
        Set<String> ordered = new LinkedHashSet<>();
        for (String affixId : affixIds) {
            String id = affixId == null ? "" : affixId.trim();
            if (!id.isBlank()) {
                ordered.add(id);
            }
        }
        return String.join(",", ordered);
    }

    public static String mergeAffixIds(String presetAffixesRaw, String taskAffixesRaw) {
        List<String> merged = new ArrayList<>();
        merged.addAll(parseAffixIds(presetAffixesRaw));
        merged.addAll(parseAffixIds(taskAffixesRaw));
        return serializeAffixIds(merged);
    }
}
