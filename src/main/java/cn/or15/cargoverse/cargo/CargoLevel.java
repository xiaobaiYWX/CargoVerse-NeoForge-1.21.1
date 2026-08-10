package cn.or15.cargoverse.cargo;

import java.util.Set;

public final class CargoLevel {
    public static final String DEFAULT = "M";

    private static final Set<String> VALID_LEVELS = Set.of("S", "M", "L", "X", "XL", "SP");

    private CargoLevel() {
    }

    public static String normalize(String value) {
        String normalized = value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT);
        return VALID_LEVELS.contains(normalized) ? normalized : DEFAULT;
    }

    public static boolean isValid(String value) {
        return VALID_LEVELS.contains(value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT));
    }
}
