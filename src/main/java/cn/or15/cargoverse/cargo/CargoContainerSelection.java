package cn.or15.cargoverse.cargo;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parsing helpers for editable cargo-container resource ID lists. */
public final class CargoContainerSelection {
    private CargoContainerSelection() {}

    public static List<String> parseIds(String raw) {
        Set<String> out = new LinkedHashSet<>();
        for (String token : tokenize(raw)) {
            ResourceLocation id = ResourceLocation.tryParse(token);
            if (id != null) out.add(id.toString());
        }
        return new ArrayList<>(out);
    }

    public static String serializeIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) return "";
        List<String> out = new ArrayList<>();
        for (String value : ids) {
            ResourceLocation id = ResourceLocation.tryParse(value);
            if (id != null) out.add(id.toString());
        }
        return String.join(", ", out);
    }

    public static Map<String, Integer> parseWeights(String raw) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) return out;
        for (String token : raw.split("[,\\n\\r]+")) {
            String[] parts = token.trim().split("=", 2);
            if (parts.length != 2 || ResourceLocation.tryParse(parts[0].trim()) == null) continue;
            try {
                out.put(parts[0].trim(), Math.max(1, Integer.parseInt(parts[1].trim())));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    private static List<String> tokenize(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String token : raw.split("[,\\s]+")) {
            if (!token.isBlank()) out.add(token.trim());
        }
        return out;
    }
}
