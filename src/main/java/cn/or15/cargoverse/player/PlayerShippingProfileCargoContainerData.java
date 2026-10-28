package cn.or15.cargoverse.player;

import cn.or15.cargoverse.cargo.CargoLevel;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Locale;

/** Server-authored facts needed by one cargo-container archive entry. */
public record PlayerShippingProfileCargoContainerData(
    long containerId,
    String displayName,
    String sizeClass,
    String cargoGoodId,
    boolean located,
    String dimensionId,
    BlockPos position,
    int dispatchPoints,
    int cargoUnits,
    int capacity,
    double emptyMass,
    double totalMass,
    List<String> protectionLevels,
    List<String> cargoProperties,
    List<String> allowedCargoClasses,
    CargoStructurePreviewSnapshot preview
) {
    public static final int MAX_CONTAINERS = 64;
    public static final int MAX_TRAITS = 16;
    public static final int MAX_CARGO_CLASSES = 32;

    public PlayerShippingProfileCargoContainerData {
        containerId = Math.max(0L, containerId);
        displayName = normalize(displayName);
        sizeClass = CargoLevel.normalize(sizeClass);
        cargoGoodId = normalize(cargoGoodId);
        dimensionId = normalize(dimensionId);
        position = position == null ? BlockPos.ZERO : position.immutable();
        dispatchPoints = Math.max(0, dispatchPoints);
        cargoUnits = Math.max(0, cargoUnits);
        capacity = Math.max(0, capacity);
        emptyMass = finite(emptyMass);
        totalMass = finite(totalMass);
        protectionLevels = normalizedList(protectionLevels, MAX_TRAITS);
        cargoProperties = normalizedList(cargoProperties, MAX_TRAITS);
        allowedCargoClasses = normalizedList(allowedCargoClasses,
            MAX_CARGO_CLASSES);
        preview = preview == null ? CargoStructurePreviewSnapshot.EMPTY
            : preview;
    }

    public int directoryOrder() {
        return switch (sizeClass.toUpperCase(Locale.ROOT)) {
            case "S" -> 0;
            case "M" -> 1;
            case "L" -> 2;
            case "X" -> 3;
            case "XL" -> 4;
            default -> 5;
        };
    }

    public String cargoUnit() {
        if(cargoUnits==0 && allowedCargoClasses.equals(List.of("solid"))) return "stack";
        if (allowedCargoClasses.size()==1)
            for (var kind : cn.or15.cargoverse.cargo.content.CargoKind.values())
                if (kind.id().equals(allowedCargoClasses.getFirst())) return kind.unit();
        return cn.or15.cargoverse.cargo.content.CargoSelectors.kind(cargoGoodId).unit();
    }

    private static List<String> normalizedList(List<String> values,
                                               int maximum) {
        if (values == null) return List.of();
        return values.stream().map(
                PlayerShippingProfileCargoContainerData::normalize)
            .filter(value -> !value.isBlank()).distinct().limit(maximum)
            .toList();
    }

    private static String normalize(String value) {
        String safe = value == null ? "" : value.strip();
        return safe.length() <= PlayerShippingProfileViewData.MAX_TEXT_LENGTH
            ? safe : safe.substring(0,
                PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
}
