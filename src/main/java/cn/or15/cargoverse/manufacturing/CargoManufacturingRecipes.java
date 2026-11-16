package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.*;

import com.google.gson.*;

import net.minecraft.resources.ResourceLocation;

import java.util.*;

/** Container-bound manufacturing recipes, published with the complete cargo data generation. */
public final class CargoManufacturingRecipes {
    public static final String DIRECTORY = "cargo_manufacturing_recipes";
    public static final CargoManufacturingRecipes INSTANCE = new CargoManufacturingRecipes();

    public record Recipe(
            ResourceLocation id,
            ResourceLocation container,
            int duration,
            String license,
            Materials materials,
            CargoManufacturingPlatformDefinition.CurrencyCost blueprintCost,
            ReputationRequirement requiredReputation) {}

    public record ReputationRequirement(ResourceLocation manufacturer, int level) {}

    public record Materials(List<CargoManufacturingPlatformDefinition.ItemCost> itemCosts) {
        public Materials {
            itemCosts = List.copyOf(itemCosts);
        }
    }

    public Recipe get(ResourceLocation id) {
        return id == null
                ? null
                : CargoDataReloadListener.INSTANCE.get().manufacturingRecipe(id).orElse(null);
    }

    public Set<ResourceLocation> ids() {
        return CargoDataReloadListener.INSTANCE.get().manufacturingRecipeIds();
    }

    public static Recipe parse(ResourceLocation id, JsonObject json) {
        if (!json.keySet()
                .equals(
                        Set.of(
                                "schema_version",
                                "container",
                                "duration_ticks",
                                "required_license",
                                "item_costs",
                                "blueprint_cost",
                                "required_reputation")))
            throw new IllegalArgumentException("Invalid manufacturing recipe fields: " + id);
        CargoDataJson.requiredInt(json, "schema_version", 3, 3, id.toString());
        var container = CargoDataJson.requiredResourceLocation(json, "container", id.toString());
        int duration = CargoDataJson.requiredInt(json, "duration_ticks", 20, 72000, id.toString());
        String license = CargoDataJson.requiredString(json, "required_license", id.toString());
        if (!Set.of("S", "M", "L", "X", "XL", "SP").contains(license))
            throw new IllegalArgumentException("Invalid manufacturing license: " + id);
        var costs = CargoManufacturingPlatformDefinition.parseItemCosts(json, id.toString());
        var fee =
                CargoManufacturingPlatformDefinition.parseCurrency(
                        json.getAsJsonObject("blueprint_cost"), id + ".blueprint_cost");
        var reputation = CargoDataJson.optionalObject(json, "required_reputation", id.toString());
        if (!reputation.keySet().equals(Set.of("manufacturer", "level")))
            throw new IllegalArgumentException("Invalid required_reputation fields: " + id);
        var requirement = new ReputationRequirement(
            CargoDataJson.requiredResourceLocation(reputation, "manufacturer", id.toString()),
            CargoDataJson.requiredInt(reputation, "level", 0, Integer.MAX_VALUE, id.toString()));
        return new Recipe(id, container, duration, license, new Materials(costs), fee, requirement);
    }

    private CargoManufacturingRecipes() {}
}
