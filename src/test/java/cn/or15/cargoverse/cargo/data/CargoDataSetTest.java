package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDataSetTest {
    private static final String[] BUNDLED_CONTAINER_PATHS = {
        "aui/atlas_sd_l", "aui/atlas_sd_m", "aui/atlas_sd_s", "aui/atlas_sd_x",
        "aui/hermes_mc_l", "aui/hermes_mc_m", "aui/hermes_mc_s",
        "aui/nomad_hd_l", "aui/nomad_hd_x",
        "aui/titan_hd_l", "aui/titan_hd_x", "aui/titan_hd_xl",
        "aui/vulcan_sd_l", "aui/vulcan_sd_m", "aui/vulcan_sd_x",
        "bds/bastion_mc_l", "bds/bastion_mc_x", "bds/fortress_hd_xl",
        "bds/sentinel_mc_m", "bds/sentinel_mc_s",
        "dmc/boreal_sd_l", "dmc/boreal_sd_m",
        "dmc/corevault_sd_m", "dmc/corevault_sd_s",
        "dmc/titanhaul_hd_l", "dmc/titanhaul_hd_x", "dmc/titanhaul_hd_xl",
        "hec/apollo_sd_l", "hec/apollo_sd_m",
        "hec/cryovault_sd_m", "hec/cryovault_sd_s",
        "hec/reactor_hd_l", "hec/reactor_hd_x",
        "hri/archive_si_m", "hri/archive_si_s",
        "hri/explorer_si_l", "hri/explorer_si_m", "hri/explorer_si_s",
        "rex/salvage_lm_l", "rex/salvage_lm_m", "rex/salvage_lm_s",
        "spl/cargo_mc_l", "spl/cargo_mc_m",
        "spl/courier_mc_m", "spl/courier_mc_s", "spl/express_mc_s",
        "vbs/biopod_sd_m", "vbs/biopod_sd_s",
        "vbs/eden_hd_x", "vbs/eden_hd_xl",
        "vbs/harvest_lm_l", "vbs/harvest_lm_m"
    };
    private static final ResourceLocation CONTAINER_ID = id("aui/atlas_sd_m");
    private static final ResourceLocation ORE_ID = id("cargoverse:raw_resource/ore");
    private static final ResourceLocation MANUFACTURER_ID = id("aui");
    private static final ResourceLocation CURRENCY_ID = id("enderite");
    private static final Set<ResourceLocation> CURRENCY_GROUPS = Set.of(CURRENCY_ID);

    @Test
    void parsesAndResolvesCrossReferencedDefinitions() {
        Map<ResourceLocation, JsonElement> manufacturers = Map.of(MANUFACTURER_ID, json("""
            {
              "schema_version": 1,
              "code": "AUI",
              "display_name": { "text": "AUI" },
              "container_traits": {
                "capacity_multiplier": 1.1,
                "cargo_modifiers": {
                  "cargoverse:raw_resource/ore": { "capacity_multiplier": 1.3 }
                }
              }
            }
            """));
        Map<ResourceLocation, JsonElement> containers = Map.of(CONTAINER_ID, containerJson("cargoverse:aui"));

        CargoDataSet data = CargoDataSet.fromJson(goodJson(), containers, manufacturers, CURRENCY_GROUPS);
        CargoDataSet.ResolvedContainerStats resolved = data.resolveContainer(CONTAINER_ID, ORE_ID).orElseThrow();
        CargoDataSet.ResolvedEmptyContainerStats empty = data.resolveEmptyContainer(CONTAINER_ID).orElseThrow();

        assertEquals(28, resolved.capacity());
        assertEquals(45.0D, resolved.emptyMass());
        assertEquals(100.0D, resolved.maxDurability());
        assertEquals(800, resolved.baseValue());
        assertEquals(22, empty.capacity());
        assertEquals(45.0D, empty.emptyMass());
        assertEquals(100.0D, empty.maxDurability());
        assertEquals(800, empty.baseValue());
        assertEquals("Test", data.container(CONTAINER_ID).orElseThrow().displayName());
        assertEquals("Test container", data.container(CONTAINER_ID).orElseThrow().description());
        assertEquals(CURRENCY_ID, data.container(CONTAINER_ID).orElseThrow().tradeCurrency());
        assertEquals(CURRENCY_ID, data.good(ORE_ID).orElseThrow().tradeCurrency());
        assertTrue(data.resolveContainer(CONTAINER_ID, id("cargoverse:medical_supply/medical")).isEmpty());
    }

    @Test
    void allowsDataPacksToAddAndRemoveGoodsAndNamespaces() {
        Map<ResourceLocation, JsonElement> goods = goodJson();
        goods.put(id("addon:raw_resource/ore"), good("Addon ore", "[]"));
        CargoDataSet first = CargoDataSet.fromJson(goods, Map.of(), Map.of(), CURRENCY_GROUPS);
        assertEquals(2, first.goods().size());
        goods.remove(ORE_ID);
        CargoDataSet second = CargoDataSet.fromJson(goods, Map.of(), Map.of(), CURRENCY_GROUPS);
        assertTrue(second.good(ORE_ID).isEmpty());
        assertEquals("Addon ore", second.good(id("addon:raw_resource/ore")).orElseThrow().displayName());
        assertTrue(CargoDataSet.fromJson(Map.of(), Map.of(), Map.of(), CURRENCY_GROUPS).goods().isEmpty());
    }

    @Test
    void rejectsContainerWithMissingManufacturer() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoDataSet.fromJson(
                goodJson(),
                Map.of(CONTAINER_ID, containerJson("cargoverse:missing")),
                Map.of(MANUFACTURER_ID, neutralManufacturerJson()),
                CURRENCY_GROUPS));

        assertTrue(error.getMessage().contains("Unknown manufacturer"));
    }

    @Test
    void rejectsContainerWithUnknownCurrencyGroup() {
        com.google.gson.JsonObject container = containerJson("cargoverse:aui").getAsJsonObject();
        container.addProperty("trade_currency", "cargoverse:missing");
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoDataSet.fromJson(
                goodJson(),
                Map.of(CONTAINER_ID, container),
                Map.of(MANUFACTURER_ID, neutralManufacturerJson()),
                CURRENCY_GROUPS));

        assertTrue(error.getMessage().contains("Unknown currency group"));
        assertTrue(error.getMessage().contains("cargoverse:missing"));
        assertTrue(error.getMessage().contains("cargo container"));
    }

    @Test
    void rejectsCargoGoodWithUnknownCurrencyGroup() {
        Map<ResourceLocation, JsonElement> goods = goodJson();
        goods.get(ORE_ID).getAsJsonObject().addProperty("trade_currency", "cargoverse:missing");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoDataSet.fromJson(goods, Map.of(), Map.of(), CURRENCY_GROUPS));

        assertTrue(error.getMessage().contains("Unknown currency group"));
        assertTrue(error.getMessage().contains("cargoverse:missing"));
        assertTrue(error.getMessage().contains("cargo good"));
    }

    @Test
    void definitionClassComesFromPathAndUnknownClassesLoadAsNoneWithoutMergingGoods() {
        var ore = CargoGoodDefinition.fromJson(ORE_ID, good("Ore", "[]").getAsJsonObject());
        assertEquals(CargoClass.RAW_RESOURCE, ore.cargoClass());
        var data = CargoDataSet.fromJson(Map.of(
            id("addon:future/ore"), good("Future ore", "[]"),
            id("addon:another_unknown/ore"), good("Other ore", "[]"),
            id("addon:none/ore"), good("Unclassified ore", "[]")), Map.of(), Map.of(), CURRENCY_GROUPS);
        assertEquals(3, data.goods().size());
        for (var goodId : new String[]{"addon:future/ore", "addon:another_unknown/ore", "addon:none/ore"}) {
            var loaded = data.good(id(goodId)).orElseThrow();
            assertEquals(id(goodId), loaded.id());
            assertEquals(CargoClass.NONE, loaded.cargoClass());
        }
        assertEquals("Future ore", data.good(id("addon:future/ore")).orElseThrow().displayName());
        assertEquals("Other ore", data.good(id("addon:another_unknown/ore")).orElseThrow().displayName());
        assertThrows(IllegalArgumentException.class, () ->
            CargoGoodDefinition.fromJson(id("ore"), good("Ore", "[]").getAsJsonObject()));
    }

    @Test
    void rejectsTranslatedGoodNameAndDanglingCompatibility() {
        var translated = good("Ore", "[]").getAsJsonObject();
        translated.add("display_name", json("{\"translate\":\"old.key\"}"));
        assertThrows(IllegalArgumentException.class, () -> CargoGoodDefinition.fromJson(ORE_ID, translated));
        assertThrows(IllegalArgumentException.class, () -> CargoDataSet.fromJson(
            Map.of(), Map.of(CONTAINER_ID, containerJson("cargoverse:aui")),
            Map.of(MANUFACTURER_ID, neutralManufacturerJson()), CURRENCY_GROUPS));
    }

    @Test
    void validatesTradePointPoolReferences() {
        var config = cn.or15.cargoverse.trade.TradePointTestData.config();
        config.getAsJsonArray("production_pools").add(cn.or15.cargoverse.trade.TradePointTestData.fixed("missing"));
        var definition = cn.or15.cargoverse.trade.TradePointTestData.definition(config);
        assertThrows(IllegalArgumentException.class, () -> definition.validatePools(
            cn.or15.cargoverse.trade.production.ProductionLinePools.EMPTY));
    }

    @Test
    void rejectsLegacyComponentContainerDisplayName() {
        com.google.gson.JsonObject container = containerJson("cargoverse:aui").getAsJsonObject();
        container.add("display_name", json("""
            { "translate": "legacy.container.name" }
            """));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoContainerDefinition.fromJson(CONTAINER_ID, container));

        assertTrue(error.getMessage().contains("display_name"));
    }

    @Test
    void rejectsResolvedAffixCountAboveLimit() {
        Map<ResourceLocation, JsonElement> goods = goodJson();
        goods.put(ORE_ID, good("cargoverse:raw_resource/ore", """
            [
              { "id": "cargoverse:time_limit" },
              { "id": "cargoverse:moisture_proof" },
              { "id": "cargoverse:cold_proof" },
              { "id": "cargoverse:keep_upright" },
              { "id": "cargoverse:fragile" }
            ]
            """));
        JsonElement container = json("""
            {
              "schema_version": 1,
              "template": "cargoverse:test/template",
              "manufacturer": "cargoverse:aui",
              "display_name": "Test",
              "description": "Test container",
              "size_class": "M",
              "trade_currency": "cargoverse:enderite",
              "max_owned": 1,
              "base_value": 1,
              "capacity": 20,
              "empty_mass": 1.0,
              "max_durability": 100.0,
              "allowed_cargo": ["cargoverse:raw_resource/ore"],
              "design_defects": [
                { "id": "cargoverse:cold_chain", "damage_per_second": 1.0 }
              ]
            }
            """);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoDataSet.fromJson(
                goods,
                Map.of(CONTAINER_ID, container),
                Map.of(MANUFACTURER_ID, neutralManufacturerJson()),
                CURRENCY_GROUPS));

        assertTrue(error.getMessage().contains("Resolved affix count"));
    }

    @Test
    void loadsBundledFirstVersionDataset() throws Exception {
        Map<ResourceLocation, JsonElement> goods = new LinkedHashMap<>();
        java.nio.file.Path goodRoot = java.nio.file.Path.of(
            "src/main/resources/data/cargoverse/cargo_goods");
        try (var files = java.nio.file.Files.walk(goodRoot)) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                String path = goodRoot.relativize(file).toString().replace('\\', '/');
                goods.put(id(path.substring(0, path.length() - 5)), resourceJson("cargo_goods/" + path));
            }
        }
        Map<ResourceLocation, JsonElement> manufacturers = new LinkedHashMap<>();
        for (String manufacturer : new String[]{"aui", "spl", "dmc", "vbs", "hec", "hri", "bds", "rex"}) {
            manufacturers.put(id(manufacturer), resourceJson("manufacturers/" + manufacturer + ".json"));
        }
        Map<ResourceLocation, JsonElement> containers = new LinkedHashMap<>();
        for (String path : BUNDLED_CONTAINER_PATHS) {
            containers.put(id(path), resourceJson("cargo_containers/" + path + ".json"));
        }

        CargoDataSet data = CargoDataSet.fromJson(goods, containers, manufacturers, CURRENCY_GROUPS);

        var pools = cn.or15.cargoverse.trade.production.ProductionLinePools.fromJson(
            cn.or15.cargoverse.trade.TradePointTestData.bundled(
                cn.or15.cargoverse.trade.production.ProductionLinePoolDefinition.DIRECTORY), data);
        var points = cn.or15.cargoverse.trade.TradePointDefinitionReloadListener.parseDefinitions(
            cn.or15.cargoverse.trade.TradePointTestData.bundled(
                cn.or15.cargoverse.trade.TradePointDefinition.DIRECTORY), pools);
        assertEquals(Set.of(id("resource/general/default")),points.keySet());
        for (var value : cn.or15.cargoverse.trade.TradePointTestData.bundled("shop_definitions").values())
            cn.or15.cargoverse.shop.ShopDefinition.fromJson(id("test"),value.getAsJsonObject()).validateGoods(data);
        var layout = cn.or15.cargoverse.trade.production.TradePointProductionResolver.resolve(
            points.get(id("resource/general/default")),data,pools,net.minecraft.util.RandomSource.create(1));
        assertEquals(3,layout.outputGoods().size());
        assertEquals(Set.of("cargoverse:chemical_material/chemical","cargoverse:energy_fuel/fuel_resource"),layout.inputGoods());

        assertEquals(20, data.goods().size());
        assertEquals(8, data.manufacturers().size());
        assertEquals(52, data.containers().size());
        assertEquals(22, data.resolveContainer(CONTAINER_ID, ORE_ID).orElseThrow().capacity());
        assertEquals(31, data.resolveContainer(id("dmc/boreal_sd_m"), ORE_ID).orElseThrow().capacity());
        assertEquals(35, data.resolveContainer(id("vbs/harvest_lm_m"), id("cargoverse:agriculture/agriculture")).orElseThrow().capacity());
        assertEquals(6, data.resolveEmptyContainer(id("hri/archive_si_s")).orElseThrow().capacity());
        for (String manufacturer : new String[]{"aui", "spl", "dmc", "vbs", "hec", "hri", "bds", "rex"}) {
            assertTrue(data.containers().stream().anyMatch(container -> container.manufacturer().equals(id(manufacturer))),
                "Missing baseline container for " + manufacturer);
        }
        for (ResourceLocation goodId : goods.keySet()) {
            assertTrue(data.containers().stream().anyMatch(container -> container.supports(goodId)),
                "No baseline container supports " + goodId);
        }
        for (CargoContainerDefinition container : data.containers()) {
            String templatePath = "data/" + container.template().getNamespace() + "/structure/"
                + container.template().getPath() + ".nbt";
            assertTrue(CargoDataSetTest.class.getClassLoader().getResource(templatePath) != null,
                "Missing bundled structure " + templatePath);
        }
    }

    private static Map<ResourceLocation, JsonElement> goodJson() {
        Map<ResourceLocation, JsonElement> values = new LinkedHashMap<>();
        values.put(ORE_ID, good("Ore", "[]"));
        return values;
    }

    private static JsonElement good(String id, String requirements) {
        return json("""
            {
              "schema_version": 1,
              "display_name": "%s",
              "tech_level": 2,
              "tags": [],
              "trade_currency": "cargoverse:enderite",
              "unit_mass": 1.0,
              "base_value": 10,
              "license_experience_per_unit": 1.0,
              "prosperity_experience_per_unit": 1.0,
              "base_integrity": 100.0,
              "transport_requirements": %s
            }
            """.formatted(id, requirements));
    }

    private static JsonElement containerJson(String manufacturer) {
        return json("""
            {
              "schema_version": 1,
              "template": "cargoverse:test/template",
              "manufacturer": "%s",
              "display_name": "Test",
              "description": "Test container",
              "size_class": "M",
              "trade_currency": "cargoverse:enderite",
              "max_owned": 1,
              "base_value": 800,
              "capacity": 20,
              "empty_mass": 45.0,
              "max_durability": 100.0,
              "allowed_cargo": ["cargoverse:raw_resource/ore"]
            }
            """.formatted(manufacturer));
    }

    private static JsonElement neutralManufacturerJson() {
        return json("""
            {
              "schema_version": 1,
              "code": "AUI",
              "display_name": { "text": "AUI" }
            }
            """);
    }

    private static JsonElement resourceJson(String relativePath) {
        String path = "data/cargoverse/" + relativePath;
        InputStream stream = CargoDataSetTest.class.getClassLoader().getResourceAsStream(path);
        if (stream == null) throw new AssertionError("Missing test resource " + path);
        try (InputStream input = stream;
             InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        } catch (Exception exception) {
            throw new AssertionError("Unable to parse test resource " + path, exception);
        }
    }

    private static JsonElement json(String value) {
        return JsonParser.parseString(value);
    }

    private static ResourceLocation id(String path) {
        return path.contains(":") ? ResourceLocation.parse(path) : ResourceLocation.fromNamespaceAndPath("cargoverse", path);
    }
}
