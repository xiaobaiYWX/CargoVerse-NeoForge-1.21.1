package cn.or15.cargoverse.cargo;

import java.util.List;

/** Immutable equipment facts captured when the container asset is created. */
public record CargoContainerSnapshot(
    String displayName,
    String description,
    String templateId,
    String manufacturerId,
    String sizeClass,
    int maxOwned,
    int capacity,
    double emptyMass,
    double maxDurability,
    int baseValue,
    List<CargoCompatibilitySnapshot> cargoCompatibility,
    String purchaseCurrencyId,
    int purchasePrice
) {
    public static final CargoContainerSnapshot EMPTY = new CargoContainerSnapshot(
        "", "", "", "", CargoLevel.DEFAULT, 1, 0, 0.0D, 0.0D, 0, List.of(), "", 0);

    public CargoContainerSnapshot {
        displayName = safe(displayName);
        description = description == null ? "" : description;
        templateId = safe(templateId);
        manufacturerId = safe(manufacturerId);
        sizeClass = safe(sizeClass).isBlank() ? CargoLevel.DEFAULT : safe(sizeClass).toUpperCase(java.util.Locale.ROOT);
        maxOwned = Math.max(1, maxOwned);
        capacity = Math.max(0, capacity);
        emptyMass = finite(emptyMass);
        maxDurability = finite(maxDurability);
        baseValue = Math.max(0, baseValue);
        cargoCompatibility = cargoCompatibility == null ? List.of() : cargoCompatibility.stream()
            .filter(value -> value != null && !value.goodId().isBlank())
            .collect(java.util.stream.Collectors.toMap(CargoCompatibilitySnapshot::goodId, value -> value,
                (left, right) -> right, java.util.TreeMap::new)).values().stream().toList();
        purchaseCurrencyId = safe(purchaseCurrencyId);
        purchasePrice = Math.max(0, purchasePrice);
    }

    public boolean supports(String goodId) {
        String normalized = safe(goodId);
        return cargoCompatibility.stream().anyMatch(value -> value.goodId().equals(normalized));
    }

    public int capacityFor(String goodId) {
        String normalized = safe(goodId);
        return cargoCompatibility.stream().filter(value -> value.goodId().equals(normalized))
            .mapToInt(CargoCompatibilitySnapshot::capacity).findFirst().orElse(0);
    }

    public List<String> allowedCargoIds() {
        return cargoCompatibility.stream().map(CargoCompatibilitySnapshot::goodId).toList();
    }

    /** Presentation alias while screens are migrated from the old level label to size class. */
    public String cargoLevel() { return sizeClass; }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
