package cn.or15.cargoverse.trade.structure;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.manufacturing.CargoManufacturingPlatformDefinition;
import cn.or15.cargoverse.manufacturing.CargoManufacturingPlatformDefinitionReloadListener;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointStructureBindingReloadListener;
import cn.or15.cargoverse.trade.resource.ResourceTableDefinition;
import cn.or15.cargoverse.trade.resource.ResourceTables;
import cn.or15.cargoverse.trade.resource.TradePointSupplyTable;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TradePointStructureResourcesTest {
    private static final Path DATA = CargoVerseTestKit.projectRoot()
        .resolve("src/main/resources/data/cargoverse");
    private static final Set<String> INSTANCE_FIELDS = Set.of(
        "InstanceId", "TradePointId", "TradePointDefinitionId", "GeneratedTradePointId",
        "LoadingPointIds", "UnloadingPointIds", "SpawnPointId", "ManuallyBoundTerminals",
        "TradePointInstance", "PendingStructureInstance", "UiTradePointDisplayName",
        "UiProsperityLevel", "UiDailyTradeValue", "UiTicksPerDay", "UiRevision");

    // Full supply identity resolution needs the loaded mod registries and runs in the station GameTests.
    private static Map<ResourceLocation, TradePointDefinition> stationDefinitions() throws IOException {
        var supplyTables = directory(TradePointSupplyTable.DIRECTORY);
        var definitions = new LinkedHashMap<ResourceLocation, TradePointDefinition>();
        directory(TradePointDefinition.DIRECTORY).forEach((id, value) -> {
            var json = value.getAsJsonObject();
            var point = TradePointDefinition.fromJson(id, json);
            var supplyId = ResourceLocation.parse(json.get("supply_table").getAsString());
            assertTrue(supplyTables.containsKey(supplyId), "Missing supply table " + supplyId);
            var supply = supplyTables.get(supplyId).getAsJsonObject();
            assertEquals(5, supply.getAsJsonArray("stages").size());
            assertEquals(point.manufacturer() != null, supply.has("repeatable") && !supply.getAsJsonArray("repeatable").isEmpty());
            definitions.put(id, point);
        });
        return definitions;
    }

    @Test
    void everyFormalStationResolvesItsEconomyAndManufacturingCatalogue() throws IOException {
        var cargo = CargoDataSet.fromJson(
            directory("cargo_containers"), directory("manufacturers"));
        cargo.setManufacturingRecipes(directory("cargo_manufacturing_recipes"));
        var tables = ResourceTables.fromJson(directory(ResourceTableDefinition.DIRECTORY));
        var points = stationDefinitions();
        var manufacturing = CargoManufacturingPlatformDefinitionReloadListener.parseDefinitions(
            directory(CargoManufacturingPlatformDefinition.DIRECTORY), cargo);
        var bindings = TradePointStructureBindingReloadListener.parseDefinitions(
            directory(TradePointStructureBindingReloadListener.DIRECTORY), points);
        assertEquals(26, bindings.size());
        Set<ResourceLocation> stations = new HashSet<>(), models = new HashSet<>();
        Map<ResourceLocation, ResourceLocation> registrationByManufacturer = Map.of(
            ResourceLocation.parse("cargoverse:aui"), ResourceLocation.parse("cargoverse:aui_industry"),
            ResourceLocation.parse("cargoverse:spl"), ResourceLocation.parse("cargoverse:spl_logistics"),
            ResourceLocation.parse("cargoverse:dmc"), ResourceLocation.parse("cargoverse:dmc_mining"),
            ResourceLocation.parse("cargoverse:vbs"), ResourceLocation.parse("cargoverse:oasis_agriculture"),
            ResourceLocation.parse("cargoverse:hec"), ResourceLocation.parse("cargoverse:hec_energy"),
            ResourceLocation.parse("cargoverse:hri"), ResourceLocation.parse("cargoverse:hri_research"),
            ResourceLocation.parse("cargoverse:bds"), ResourceLocation.parse("cargoverse:bds_defense"),
            ResourceLocation.parse("cargoverse:rex"), ResourceLocation.parse("cargoverse:rex_exchange"));
        int recipes = 0, registrationStations = 0, groundStations = 0;
        for (var binding : bindings.values()) {
            if (binding.sourceId().getPath().contains("/test_station/")) continue;
            assertEquals(1, binding.definitions().size());
            var candidate = binding.definitions().getFirst();
            assertEquals(1, candidate.weight());
            assertEquals(binding.sourceId(), candidate.definition());
            assertTrue(stations.add(candidate.definition()), "Duplicate economic binding");
            var point = points.get(candidate.definition());
            assertNotNull(point);
            var quotes = tables.get(point.resourceTable()).orElseThrow();
            assertTrue(quotes.sales().stream().anyMatch(row -> row.minProsperityLevel() == 0));
            assertTrue(quotes.acquisitions().stream().anyMatch(row -> row.minProsperityLevel() == 0));
            if (point.id().getPath().contains("/ground_station/")) {
                groundStations++;
                assertTrue(point.modules().isEmpty(), "Ground stations have no manufacturing or registration service");
                assertFalse(manufacturing.containsKey(point.id()));
                var table = json(resource(ResourceTableDefinition.DIRECTORY, point.resourceTable().toString(), ".json"));
                assertFalse(table.getAsJsonArray("acquisitions").isEmpty());
                for (var value : table.getAsJsonArray("acquisitions")) {
                    var acquisition = value.getAsJsonObject();
                    assertFalse(acquisition.has("prosperity_experience_per_item"));
                    assertFalse(acquisition.has("stock"), "Ground station acquisitions use explicit daily quotas without inventory");
                    assertTrue(acquisition.get("daily_limit").getAsInt() > 0);
                }
                var sales = table.getAsJsonArray("sales");
                assertFalse(sales.isEmpty());
                for (var value : sales) {
                    var sale = value.getAsJsonObject();
                    var inventory = sale.getAsJsonObject("stock");
                    assertNotNull(inventory);
                    assertTrue(inventory.get("initial").getAsDouble() <= inventory.get("capacity").getAsDouble());
                    for (String field : new String[]{"initial", "capacity", "daily_restock"}) {
                        assertEquals(inventory.get(field).getAsInt(), inventory.get(field).getAsDouble(), "Integer cargo quantities");
                    }
                }
                String affiliation = switch (point.id().getPath().substring(point.id().getPath().lastIndexOf('/') + 1)) {
                    case "stratigraphic_sampling_station", "weather_observation_post" -> "cargoverse:hri";
                    case "ruin_clearance_camp" -> "cargoverse:rex";
                    case "route_watchpost" -> "cargoverse:bds";
                    default -> null;
                };
                assertEquals(affiliation == null ? null : ResourceLocation.parse(affiliation),
                    point.manufacturer(), "Ordinary small stations are independently operated");
                continue;
            }
            var module = point.modules().get("cargo_manufacturing_platform");
            assertNotNull(module, point.id().toString());
            assertEquals(1, module.definitionsPool().size());
            assertEquals(point.id(), module.definitionsPool().getFirst().definition());
            var catalogue = manufacturing.get(point.id());
            assertNotNull(catalogue);
            recipes += catalogue.recipes().size();
            catalogue.recipes().forEach(recipe -> models.add(recipe.cargoContainerDefinition()));
            var registration = point.modules().get("registration_point");
            assertNotNull(registration,
                "Every manufacturer-operated sky station must offer registration: "
                    + point.id());
            assertEquals(0, registration.minProsperityLevel());
            assertEquals(1, registration.definitionsPool().size());
            assertEquals(registrationByManufacturer.get(point.manufacturer()),
                registration.definitionsPool().getFirst().definition());
            registrationStations++;
        }
        assertEquals(54, recipes);
        assertEquals(50, models.size());
        assertEquals(8, registrationStations);
        assertEquals(16, groundStations);
        var formal = new HashSet<>(points.keySet());
        formal.removeIf(id -> id.getPath().contains("/test_station/"));
        assertEquals(formal, stations);
    }

    @Test
    void naturalStructuresResolveTemplatesAndRespectTerrainAndHeightLimits() throws IOException {
        Set<String> structures = new HashSet<>(), templates = new HashSet<>();
        for (var binding : directory(TradePointStructureBindingReloadListener.DIRECTORY).values()) {
            String structureId = binding.getAsJsonObject().get("structure").getAsString();
            if (structureId.contains("/test_station/")) continue;
            assertTrue(structures.add(structureId));
            JsonObject structure = json(resource("worldgen/structure", structureId, ".json"));
            assertEquals("minecraft:jigsaw", structure.get("type").getAsString());
            String biomeTag = structure.get("biomes").getAsString();
            assertTrue(biomeTag.startsWith("#cargoverse:trade_sites/"));
            var biomeValues = json(resource("tags/worldgen/biome", biomeTag.substring(1), ".json")).getAsJsonArray("values");
            assertFalse(biomeValues.isEmpty());
            biomeValues.forEach(v -> assertTrue(v.getAsString().startsWith("minecraft:")));
            assertEquals(1, structure.get("size").getAsInt(), "Depth zero drops the root piece in 1.21.1");
            var height = structure.getAsJsonObject("start_height");
            boolean ground = structureId.contains("/ground_station/");
            if (ground) {
                assertEquals("WORLD_SURFACE_WG", structure.get("project_start_to_heightmap").getAsString());
                assertEquals("none", structure.get("terrain_adaptation").getAsString());
                assertEquals(1, height.get("absolute").getAsInt());
                assertTrue(biomeTag.contains("/ground_"));
            } else {
                assertFalse(structure.has("project_start_to_heightmap"));
                assertEquals("none", structure.get("terrain_adaptation").getAsString());
                assertEquals("minecraft:uniform", height.get("type").getAsString());
                assertEquals(192, height.getAsJsonObject("min_inclusive").get("absolute").getAsInt());
                assertEquals(208, height.getAsJsonObject("max_inclusive").get("absolute").getAsInt());
                assertEquals("#cargoverse:trade_sites/sky/" + structureId.substring(structureId.lastIndexOf('/') + 1), biomeTag);
            }
            assertFalse(structure.has("start_jigsaw_name"), "Whole templates have no named connector");
            JsonObject pool = json(resource("worldgen/template_pool", structure.get("start_pool").getAsString(), ".json"));
            assertEquals("minecraft:empty", pool.get("fallback").getAsString());
            assertEquals(ground ? 1 : 3, pool.getAsJsonArray("elements").size());
            for (var variant : pool.getAsJsonArray("elements")) {
            assertEquals(1, variant.getAsJsonObject().get("weight").getAsInt());
            var element = variant.getAsJsonObject().getAsJsonObject("element");
            assertEquals("rigid", element.get("projection").getAsString());
            assertEquals("minecraft:empty", element.get("processors").getAsString());
            String templateId = element.get("location").getAsString();
            assertTrue(templates.add(templateId));
            CompoundTag template = nbt(resource("structure", templateId, ".nbt"));
            var size = template.getList("size", Tag.TAG_INT);
            assertEquals(3, size.size());
            int radius = structure.get("max_distance_from_center").getAsInt();
            assertTrue(radius * 2 + 1 >= Math.max(size.getInt(0), size.getInt(2)));
            int terrainMargin = structure.get("terrain_adaptation").getAsString().equals("none") ? 0 : 12;
            assertTrue(radius + terrainMargin <= 128, "Vanilla's maximum jigsaw range includes terrain margin");
            if (!ground) {
                int highestBlock = height.getAsJsonObject("max_inclusive").get("absolute").getAsInt() - 1 + size.getInt(1) - 1;
                assertTrue(highestBlock < 320);
            }
            }
        }
        assertEquals(40, templates.size());
        Set<String> placed = new HashSet<>();
        var expected = Map.of("sky_platforms", new int[]{8, 312, 80, 56, 15487102},
            "ground_stations", new int[]{16, 54, 56, 32, 15487105});
        var frequencies = Map.of("sky_platforms", 0.75, "ground_stations", 0.75);
        var sets = directory("worldgen/structure_set/trade_points");
        assertEquals(2, sets.size());
        assertFalse(Files.exists(DATA.resolve("worldgen/structure_set/trade_points/land_settlements.json")));
        assertFalse(Files.exists(DATA.resolve("tags/worldgen/biome/trade_sites/overworld_land.json")));
        assertFalse(Files.exists(DATA.resolve("worldgen/structure_set/trade_points/remnant_outposts.json")));
        assertFalse(Files.exists(DATA.resolve("worldgen/structure_set/trade_points/end_frontier.json")));
        assertFalse(Files.exists(DATA.resolve("tags/worldgen/biome/trade_sites/overworld_airspace.json")));
        assertFalse(Files.exists(DATA.resolve("tags/worldgen/biome/trade_sites/end_outer_islands.json")));
        for (var entry : sets.entrySet()) {
            String name = entry.getKey().getPath();
            var spec = expected.get(name);
            assertNotNull(spec, name);
            var set = entry.getValue().getAsJsonObject();
            var members = set.getAsJsonArray("structures");
            assertEquals(spec[0], members.size());
            int total = 0;
            for (var row : members) {
                var member = row.getAsJsonObject();
                String id = member.get("structure").getAsString();
                assertTrue(structures.contains(id), id);
                assertTrue(placed.add(id), "A trade point must belong to exactly one set");
                total += member.get("weight").getAsInt();
                var structure = json(resource("worldgen/structure", id, ".json"));
                String biome = structure.get("biomes").getAsString();
                assertEquals(name.equals("ground_stations"), structure.has("project_start_to_heightmap"));
                if (name.equals("ground_stations")) assertTrue(biome.contains("/ground_"));
                else assertTrue(biome.startsWith("#cargoverse:trade_sites/sky/"));
            }
            assertEquals(spec[1], total);
            var placement = set.getAsJsonObject("placement");
            assertEquals("minecraft:random_spread", placement.get("type").getAsString());
            assertEquals(spec[2], placement.get("spacing").getAsInt());
            assertEquals(spec[3], placement.get("separation").getAsInt());
            assertEquals(spec[4], placement.get("salt").getAsInt());
            assertEquals(frequencies.get(name), placement.get("frequency").getAsDouble());
            assertFalse(placement.has("exclusion_zone"));
        }
        assertEquals(structures, placed);
    }

    @Test
    void commandOnlyTestStationsCoverAllGoodsAndContainersWithoutEnteringNaturalGeneration() throws IOException {
        var cargo = CargoDataSet.fromJson(
            directory("cargo_containers"), directory("manufacturers"));
        cargo.setManufacturingRecipes(directory("cargo_manufacturing_recipes"));
        var tables = ResourceTables.fromJson(directory(ResourceTableDefinition.DIRECTORY));
        var points = stationDefinitions();
        var bindings = TradePointStructureBindingReloadListener.parseDefinitions(
            directory(TradePointStructureBindingReloadListener.DIRECTORY), points);
        var aId = ResourceLocation.parse("cargoverse:market/test_station/a");
        var bId = ResourceLocation.parse("cargoverse:market/test_station/b");
        var catalogId = ResourceLocation.parse("cargoverse:market/test_station/all_containers");
        var a = tables.resolve(aId).orElseThrow();
        var b = tables.resolve(bId).orElseThrow();
        assertEquals(102, a.sales().size());
        assertEquals(93, b.sales().size());
        assertEquals(a.saleGoods(), b.acquisitionGoods(), "Every A shipment has a buyer at B");
        assertEquals(b.saleGoods(), a.acquisitionGoods(), "Every B shipment has a buyer at A");
        Set<String> allSupplied = new HashSet<>(a.saleGoods());
        assertTrue(java.util.Collections.disjoint(allSupplied, b.saleGoods()));
        allSupplied.addAll(b.saleGoods());
        assertEquals(174, allSupplied.stream().filter(id ->
            cn.or15.cargoverse.cargo.content.CargoSelectors.kind(id)
                == cn.or15.cargoverse.cargo.content.CargoKind.SOLID).count(),
            "All current designed actual items are supplied");
        assertEquals(Set.of("cargoverse:liquid/minecraft/water", "cargoverse:liquid/minecraft/lava", "cargoverse:liquid/minecraft/milk", "cargoverse:liquid/create/honey", "cargoverse:liquid/create/chocolate", "cargoverse:liquid/create/tea", "cargoverse:liquid/create/potion", "cargoverse:liquid/aeronautics/levitite_blend", "cargoverse:liquid/cargoverse/resin_liquid", "cargoverse:liquid/cargoverse/coolant", "cargoverse:liquid/cargoverse/hydraulic_oil", "cargoverse:liquid/cargoverse/nutrient_solution", "cargoverse:liquid/cargoverse/industrial_sealant"),
            allSupplied.stream().filter(id -> cn.or15.cargoverse.cargo.content.CargoSelectors.kind(id)
                == cn.or15.cargoverse.cargo.content.CargoKind.LIQUID)
                .collect(java.util.stream.Collectors.toSet()));
        var manufacturing = CargoManufacturingPlatformDefinitionReloadListener.parseDefinitions(
            directory(CargoManufacturingPlatformDefinition.DIRECTORY), cargo);
        var recipes = manufacturing.get(catalogId).recipes();
        assertEquals(cargo.containers().stream().filter(cn.or15.cargoverse.cargo.data.CargoContainerDefinition::manufacturable)
            .filter(container -> !container.isStarter())
            .map(cn.or15.cargoverse.cargo.data.CargoContainerDefinition::id).collect(java.util.stream.Collectors.toSet()), recipes.stream()
            .map(CargoManufacturingPlatformDefinition.Recipe::cargoContainerDefinition)
            .collect(java.util.stream.Collectors.toSet()));
        var formalRecipes = new HashMap<ResourceLocation, CargoManufacturingPlatformDefinition.Recipe>();
        manufacturing.forEach((id, definition) -> {
            definition.recipes().forEach(recipe -> assertFalse(
                cargo.container(recipe.cargoContainerDefinition()).orElseThrow().isStarter(),
                "Starter blueprints are registration gifts, not printer offers: " + id));
            if (id.getPath().contains("/sky_station/")) definition.recipes().forEach(recipe -> {
                var previous = formalRecipes.putIfAbsent(recipe.cargoContainerDefinition(), recipe);
                if (previous != null) assertEquals(previous, recipe);
            });
        });
        var unprefixedTestOnlyContainers = new HashSet<ResourceLocation>();
        recipes.forEach(recipe -> {
            var formal = formalRecipes.get(recipe.cargoContainerDefinition());
            if (formal != null) assertEquals(formal, recipe,
                "Existing manufacturing keeps formal materials, fees and license requirements");
            else if (!recipe.id().startsWith("test_"))
                unprefixedTestOnlyContainers.add(recipe.cargoContainerDefinition());
        });
        assertEquals(Set.of("vbs/biopod_sd_s", "vbs/biopod_sd_m", "vbs/biopod_sd_l").stream()
            .map(id -> ResourceLocation.fromNamespaceAndPath("cargoverse", id))
            .collect(java.util.stream.Collectors.toSet()), unprefixedTestOnlyContainers,
            "BioPod validation models are available at test stations");

        Set<String> testStructures = new HashSet<>();
        for (var id : Set.of(aId, bId)) {
            var point = points.get(id);
            assertNotNull(point);
            assertEquals(id, point.resourceTable());
            assertEquals(catalogId, point.modules().get("cargo_manufacturing_platform")
                .definitionsPool().getFirst().definition());
            assertEquals(ResourceLocation.parse("cargoverse:spl_logistics"),
                point.modules().get("registration_point").definitionsPool().getFirst().definition());
            recipes.forEach(recipe -> assertTrue(cargo.manufacturingForContainer(recipe.cargoContainerDefinition()).isPresent()));
            var catalog = tables.resolve(id).orElseThrow();
            for (var sale : catalog.sales()) {
                assertTrue(sale.createInventory());
                boolean fluid = cn.or15.cargoverse.cargo.content.CargoSelectors.kind(sale.cargoGood().toString())
                    == cn.or15.cargoverse.cargo.content.CargoKind.LIQUID;
                boolean living=cn.or15.cargoverse.cargo.content.CargoSelectors.kind(sale.cargoGood().toString())==cn.or15.cargoverse.cargo.content.CargoKind.LIVING;
                assertEquals(living?32D:fluid ? 120D : 2048D, sale.initialAmount());
                assertEquals(living?64D:fluid ? 240D : 4096D, sale.capacityPerGood());
                assertEquals(living?8D:fluid ? 20D : 1024D, sale.dailyRestockPerGood());
                assertEquals(1D, sale.priceMultiplier());
                assertTrue(sale.unitPrice() > 0);
            }
            for (var acquisition : catalog.acquisitions()) {
                assertFalse(acquisition.dailyLimitEnabled());
                assertEquals(1D, acquisition.priceMultiplier());
                assertTrue(acquisition.unitPrice() > 0);
            }
            var structureId = ResourceLocation.parse("cargoverse:trade_point/" + id.getPath());
            testStructures.add(structureId.toString());
            var binding = bindings.get(structureId);
            assertNotNull(binding);
            assertEquals(1, binding.definitions().size());
            assertEquals(id, binding.definitions().getFirst().definition());
            var structure = json(resource("worldgen/structure", structureId.toString(), ".json"));
            assertEquals("minecraft:jigsaw", structure.get("type").getAsString());
            assertEquals(1, structure.get("size").getAsInt());
            assertEquals(192, structure.getAsJsonObject("start_height").get("absolute").getAsInt());
            assertFalse(structure.has("project_start_to_heightmap"));
            assertEquals("none", structure.get("terrain_adaptation").getAsString());
            var pool = json(resource("worldgen/template_pool", structure.get("start_pool").getAsString(), ".json"));
            assertEquals(1, pool.getAsJsonArray("elements").size());
            var template = pool.getAsJsonArray("elements").get(0).getAsJsonObject()
                .getAsJsonObject("element").get("location").getAsString();
            assertEquals("cargoverse:trade_points/market/sky_station/civic_distributionw", template);
            assertTrue(Files.isRegularFile(resource("structure", template, ".nbt")));
        }
        for (var set : directory("worldgen/structure_set").values()) {
            for (var member : set.getAsJsonObject().getAsJsonArray("structures")) {
                assertFalse(testStructures.contains(member.getAsJsonObject().get("structure").getAsString()),
                    "Test stations must never enter any natural structure set");
            }
        }
        assertFalse(points.containsKey(ResourceLocation.parse("cargoverse:resource/general/default")));
        assertFalse(manufacturing.containsKey(ResourceLocation.parse("cargoverse:resource/general/default")));
    }

    @Test
    void regionalSkyBiomesKeepCommonAlternativesToRareStations() throws IOException {
        Map<String, Integer> commonByBiome = new HashMap<>();
        Set<String> allBiomes = new HashSet<>(), rareBiomes = new HashSet<>();
        Set<String> rareStations = new HashSet<>();
        var sky = json(DATA.resolve("worldgen/structure_set/trade_points/sky_platforms.json"));
        for (var row : sky.getAsJsonArray("structures")) {
            var member = row.getAsJsonObject();
            String id = member.get("structure").getAsString();
            var structure = json(resource("worldgen/structure", id, ".json"));
            String biomeTag = structure.get("biomes").getAsString().substring(1);
            var values = json(resource("tags/worldgen/biome", biomeTag, ".json")).getAsJsonArray("values");
            assertTrue(values.size() >= 4 && values.size() <= 20, "Station-specific regional coverage: " + id);
            boolean rare = member.get("weight").getAsInt() <= 3;
            if (rare) rareStations.add(id.substring(id.lastIndexOf('/') + 1));
            Set<String> unique = new HashSet<>();
            for (var value : values) {
                String biome = value.getAsString();
                assertTrue(unique.add(biome), "Duplicate biome: " + id);
                allBiomes.add(biome);
                if (rare) rareBiomes.add(biome);
                else commonByBiome.merge(biome, 1, Integer::sum);
            }
        }
        assertEquals(Set.of("remnant_exchange"), rareStations);
        assertEquals(46, allBiomes.size());
        assertEquals(allBiomes, commonByBiome.keySet(), "Every allowed biome has a common station");
        for (String biome : rareBiomes) assertTrue(commonByBiome.getOrDefault(biome, 0) >= 2,
            "A rare station must not monopolize its biome: " + biome);
        for (String excluded : Set.of("snowy_slopes", "jagged_peaks", "frozen_peaks", "stony_peaks",
            "dripstone_caves", "lush_caves", "deep_dark", "the_end", "end_highlands", "end_midlands",
            "small_end_islands", "end_barrens", "nether_wastes", "basalt_deltas", "soul_sand_valley",
            "crimson_forest", "warped_forest", "the_void")) {
            assertFalse(allBiomes.contains("minecraft:" + excluded), excluded);
        }
    }

    @Test
    void publishedTemplatesHaveNoEditorInstanceBindingsAndKeepRequiredEquipment() throws IOException {
        Map<String, Path> templateFiles = new LinkedHashMap<>();
        try (var files = Files.walk(DATA.resolve("structure/trade_points"))) {
            files.filter(f -> f.toString().endsWith(".nbt")).forEach(f -> templateFiles.put(f.toString(), f));
        }
        assertEquals(40, templateFiles.size());
        for (var file : templateFiles.values()) {
            CompoundTag template = nbt(file);
            var palette = template.getList("palette", Tag.TAG_COMPOUND);
            for (int index = 0; index < palette.size(); index++) {
                assertNotEquals("cargoverse:item_vending_machine", palette.getCompound(index).getString("Name"), file.toString());
            }
            Map<String, Integer> controllers = new HashMap<>(), locators = new HashMap<>();
            int prosperityScreens = 0;
            for (Tag value : template.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag block = (CompoundTag) value;
                CompoundTag state = palette.getCompound(block.getInt("state"));
                String name = state.getString("Name");
                assertNotEquals("minecraft:jigsaw", name, file.toString());
                assertNotEquals("cargoverse:warehouse_information_cabinet", name, "Retired warehouse terminal: " + file);
                if (!name.startsWith("cargoverse:")) continue;
                CompoundTag data = block.getCompound("nbt");
                for (String field : INSTANCE_FIELDS) assertFalse(data.contains(field), file + ": " + field);
                assertFalse(data.getCompound("NeoForgeData").contains("CargoVerseTradeBindingInitialized"), file.toString());
                CompoundTag properties = state.getCompound("Properties");
                if ("controller".equals(properties.getString("part"))) {
                    assertFalse(data.getString("id").isBlank(), file.toString());
                    controllers.merge(name, 1, Integer::sum);
                    if (name.equals("cargoverse:cargo_builder")) {
                        for (String field : Set.of("Owner", "Job", "Inputs")) {
                            assertFalse(data.contains(field), file + ": builder " + field);
                        }
                    }
                }
                if (name.equals("cargoverse:trade_point_prosperity_panel")
                    && "true".equals(properties.getString("controller"))) {
                    assertEquals(name, data.getString("id"), file.toString());
                    prosperityScreens++;
                }
                if (name.matches("cargoverse:container_(spawn|loading|unloading)_point")) {
                    assertEquals("cargoverse:cargo_locator", data.getString("id"));
                    locators.merge(name, 1, Integer::sum);
                    for (String axis : new String[]{"X", "Y", "Z"}) {
                        assertTrue(data.getInt("Width" + axis) >= 1 && data.getInt("Width" + axis) <= 32);
                        assertTrue(Math.abs(data.getInt("Offset" + axis)) <= 64);
                    }
                }
            }
            assertEquals(1, controllers.get("cargoverse:trade_point_information_cabinet"), file.toString());
            assertEquals(1, controllers.get("cargoverse:warehouse_input_information_cabinet"), file.toString());
            assertEquals(1, controllers.get("cargoverse:warehouse_output_information_cabinet"), file.toString());
            boolean ground = file.toString().contains("ground_station");
            int printers = controllers.getOrDefault("cargoverse:cargo_manufacturing_platform", 0);
            assertTrue(ground ? printers == 0 : printers > 0, file.toString());
            int builders = controllers.getOrDefault("cargoverse:cargo_builder", 0);
            assertTrue(ground ? builders == 0 : builders > 0, file.toString());
            assertTrue(controllers.getOrDefault("cargoverse:material_supply_terminal", 0) > 0, file.toString());
            assertTrue(prosperityScreens > 0, file.toString());
            assertEquals(1, controllers.get("cargoverse:container_loader"), file.toString());
            assertEquals(1, controllers.get("cargoverse:cargo_unloader"), file.toString());
            assertEquals(0, locators.getOrDefault("cargoverse:container_spawn_point", 0),
                "Retired spawn locator in " + file);
            for (String type : new String[]{"loading", "unloading"}) {
                assertEquals(1,
                    locators.getOrDefault("cargoverse:container_" + type + "_point", 0), file.toString());
            }
        }
    }

    private static Path resource(String directory, String id, String suffix) {
        ResourceLocation location = ResourceLocation.parse(id);
        assertEquals("cargoverse", location.getNamespace());
        return DATA.resolve(directory).resolve(location.getPath() + suffix);
    }

    private static Map<ResourceLocation, JsonElement> directory(String directory) throws IOException {
        Path root = DATA.resolve(directory);
        Map<ResourceLocation, JsonElement> result = new LinkedHashMap<>();
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                result.put(ResourceLocation.fromNamespaceAndPath("cargoverse",
                    relative.substring(0, relative.length() - 5)), json(file));
            }
        }
        return result;
    }

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static CompoundTag nbt(Path file) throws IOException {
        try (var input = Files.newInputStream(file)) {
            return NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
        }
    }
}
