package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonParser;
import java.util.HashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Registry-backed validation includes Create and Aeronautics' bundled modules. */
@GameTestHolder("cargoverse_transport_model")
@PrefixGameTestTemplate(false)
public final class BuiltinItemTransportGameTests {
    private BuiltinItemTransportGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builtin_item_transport")
    public static void warningDecalsMatchRegisteredConditions(GameTestHelper helper) {
        var blocks=cn.or15.cargoverse.registry.ModBlocks.DECALS;
        var types=cn.or15.cargoverse.cargo.transport.model.TransportTypes.CONDITIONS;
        helper.assertTrue(cn.or15.cargoverse.registry.ModBlocks.WARNING_DECAL_TYPES.size()==types.size(),
            "Warning decals differ from current conditions");
        for(var type:types) {
            var decal=blocks.get("warning_"+type.name());
            helper.assertTrue(decal!=null && cn.or15.cargoverse.cargo.CargoDecalMarkerResolver.isDisplayDecal(decal.get()),
                "Missing warning decal for "+type.id());
            helper.assertTrue(decal.get().asItem()!=net.minecraft.world.item.Items.AIR,
                "Missing warning decal item for "+type.id());
        }
        var marker=cn.or15.cargoverse.registry.ModBlocks.AFFIX_DECAL_MARKER.get().defaultBlockState()
            .setValue(cn.or15.cargoverse.block.StaticDecalBlock.FACING,net.minecraft.core.Direction.WEST);
        var resolved=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(marker,ResourceLocation.parse("cargoverse:decal_warning_keep_dry"));
        helper.assertTrue(resolved.is(blocks.get("warning_keep_dry").get())
            && resolved.getValue(cn.or15.cargoverse.block.StaticDecalBlock.FACING)==net.minecraft.core.Direction.WEST,
            "Condition decal resolution lost artwork or authored direction");
        helper.assertTrue(cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(marker,null).isAir(),
            "Empty display projection is not transparent");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builtin_item_transport")
    public static void itemDecalsResolveIndependentlyOfTheirSharedSolidForm(GameTestHelper helper) {
        var data=CargoDataReloadListener.INSTANCE.get();
        var marker=cn.or15.cargoverse.registry.ModBlocks.CARGO_CLASS_DECAL_MARKER.get().defaultBlockState();
        var cake=data.rules().resolve(ResourceLocation.parse("minecraft:cake"));
        var powder=data.rules().resolve(ResourceLocation.parse("minecraft:gunpowder"));
        helper.assertTrue(cake.cargoClass()==powder.cargoClass(),"Expected same solid form");
        var cakeState=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(marker,cake.decal());
        var powderState=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(marker,powder.decal());
        helper.assertTrue(cakeState.is(cn.or15.cargoverse.registry.ModBlocks.DECALS.get("food").get()),"Cake lost declared decal");
        helper.assertTrue(powderState.is(cn.or15.cargoverse.registry.ModBlocks.DECALS.get("chemical_material").get()),"Gunpowder decal was inferred from form");
        var empty=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(marker,ItemPropertyDefinition.DEFAULT_DECAL);
        helper.assertTrue(empty.is(cn.or15.cargoverse.registry.ModBlocks.DECALS.get("none").get()),"Empty container did not clear decal");
        var markerId=BuiltInRegistries.BLOCK.getKey(marker.getBlock());
        var invalid=cn.or15.cargoverse.cargo.CargoDecalPresentation.resolve(marker,markerId);
        helper.assertTrue(invalid.is(cn.or15.cargoverse.registry.ModBlocks.DECALS.get("none").get()),"Frozen marker reference did not fall back");
        for (var invalidBlock : java.util.List.of(marker.getBlock(),cn.or15.cargoverse.registry.ModBlocks.AFFIX_DECAL_MARKER.get(),net.minecraft.world.level.block.Blocks.STONE)) {
            var invalidJson=JsonParser.parseString("{\"schema_version\":1,\"form\":\"solid\",\"unit_mass\":0.1,\"admission_policy\":\"standard\",\"transport_requirements\":[]}").getAsJsonObject();
            invalidJson.addProperty("decal",BuiltInRegistries.BLOCK.getKey(invalidBlock).toString());
            var candidate=cn.or15.cargoverse.cargo.data.CargoDataSet.fromJson(java.util.Map.of(),java.util.Map.of());
            candidate.setItemProperties(java.util.Map.of(ResourceLocation.parse("minecraft:solid/cake"),invalidJson));
            boolean rejected=false;
            try { candidate.refreshItemProperties(); } catch (IllegalArgumentException expected) { rejected=true; }
            helper.assertTrue(rejected,"Non-artwork block accepted as item decal: "+invalidBlock);
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builtin_item_transport")
    public static void shippedPropertiesResolveToRegisteredItemsAndPublishedRules(GameTestHelper helper) throws Exception {
        // Export observed default stacks for content review, never infer stack sizes from item names.
        var registryReport = new com.google.gson.JsonArray();
        for (var itemId : new java.util.TreeSet<>(BuiltInRegistries.ITEM.keySet())) {
            var item = BuiltInRegistries.ITEM.get(itemId);
            var row = new com.google.gson.JsonObject();
            row.addProperty("id", itemId.toString());
            row.addProperty("max_stack_size", item.getDefaultInstance().getMaxStackSize());
            row.addProperty("block_item", item instanceof net.minecraft.world.item.BlockItem);
            registryReport.add(row);
        }
        var reportPath = java.nio.file.Path.of("../build/reports/transport/item-registry.json");
        java.nio.file.Files.createDirectories(reportPath.getParent());
        java.nio.file.Files.writeString(reportPath,
            new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(registryReport));
        var rules = CargoDataReloadListener.INSTANCE.get().rules();
        var classifications = rules.classifications();
        var resources = helper.getLevel().getServer().getResourceManager();
        var members = new HashSet<ResourceLocation>();
        var classes = new HashSet<CargoClass>();
        for (var entry : resources.listResources(ItemPropertyDefinition.DIRECTORY,
            location -> location.getPath().endsWith(".json")).entrySet()) {
            String path = entry.getKey().getPath();
            var profileId = ResourceLocation.fromNamespaceAndPath(entry.getKey().getNamespace(),
                path.substring(ItemPropertyDefinition.DIRECTORY.length() + 1, path.length() - 5));
            ItemPropertyDefinition property;
            try (var reader = entry.getValue().openAsReader()) {
                var json=JsonParser.parseReader(reader).getAsJsonObject();
                property = ItemPropertyDefinition.fromJson(profileId,json);
                helper.assertTrue(json.get("schema_version").getAsInt()==3,"Old schema: "+profileId);
                int stack=BuiltInRegistries.ITEM.get(property.item()).getDefaultInstance().getMaxStackSize();
                for(var condition:json.getAsJsonObject("transport_conditions").entrySet()) {
                    var parameters=condition.getValue().getAsJsonObject();
                    if(!parameters.has("loss")) continue; // Mechanical events remain indivisible.
                    var loss=parameters.getAsJsonObject("loss");
                    int base=condition.getKey().equals("cargoverse:keep_upright")?200:1200;
                    helper.assertTrue((long)loss.get("amount").getAsInt()*8*base
                        ==(long)stack*loss.get("interval_ticks").getAsInt(),
                        "Native loss no longer matches the reviewed stack rate: "+profileId);
                }
            }
            classes.add(property.form());
            var item = property.item();
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(item) && members.add(item), "Invalid/duplicate cargo item " + item);
            helper.assertTrue(rules.resolve(item).equals(property.snapshot()), "Unpublished or wrong properties for " + item);
            helper.assertTrue(classifications.resolve(item) == property.form(), "Goggle display differs from server rules");
            helper.assertTrue(BuiltInRegistries.BLOCK.get(property.decal()) instanceof cn.or15.cargoverse.block.StaticDecalBlock,
                "Invalid item decal " + property.decal());
        }
        helper.assertTrue(classes.equals(java.util.Set.of(CargoClass.SOLID)) && members.size() == 2321, "Builtin properties did not load");
        helper.assertTrue(rules.classifiedItemCount() == members.size(), "Classified count differs from loaded properties");
        var additions = new java.util.TreeSet<>(BuiltInRegistries.ITEM.keySet());
        additions.removeAll(members);
        additions.remove(ResourceLocation.parse("minecraft:air"));
        helper.assertTrue(additions.isEmpty(),"Registered items missing explicit review: "+additions);
        cn.or15.cargoverse.CargoVerseMod.LOGGER.info(
            "Transport baseline reconciliation: {} explicit IDs, {} registered IDs, new default items: {}",
            members.size(), BuiltInRegistries.ITEM.keySet().size(), additions);
        helper.assertTrue(classifications.resolve(ResourceLocation.parse("minecraft:knowledge_book"))
            == rules.resolve(ResourceLocation.parse("minecraft:knowledge_book")).cargoClass(),
            "Goggle fallback classification differs from server rules");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builtin_item_transport")
    public static void liveRulesKeepIdentityAndContainerProtectionIndependent(GameTestHelper helper) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var rules = data.rules();
        var glass = ResourceLocation.parse("minecraft:glass");
        helper.assertTrue(rules.resolve(glass).cargoClass() == CargoClass.SOLID,
            "Glass fell back to general supplies");
        boolean checked = false;
        for (var container : data.containers()) {
            if (!container.id().getPath().equals("bds/fortress_hd_xl")) continue;
            var protectedGlass = data.good(glass).orElseThrow().transport();
            helper.assertTrue(protectedGlass.properties().impact()!=null, "Protection removed intrinsic fragility");
            helper.assertTrue(protectedGlass.properties().equals(rules.resolve(glass).properties()), "Carrier rewrote intrinsic properties");
            var numeric=cn.or15.cargoverse.cargo.transport.CargoTransportService.rules(container,protectedGlass.properties());
            var result=cn.or15.cargoverse.cargo.transport.model.TransportEvaluator.observeImpact(numeric,
                cn.or15.cargoverse.cargo.transport.model.TransportState.EMPTY,
                new cn.or15.cargoverse.cargo.transport.model.TransportObservation.ImpactEvent(1,12),10);
            helper.assertTrue(result.lostAmount()==0,"Reviewed cushioning did not cover the representative impact");
            var atlas=data.container(ResourceLocation.parse("cargoverse:aui/atlas_sd_s")).orElseThrow();
            var exposed=cn.or15.cargoverse.cargo.transport.model.TransportEvaluator.observeImpact(
                CargoTransportService.rules(atlas,protectedGlass.properties()),cn.or15.cargoverse.cargo.transport.model.TransportState.EMPTY,
                new cn.or15.cargoverse.cargo.transport.model.TransportObservation.ImpactEvent(1,12),10);
            helper.assertTrue(exposed.lostAmount()==1,"Baseline container unexpectedly gained cushioning immunity");
            helper.assertTrue(protectedGlass.unitMass() == rules.resolve(glass).unitMass(), "Protection changed mass");
            checked = true;
            break;
        }
        helper.assertTrue(checked, "No reviewed cushioning container to test");
        helper.assertTrue(rules.resolve(ResourceLocation.parse("cargoverse:terminal_connection_tool")).profileId()
            .equals(ResourceLocation.parse("cargoverse:default")), "Unconfigured item lost its fallback");
        helper.succeed();
    }
}
