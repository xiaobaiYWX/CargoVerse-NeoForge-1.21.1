package cn.or15.cargoverse.manufacturing.builder;

import cn.or15.cargoverse.manufacturing.CargoManufacturingPlatformDefinition;

import com.google.gson.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.*;

/** Independent recipes: blueprints never query a trade point or its prosperity. */
@EventBusSubscriber(modid = "cargoverse")
public final class CargoBuilderRecipes extends SimpleJsonResourceReloadListener {
    public static final CargoBuilderRecipes INSTANCE = new CargoBuilderRecipes();
    private volatile Map<ResourceLocation, Recipe> recipes = Map.of();
    public static final List<String> BUNDLED =
            List.of(
                    "cargoverse:aui/atlas_sd_l",
                    "cargoverse:aui/atlas_sd_m",
                    "cargoverse:aui/atlas_sd_s",
                    "cargoverse:aui/atlas_sd_x",
                    "cargoverse:aui/hermes_mc_l",
                    "cargoverse:aui/hermes_mc_m",
                    "cargoverse:aui/hermes_mc_s",
                    "cargoverse:aui/titan_hd_l",
                    "cargoverse:aui/titan_hd_x",
                    "cargoverse:aui/titan_hd_xl",
                    "cargoverse:aui/vulcan_sd_l",
                    "cargoverse:aui/vulcan_sd_m",
                    "cargoverse:aui/vulcan_sd_x",
                    "cargoverse:bds/bastion_mc_l",
                    "cargoverse:bds/bastion_mc_x",
                    "cargoverse:bds/fortress_hd_xl",
                    "cargoverse:bds/sentinel_mc_m",
                    "cargoverse:bds/sentinel_mc_s",
                    "cargoverse:dmc/boreal_sd_l",
                    "cargoverse:dmc/boreal_sd_m",
                    "cargoverse:dmc/corevault_sd_m",
                    "cargoverse:dmc/corevault_sd_s",
                    "cargoverse:dmc/silo_sd_l",
                    "cargoverse:dmc/silo_sd_x",
                    "cargoverse:dmc/silo_sd_xl",
                    "cargoverse:dmc/titanhaul_hd_x",
                    "cargoverse:dmc/titanhaul_hd_xl",
                    "cargoverse:hec/apollo_sd_l",
                    "cargoverse:hec/apollo_sd_m",
                    "cargoverse:hec/apollo_sd_s",
                    "cargoverse:hec/boreas_hd_l",
                    "cargoverse:hec/boreas_hd_m",
                    "cargoverse:hri/crucible_si_l",
                    "cargoverse:hri/crucible_si_m",
                    "cargoverse:hri/explorer_si_l",
                    "cargoverse:hri/explorer_si_m",
                    "cargoverse:hri/explorer_si_s",
                    "cargoverse:rex/reliquary_lm_m",
                    "cargoverse:rex/reliquary_lm_s",
                    "cargoverse:rex/salvage_lm_l",
                    "cargoverse:rex/salvage_lm_m",
                    "cargoverse:rex/salvage_lm_s",
                    "cargoverse:spl/cargo_mc_l",
                    "cargoverse:spl/cistern_sd_l",
                    "cargoverse:spl/cistern_sd_m",
                    "cargoverse:spl/courier_mc_m",
                    "cargoverse:spl/courier_mc_s",
                    "cargoverse:spl/express_mc_s",
                    "cargoverse:vbs/biopod_sd_l",
                    "cargoverse:vbs/biopod_sd_m",
                    "cargoverse:vbs/biopod_sd_s",
                    "cargoverse:vbs/harvest_lm_l",
                    "cargoverse:vbs/harvest_lm_m",
                    "cargoverse:vbs/harvest_lm_s");

    private CargoBuilderRecipes() {
        super(new Gson(), "cargo_builder_recipes");
    }

    public record Recipe(
            ResourceLocation id,
            ResourceLocation container,
            int duration,
            String license,
            CargoManufacturingPlatformDefinition.Recipe materials) {}

    public Recipe get(ResourceLocation id) {
        return id == null ? null : recipes.get(id);
    }

    public Set<ResourceLocation> ids() {
        return recipes.keySet();
    }

    @SubscribeEvent
    public static void reload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> input,
            ResourceManager resources,
            ProfilerFiller profiler) {
        var next = new LinkedHashMap<ResourceLocation, Recipe>();
        try {
            input.forEach(
                    (id, value) -> {
                        var j = value.getAsJsonObject();
                        if (!Set.of(
                                                "schema_version",
                                                "container",
                                                "duration_ticks",
                                                "required_license",
                                                "item_costs")
                                        .equals(j.keySet())
                                || cn.or15.cargoverse.cargo.data.CargoDataJson.requiredInt(
                                                j, "schema_version", 1, 1, id.toString())
                                        != 1)
                            throw new IllegalArgumentException("Invalid builder recipe " + id);
                        int ticks =
                                cn.or15.cargoverse.cargo.data.CargoDataJson.requiredInt(
                                        j, "duration_ticks", 20, 72000, id.toString());
                        if (ticks < 20 || ticks > 72000)
                            throw new IllegalArgumentException("Invalid builder duration");
                        String license = j.get("required_license").getAsString();
                        if (!Set.of("S", "M", "L", "X", "XL", "SP").contains(license))
                            throw new IllegalArgumentException("Invalid license");
                        var costs = new ArrayList<CargoManufacturingPlatformDefinition.ItemCost>();
                        for (var raw : j.getAsJsonArray("item_costs")) {
                            var c = raw.getAsJsonObject();
                            var ing = c.getAsJsonObject("ingredient");
                            if (!c.keySet().equals(Set.of("ingredient", "count"))
                                    || ing.size() != 1
                                    || (!ing.has("item") && !ing.has("tag")))
                                throw new IllegalArgumentException("Invalid ingredient");
                            int count =
                                    cn.or15.cargoverse.cargo.data.CargoDataJson.requiredInt(
                                            c, "count", 1, 4096, id.toString());
                            if (count < 1 || count > 4096)
                                throw new IllegalArgumentException("Invalid cost");
                            var key =
                                    ResourceLocation.parse(
                                            ing.get(ing.has("item") ? "item" : "tag")
                                                    .getAsString());
                            costs.add(
                                    new CargoManufacturingPlatformDefinition.ItemCost(
                                            ing.has("item")
                                                    ? CargoManufacturingPlatformDefinition
                                                            .Ingredient.item(key)
                                                    : CargoManufacturingPlatformDefinition
                                                            .Ingredient.tag(key),
                                            count));
                        }
                        if (costs.isEmpty() || costs.size() > 8)
                            throw new IllegalArgumentException("Invalid costs");
                        var container = ResourceLocation.parse(j.get("container").getAsString());
                        next.put(
                                id,
                                new Recipe(
                                        id,
                                        container,
                                        ticks,
                                        license,
                                        new CargoManufacturingPlatformDefinition.Recipe(
                                                id.getPath().replace('/', '_'),
                                                0,
                                                license,
                                                container,
                                                new CargoManufacturingPlatformDefinition
                                                        .CurrencyCost(
                                                        ResourceLocation.parse(
                                                                "cargoverse:void_byte"),
                                                        0),
                                                List.copyOf(costs))));
                    });
            recipes = Map.copyOf(next);
        } catch (RuntimeException failure) {
            cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                    "Builder recipes rejected; previous generation retained", failure);
        }
    }
}
