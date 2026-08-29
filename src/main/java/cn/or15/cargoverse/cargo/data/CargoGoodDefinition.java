package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoGood;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

public record CargoGoodDefinition(
    ResourceLocation id,
    int schemaVersion,
    String displayName,
    @Nullable ResourceLocation icon,
    int techLevel,
    Set<String> tags,
    ResourceLocation tradeCurrency,
    double unitMass,
    int baseValue,
    double licenseExperiencePerUnit,
    double prosperityExperiencePerUnit,
    double baseIntegrity,
    List<CargoAffixSpec> transportRequirements
) {
    public CargoGoodDefinition {
        validateDefinitionId(id);
        CargoGoodPresentation.validateIcon(icon);
        if (techLevel < 0) throw new IllegalArgumentException("tech_level must be non-negative in cargo good " + id);
        if (id.toString().length() > CargoGoodCatalog.MAX_TEXT_LENGTH
            || displayName.length() > CargoGoodCatalog.MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Cargo good ID or display_name exceeds text limit: " + id);
        }
        transportRequirements = List.copyOf(transportRequirements);
        tags = Set.copyOf(tags);
    }

    public static CargoGoodDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "cargo good " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        validateDefinitionId(id);
        return new CargoGoodDefinition(
            id,
            CargoDataJson.SCHEMA_VERSION,
            CargoDataJson.requiredString(json, "display_name", context),
            json.has("icon") ? CargoDataJson.requiredResourceLocation(json, "icon", context) : null,
            CargoDataJson.requiredInt(json, "tech_level", 0, Integer.MAX_VALUE, context),
            CargoDataJson.stringSet(json, "tags", context),
            CargoDataJson.requiredResourceLocation(json, "trade_currency", context),
            CargoDataJson.requiredDouble(json, "unit_mass", 0.0D, 1_000_000.0D, context),
            CargoDataJson.requiredInt(json, "base_value", 0, Integer.MAX_VALUE, context),
            CargoDataJson.requiredDouble(json, "license_experience_per_unit", 0.0D, 1_000_000.0D, context),
            CargoDataJson.requiredDouble(json, "prosperity_experience_per_unit", 0.0D, 1_000_000.0D, context),
            CargoDataJson.requiredDouble(json, "base_integrity", Double.MIN_NORMAL, 1_000_000.0D, context),
            CargoDataJson.affixSpecs(json, "transport_requirements", context)
        );
    }

    public CargoClass cargoClass() { return CargoGood.cargoClass(id.toString()); }

    public CargoGoodPresentation presentation() { return new CargoGoodPresentation(displayName, icon); }

    /** Validates ID shape only; unknown classes resolve to NONE without rewriting the good ID. */
    private static void validateDefinitionId(ResourceLocation id) {
        if (id == null || CargoGood.NONE.id().equals(CargoGood.normalize(id.toString()))) {
            throw new IllegalArgumentException("Cargo good ID must include namespace and class/good path: " + id);
        }
        String[] parts = id.getPath().split("/", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Cargo good ID requires exactly class/good, without extra folders: " + id);
        }
    }
}
