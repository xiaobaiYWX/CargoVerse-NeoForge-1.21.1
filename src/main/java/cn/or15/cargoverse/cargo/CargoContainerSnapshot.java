package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.trade.CargoClass;

import java.util.List;

/** Immutable equipment facts captured when the container asset is created. */
public record CargoContainerSnapshot(
    String displayName,
    String description,
    String templateId,
    String manufacturerId,
    String sizeClass,
    int dispatchPoints,
    int capacity,
    double emptyMass,
    List<String> allowedCargoClasses,
    List<CargoClassCapacitySnapshot> cargoClassCapacityProfiles,
    String purchaseCurrencyId,
    int purchasePrice
) {
    public static final CargoContainerSnapshot EMPTY = new CargoContainerSnapshot(
        "", "", "", "", CargoLevel.DEFAULT, 1, 0, 0.0D,
        List.of(), List.of(), "", 0);

    public CargoContainerSnapshot {
        displayName = safe(displayName);
        description = description == null ? "" : description;
        templateId = safe(templateId);
        manufacturerId = safe(manufacturerId);
        sizeClass = safe(sizeClass).isBlank() ? CargoLevel.DEFAULT : safe(sizeClass).toUpperCase(java.util.Locale.ROOT);
        dispatchPoints = Math.max(0, dispatchPoints);
        capacity = Math.max(0, capacity);
        emptyMass = finite(emptyMass);
        allowedCargoClasses = (allowedCargoClasses == null ? List.<String>of()
            : allowedCargoClasses).stream().map(CargoContainerSnapshot::safe)
            .filter(value -> !value.isBlank()).map(CargoClass::from)
            .map(CargoClass::id).distinct().sorted().toList();
        cargoClassCapacityProfiles = cargoClassCapacityProfiles == null ? List.of() : cargoClassCapacityProfiles.stream()
            .filter(value -> value != null && !value.cargoClassId().isBlank())
            .collect(java.util.stream.Collectors.toMap(CargoClassCapacitySnapshot::cargoClassId, value -> value,
                (left, right) -> right, java.util.TreeMap::new)).values().stream().toList();
        purchaseCurrencyId = safe(purchaseCurrencyId);
        purchasePrice = Math.max(0, purchasePrice);
    }

    public boolean supports(String goodId) {
        return cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
            .good(net.minecraft.resources.ResourceLocation.tryParse(goodId))
            .map(option -> supports(option.transport())).orElse(false);
    }

    public boolean supports(cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot transport) {
        return transport != null && (transport.schemaVersion() < 3 || transport.cargoClass() == cn.or15.cargoverse.trade.CargoClass.SOLID)
            && transport.admissionPolicy() != cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.BLOCKED
            && allowedCargoClasses.contains(transport.cargoClass().id());
    }

    public int capacityFor(cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot transport) {
        if (!supports(transport)) return 0;
        return transport.measure().nativeAmount(capacityForForm(transport.cargoClass()));
    }

    /** Fluid capacity is native mB; solid capacity remains groups until an exact item denominator is known. */
    public int capacityForForm(CargoClass form) {
        if (form == null || form == CargoClass.NONE || !allowedCargoClasses.contains(form.id())) return 0;
        int defined = cargoClassCapacityProfiles.stream()
            .filter(value -> value.cargoClassId().equals(form.id()))
            .mapToInt(CargoClassCapacitySnapshot::capacity).findFirst().orElse(capacity);
        return form.current() ? cn.or15.cargoverse.cargo.content.CargoKind.require(form.id()).nativeCapacity(defined) : defined;
    }

    public int capacityFor(String goodId) {
        return cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
            .good(net.minecraft.resources.ResourceLocation.tryParse(goodId))
            .map(option -> capacityFor(option.transport())).orElse(0);
    }

    /** Returns the same immutable equipment snapshot with its resolved base mass. */
    public CargoContainerSnapshot withEmptyMass(double resolvedEmptyMass) {
        return new CargoContainerSnapshot(displayName, description, templateId,
            manufacturerId, sizeClass, dispatchPoints, capacity, resolvedEmptyMass,
            allowedCargoClasses, cargoClassCapacityProfiles, purchaseCurrencyId,
            purchasePrice);
    }

    /** Presentation alias while screens are migrated from the old level label to size class. */
    public String cargoLevel() { return sizeClass; }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
