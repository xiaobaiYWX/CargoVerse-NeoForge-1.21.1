package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public record CargoContainerDefinition(
    ResourceLocation id,
    int schemaVersion,
    ResourceLocation template,
    ResourceLocation manufacturer,
    String displayName,
    String description,
    SizeClass sizeClass,
    ResourceLocation tradeCurrency,
    int dispatchPoints,
    int capacity,
    double emptyMass,
    Set<CargoClass> allowedCargoClasses,
    Map<CargoClass, Double> cargoClassCapacityModifiers,
    Set<ResourceLocation> specialDesigns,
    List<CargoAffixSpec> designDefects,
    Set<String> tags,
    cn.or15.cargoverse.cargo.transport.model.TransportCapabilities transportCapabilities,
    cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.ThermalControl thermalControl
) {
    public CargoContainerDefinition(ResourceLocation id,int schemaVersion,ResourceLocation template,ResourceLocation manufacturer,
        String displayName,String description,SizeClass sizeClass,ResourceLocation tradeCurrency,int dispatchPoints,int capacity,
        double emptyMass,Set<CargoClass> allowedCargoClasses,Map<CargoClass,Double> cargoClassCapacityModifiers,
        Set<ResourceLocation> specialDesigns,List<CargoAffixSpec> designDefects,Set<String> tags) {
        this(id,schemaVersion,template,manufacturer,displayName,description,sizeClass,tradeCurrency,dispatchPoints,capacity,emptyMass,
            allowedCargoClasses,cargoClassCapacityModifiers,specialDesigns,designDefects,tags,
            cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.NONE,null);
    }
    public CargoContainerDefinition {
        displayName = displayName.trim();
        description = description.trim();
        allowedCargoClasses = Set.copyOf(allowedCargoClasses);
        if (allowedCargoClasses.size() != 1) throw new IllegalArgumentException("Container must declare exactly one transport medium: " + id);
        var medium = cn.or15.cargoverse.cargo.content.CargoKind.require(allowedCargoClasses.iterator().next().id());
        medium.nativeCapacity(capacity);
        for (double modifier : cargoClassCapacityModifiers.values()) {
            long adjusted = (long)Math.floor(capacity * modifier);
            if (adjusted > Integer.MAX_VALUE) throw new IllegalArgumentException("Container capacity overflow");
            medium.nativeCapacity((int)adjusted);
        }
        cargoClassCapacityModifiers = Map.copyOf(cargoClassCapacityModifiers);
        specialDesigns = Set.copyOf(specialDesigns);
        designDefects = List.copyOf(designDefects);
        tags = Set.copyOf(tags);
        if (tags.contains("starter") ? dispatchPoints != 0 : dispatchPoints < 1)
            throw new IllegalArgumentException("Only starter containers use zero dispatch points: " + id);
        if (allowedCargoClasses.contains(CargoClass.LIQUID)) transportCapabilities.requireLiquidChamber();
        new cn.or15.cargoverse.cargo.transport.model.TransportSnapshot(1,
            cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE,transportCapabilities,thermalControl,
            cn.or15.cargoverse.cargo.transport.model.TransportCalibration.DEFAULT);
    }

    public static CargoContainerDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "cargo container " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        var fields=Set.of("schema_version","template","manufacturer","display_name","description","size_class","trade_currency",
            "dispatch_points","capacity","empty_mass","allowed_cargo_classes","cargo_class_capacity_modifiers",
            "tags","abilities","living_chamber");
        for (String field : json.keySet()) if (!fields.contains(field))
            throw new IllegalArgumentException("Unknown cargo container field " + field + " in " + context);
        if (!json.has("allowed_cargo_classes")) {
            throw new IllegalArgumentException(
                "Missing required array field allowed_cargo_classes in " + context);
        }
        if (!json.get("allowed_cargo_classes").isJsonArray() || json.getAsJsonArray("allowed_cargo_classes").size() != 1)
            throw new IllegalArgumentException("allowed_cargo_classes must declare exactly one medium in " + context);
        Set<CargoClass> allowedCargoClasses = cargoClasses(json, context);
        Map<CargoClass, Double> capacityModifiers = cargoClassCapacityModifiers(
            json, allowedCargoClasses, context);
        var compiled=json.has("abilities")
            ? cn.or15.cargoverse.cargo.transport.model.TransportConfiguration.abilities(json.get("abilities"), context+".abilities").compile()
            : null;
        return new CargoContainerDefinition(
            id,
            CargoDataJson.SCHEMA_VERSION,
            CargoDataJson.requiredResourceLocation(json, "template", context),
            CargoDataJson.requiredResourceLocation(json, "manufacturer", context),
            CargoDataJson.requiredString(json, "display_name", context),
            json.has("description") ? CargoDataJson.requiredString(json, "description", context) : "",
            enumValue(SizeClass.class, CargoDataJson.requiredString(json, "size_class", context), "size_class", context),
            CargoDataJson.requiredResourceLocation(json, "trade_currency", context),
            CargoDataJson.requiredInt(json, "dispatch_points", 0, 1_000_000, context),
            CargoDataJson.requiredInt(json, "capacity", 0, Integer.MAX_VALUE, context),
            CargoDataJson.requiredDouble(json, "empty_mass", 0.0D, 1_000_000.0D, context),
            allowedCargoClasses,
            capacityModifiers,
            Set.of(),
            List.of(),
            CargoDataJson.stringSet(json, "tags", context),
            compiled == null ? cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.NONE : compiled.capabilities(),
            compiled == null ? null : compiled.thermalControl()
        );
    }

    public boolean supports(CargoClass cargoClass) {
        return cargoClass != null && this.allowedCargoClasses.contains(cargoClass);
    }

    public boolean isStarter() { return tags.contains("starter"); }

    public boolean manufacturable() { return !tags.contains("not_manufacturable"); }

    public double capacityMultiplier(CargoClass cargoClass) {
        return cargoClass == null ? 1.0D
            : cargoClassCapacityModifiers.getOrDefault(cargoClass, 1.0D);
    }

    private static Set<CargoClass> cargoClasses(JsonObject json,
                                                String context) {
        Set<CargoClass> result = new LinkedHashSet<>();
        for (String raw : CargoDataJson.stringSet(json,
            "allowed_cargo_classes", context)) {
            CargoClass cargoClass = CargoClass.require(raw);
            if (!cargoClass.current()) throw new IllegalArgumentException(
                "Historical purpose class is not a current container loading form: " + raw + " in " + context);
            result.add(cargoClass);
        }
        return Set.copyOf(result);
    }

    private static Map<CargoClass, Double> cargoClassCapacityModifiers(
        JsonObject json, Set<CargoClass> allowedCargoClasses, String context) {
        Map<CargoClass, Double> result = new LinkedHashMap<>();
        JsonObject modifiers = CargoDataJson.optionalObject(json,
            "cargo_class_capacity_modifiers", context);
        for (Map.Entry<String, JsonElement> entry : modifiers.entrySet()) {
            CargoClass cargoClass = CargoClass.from(entry.getKey());
            if (cargoClass == CargoClass.NONE) {
                throw new IllegalArgumentException("Unknown or unsupported cargo class "
                    + entry.getKey() + " in cargo_class_capacity_modifiers of " + context);
            }
            if (!allowedCargoClasses.contains(cargoClass)) {
                throw new IllegalArgumentException("cargo_class_capacity_modifiers key "
                    + entry.getKey() + " is not listed in allowed_cargo_classes of " + context);
            }
            if (!entry.getValue().isJsonPrimitive()
                || !entry.getValue().getAsJsonPrimitive().isNumber()) {
                throw new IllegalArgumentException("Capacity multiplier for "
                    + entry.getKey() + " must be a number in " + context);
            }
            double multiplier = entry.getValue().getAsDouble();
            if (!Double.isFinite(multiplier) || multiplier <= 0.0D
                || multiplier > CargoDataJson.MAX_MULTIPLIER) {
                throw new IllegalArgumentException("Capacity multiplier for "
                    + entry.getKey() + " must be finite and in (0, "
                    + CargoDataJson.MAX_MULTIPLIER + "] in " + context);
            }
            result.put(cargoClass, multiplier);
        }
        return Map.copyOf(result);
    }

    private static <T extends Enum<T>> T enumValue(Class<T> type, String raw, String field, String context) {
        try {
            return Enum.valueOf(type, raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown " + field + " " + raw + " in " + context, exception);
        }
    }

    public enum SizeClass {
        S, M, L, X, XL, SP
    }
}
