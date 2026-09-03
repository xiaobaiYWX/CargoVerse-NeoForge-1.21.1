package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
    double maxDurability,
    Set<CargoClass> allowedCargoClasses,
    Set<ResourceLocation> specialDesigns,
    List<CargoAffixSpec> designDefects,
    Set<String> tags
) {
    public CargoContainerDefinition {
        displayName = displayName.trim();
        description = description.trim();
        allowedCargoClasses = Set.copyOf(allowedCargoClasses);
        specialDesigns = Set.copyOf(specialDesigns);
        designDefects = List.copyOf(designDefects);
        tags = Set.copyOf(tags);
    }

    public static CargoContainerDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "cargo container " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        if (json.has("base_value")) {
            throw new IllegalArgumentException("Removed cargo container field base_value in " + context
                + "; manufacturing price belongs to cargo_manufacturing_platform currency_cost");
        }
        if (json.has("allowed_cargo")) {
            throw new IllegalArgumentException("Removed cargo container field allowed_cargo in "
                + context + "; use allowed_cargo_classes");
        }
        if (!json.has("allowed_cargo_classes")) {
            throw new IllegalArgumentException(
                "Missing required array field allowed_cargo_classes in " + context);
        }
        Set<ResourceLocation> specialDesigns = CargoDataJson.resourceLocationSet(json, "special_designs", context);
        specialDesigns.forEach(affix -> CargoAffixSpec.requireSupported(affix, context));
        return new CargoContainerDefinition(
            id,
            CargoDataJson.SCHEMA_VERSION,
            CargoDataJson.requiredResourceLocation(json, "template", context),
            CargoDataJson.requiredResourceLocation(json, "manufacturer", context),
            CargoDataJson.requiredString(json, "display_name", context),
            json.has("description") ? CargoDataJson.requiredString(json, "description", context) : "",
            enumValue(SizeClass.class, CargoDataJson.requiredString(json, "size_class", context), "size_class", context),
            CargoDataJson.requiredResourceLocation(json, "trade_currency", context),
            CargoDataJson.requiredInt(json, "dispatch_points", 1, 1_000_000, context),
            CargoDataJson.requiredInt(json, "capacity", 0, Integer.MAX_VALUE, context),
            CargoDataJson.requiredDouble(json, "empty_mass", 0.0D, 1_000_000.0D, context),
            CargoDataJson.requiredDouble(json, "max_durability", Double.MIN_NORMAL, 1_000_000.0D, context),
            cargoClasses(json, context),
            specialDesigns,
            CargoDataJson.affixSpecs(json, "design_defects", context),
            CargoDataJson.stringSet(json, "tags", context)
        );
    }

    public boolean supports(CargoClass cargoClass) {
        return cargoClass != null && this.allowedCargoClasses.contains(cargoClass);
    }

    private static Set<CargoClass> cargoClasses(JsonObject json,
                                                String context) {
        Set<CargoClass> result = new LinkedHashSet<>();
        for (String raw : CargoDataJson.stringSet(json,
            "allowed_cargo_classes", context)) {
            CargoClass cargoClass = CargoClass.from(raw);
            if (cargoClass == CargoClass.NONE && !CargoClass.NONE.id().equals(raw)) {
                throw new IllegalArgumentException("Unknown cargo class " + raw
                    + " in " + context);
            }
            result.add(cargoClass);
        }
        return Set.copyOf(result);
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
