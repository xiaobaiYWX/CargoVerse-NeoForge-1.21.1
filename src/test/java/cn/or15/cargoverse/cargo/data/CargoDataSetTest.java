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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDataSetTest {
    private static final String[] BUNDLED_CONTAINER_PATHS = {
        "aui/atlas_sd_l",
        "aui/atlas_sd_m",
        "aui/atlas_sd_s",
        "aui/atlas_sd_x",
        "aui/hermes_mc_l",
        "aui/hermes_mc_m",
        "aui/hermes_mc_s",
        "aui/nomad_hd_l",
        "aui/nomad_hd_m",
        "aui/nomad_hd_x",
        "aui/titan_hd_l",
        "aui/titan_hd_x",
        "aui/titan_hd_xl",
        "aui/vulcan_sd_l",
        "aui/vulcan_sd_m",
        "aui/vulcan_sd_x",
        "bds/bastion_mc_l",
        "bds/bastion_mc_x",
        "bds/fortress_hd_xl",
        "bds/sentinel_mc_m",
        "bds/sentinel_mc_s",
        "dmc/boreal_sd_l",
        "dmc/boreal_sd_m",
        "dmc/corevault_sd_m",
        "dmc/corevault_sd_s",
        "dmc/titanhaul_hd_l",
        "dmc/titanhaul_hd_x",
        "dmc/titanhaul_hd_xl",
        "hec/apollo_sd_l",
        "hec/apollo_sd_m",
        "hec/apollo_sd_s",
        "hec/cryovault_sd_l",
        "hec/cryovault_sd_m",
        "hec/cryovault_sd_s",
        "hec/reactor_hd_l",
        "hec/reactor_hd_m",
        "hec/reactor_hd_x",
        "hec/reclaimer_sd_l",
        "hec/reclaimer_sd_m",
        "hri/archive_si_m",
        "hri/archive_si_s",
        "hri/explorer_si_l",
        "hri/explorer_si_m",
        "hri/explorer_si_s",
        "rex/salvage_lm_l",
        "rex/salvage_lm_m",
        "rex/salvage_lm_s",
        "spl/cargo_mc_l",
        "spl/cargo_mc_m",
        "spl/courier_mc_m",
        "spl/courier_mc_s",
        "spl/express_mc_s",
        "vbs/biopod_sd_l",
        "vbs/biopod_sd_m",
        "vbs/biopod_sd_s",
        "vbs/eden_hd_x",
        "vbs/eden_hd_xl",
        "vbs/harvest_lm_l",
        "vbs/harvest_lm_m",
        "vbs/harvest_lm_s"
    };
    private static final ResourceLocation CONTAINER_ID = id("aui/atlas_sd_m");
    private static final ResourceLocation ORE_ID = id("cargoverse:raw_resource/ore");
    private static final ResourceLocation MANUFACTURER_ID = id("aui");
    private static final ResourceLocation CURRENCY_ID =
        id("cargoverse:void_byte");

    @Test
    void parsesAndResolvesCrossReferencedDefinitions() {
        Map<ResourceLocation, JsonElement> manufacturers = Map.of(MANUFACTURER_ID, json("""
            {
              "schema_version": 1,
              "code": "AUI",
              "display_name": { "text": "AUI" },
              "container_traits": {
                "empty_mass_multiplier": 1
              },
              "reputation": {
                "levels": [{"level":0,"required_points":0,"display_name":"Neutral","buy_price_modifier":1,"sell_price_modifier":1}],
                "trade_contribution":{"value_per_point":100,"cargo_class_preferences":{}}
              }
            }
            """));
        Map<ResourceLocation, JsonElement> containers = Map.of(CONTAINER_ID, containerJson("cargoverse:aui"));

        CargoDataSet data = CargoDataSet.fromJson(goodJson(), containers, manufacturers);
        CargoDataSet.ResolvedContainerStats resolved = data.resolveContainer(CONTAINER_ID, ORE_ID).orElseThrow();
        CargoDataSet.ResolvedEmptyContainerStats empty = data.resolveEmptyContainer(CONTAINER_ID).orElseThrow();

        assertEquals(26, resolved.capacity());
        assertEquals(45.0D, resolved.emptyMass());
        assertEquals(20, empty.capacity());
        assertEquals(45.0D, empty.emptyMass());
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
        CargoDataSet first = CargoDataSet.fromJson(goods, Map.of(), Map.of());
        assertEquals(2, first.goods().size());
        goods.remove(ORE_ID);
        CargoDataSet second = CargoDataSet.fromJson(goods, Map.of(), Map.of());
        assertTrue(second.good(ORE_ID).isEmpty());
        assertEquals("Addon ore", second.good(id("addon:raw_resource/ore")).orElseThrow().displayName());
        assertTrue(CargoDataSet.fromJson(Map.of(), Map.of(), Map.of()).goods().isEmpty());
    }

    @Test
    void rejectsContainerWithMissingManufacturer() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoDataSet.fromJson(
                goodJson(),
                Map.of(CONTAINER_ID, containerJson("cargoverse:missing")),
                Map.of(MANUFACTURER_ID, neutralManufacturerJson())));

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
                Map.of(MANUFACTURER_ID, neutralManufacturerJson())));

        assertTrue(error.getMessage().contains("Unsupported currency"));
        assertTrue(error.getMessage().contains("cargoverse:missing"));
        assertTrue(error.getMessage().contains("cargo container"));
    }

    @Test
    void rejectsCargoGoodWithUnknownCurrencyGroup() {
        Map<ResourceLocation, JsonElement> goods = goodJson();
        goods.get(ORE_ID).getAsJsonObject().addProperty("trade_currency", "cargoverse:missing");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoDataSet.fromJson(goods, Map.of(), Map.of()));

        assertTrue(error.getMessage().contains("Unsupported currency"));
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
            id("addon:none/ore"), good("Unclassified ore", "[]")), Map.of(), Map.of());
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
    void rejectsTranslatedGoodNameAndUnknownCargoClass() {
        var translated = good("Ore", "[]").getAsJsonObject();
        translated.add("display_name", json("{\"translate\":\"old.key\"}"));
        assertThrows(IllegalArgumentException.class, () -> CargoGoodDefinition.fromJson(ORE_ID, translated));
        var container = containerJson("cargoverse:aui").getAsJsonObject();
        container.add("allowed_cargo_classes", json("[\"future\"]"));
        assertThrows(IllegalArgumentException.class, () ->
            CargoContainerDefinition.fromJson(CONTAINER_ID, container));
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
    void rejectsRemovedContainerBaseValue() {
        com.google.gson.JsonObject container = containerJson(
            "cargoverse:aui").getAsJsonObject();
        container.addProperty("base_value", 800);

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () ->
                CargoContainerDefinition.fromJson(CONTAINER_ID, container));

        assertTrue(error.getMessage().contains("Removed cargo container field base_value"));
        assertTrue(error.getMessage().contains("currency_cost"));
    }

    @Test
    void rejectsRemovedContainerDurability() {
        com.google.gson.JsonObject container = containerJson(
            "cargoverse:aui").getAsJsonObject();
        container.addProperty("max_durability", 100.0D);

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () ->
                CargoContainerDefinition.fromJson(CONTAINER_ID, container));

        assertTrue(error.getMessage().contains(
            "Removed cargo container field max_durability"));
        assertTrue(error.getMessage().contains("no longer have durability"));
    }

    @Test
    void rejectsRemovedConcreteCargoWhitelist() {
        com.google.gson.JsonObject container = containerJson(
            "cargoverse:aui").getAsJsonObject();
        container.remove("allowed_cargo_classes");
        container.add("allowed_cargo", json(
            "[\"cargoverse:raw_resource/ore\"]"));

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () ->
                CargoContainerDefinition.fromJson(CONTAINER_ID, container));

        assertTrue(error.getMessage().contains(
            "Removed cargo container field allowed_cargo"));
        assertTrue(error.getMessage().contains("allowed_cargo_classes"));
    }

    @Test
    void rejectsRemovedManufacturerValueMultiplier() {
        com.google.gson.JsonObject manufacturer = neutralManufacturerJson()
            .getAsJsonObject();
        com.google.gson.JsonObject traits = new com.google.gson.JsonObject();
        traits.addProperty("value_multiplier", 1.2D);
        manufacturer.add("container_traits", traits);

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () ->
                ManufacturerDefinition.fromJson(MANUFACTURER_ID,
                    manufacturer));

        assertTrue(error.getMessage().contains("Removed manufacturer field value_multiplier"));
        assertTrue(error.getMessage().contains("currency_cost"));
    }

    @Test
    void rejectsRemovedManufacturerDurabilityMultiplier() {
        com.google.gson.JsonObject manufacturer = neutralManufacturerJson()
            .getAsJsonObject();
        com.google.gson.JsonObject traits = new com.google.gson.JsonObject();
        traits.addProperty("durability_multiplier", 1.2D);
        manufacturer.add("container_traits", traits);

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () ->
                ManufacturerDefinition.fromJson(MANUFACTURER_ID,
                    manufacturer));

        assertTrue(error.getMessage().contains(
            "Removed manufacturer field durability_multiplier"));
        assertTrue(error.getMessage().contains("no longer have durability"));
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
              "trade_currency": "cargoverse:void_byte",
              "dispatch_points": 2,
              "capacity": 20,
              "empty_mass": 1.0,
              "allowed_cargo_classes": ["raw_resource"],
              "design_defects": [
                { "id": "cargoverse:cold_chain", "damage_per_second": 1.0 }
              ]
            }
            """);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            CargoDataSet.fromJson(
                goods,
                Map.of(CONTAINER_ID, container),
                Map.of(MANUFACTURER_ID, neutralManufacturerJson())));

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

        CargoDataSet data = CargoDataSet.fromJson(goods, containers, manufacturers);

        Map<String, String> starterModels = Map.of(
            "aui_basic", "aui/atlas_sd_s", "spl_basic", "spl/courier_mc_s",
            "dmc_basic", "dmc/boreal_sd_m", "oasis_basic", "vbs/harvest_lm_s",
            "hec_basic", "hec/apollo_sd_s", "hri_basic", "hri/explorer_si_s",
            "bds_basic", "bds/sentinel_mc_s", "rex_basic", "rex/salvage_lm_s");
        var starterJson = cn.or15.cargoverse.trade.TradePointTestData.bundled(
            cn.or15.cargoverse.registration.StarterContainerDefinition.DIRECTORY);
        assertEquals(starterModels.keySet().stream().map(CargoDataSetTest::id)
            .collect(java.util.stream.Collectors.toSet()), starterJson.keySet());
        Set<ResourceLocation> starterManufacturers = new java.util.HashSet<>();
        for (var entry : starterModels.entrySet()) {
            var starter = cn.or15.cargoverse.registration.StarterContainerDefinition.fromJson(
                id("starter_containers/" + entry.getKey()), starterJson.get(id(entry.getKey())).getAsJsonObject());
            assertEquals(id(entry.getValue()), starter.containerDefinition());
            var model = data.container(starter.containerDefinition()).orElseThrow();
            assertTrue(starterManufacturers.add(model.manufacturer()), "One starter per manufacturer");
            assertEquals(entry.getKey().equals("dmc_basic") ? "M" : "S", model.sizeClass().name());
            assertTrue(model.dispatchPoints() > 0, "Ordinary copies must retain their model cost");
        }
        assertEquals(manufacturers.keySet(), starterManufacturers);
        Map<String, String> registrations = Map.of(
            "aui_industry", "aui_basic", "spl_logistics", "spl_basic",
            "dmc_mining", "dmc_basic", "oasis_agriculture", "oasis_basic",
            "hec_energy", "hec_basic", "hri_research", "hri_basic",
            "bds_defense", "bds_basic", "rex_exchange", "rex_basic");
        var registrationJson = cn.or15.cargoverse.trade.TradePointTestData.bundled(
            cn.or15.cargoverse.registration.RegistrationPointDefinition.DIRECTORY);
        assertEquals(registrations.keySet().stream().map(CargoDataSetTest::id)
            .collect(java.util.stream.Collectors.toSet()), registrationJson.keySet());
        for (var entry : registrations.entrySet()) {
            var registration = cn.or15.cargoverse.registration.RegistrationPointDefinition.fromJson(
                id(entry.getKey()), registrationJson.get(id(entry.getKey())).getAsJsonObject());
            assertEquals(id("starter_containers/" + entry.getValue()), registration.starterContainer());
            assertEquals("S", registration.initialLicenseLevel());
        }

        var resourceTables = cn.or15.cargoverse.trade.resource.ResourceTables.fromJson(
            cn.or15.cargoverse.trade.TradePointTestData.bundled(
                cn.or15.cargoverse.trade.resource.ResourceTableDefinition.DIRECTORY), data);
        var points = cn.or15.cargoverse.trade.TradePointDefinitionReloadListener.parseDefinitions(
            cn.or15.cargoverse.trade.TradePointTestData.bundled(
                cn.or15.cargoverse.trade.TradePointDefinition.DIRECTORY), resourceTables);
        assertEquals(42, points.size());
        assertFalse(points.containsKey(id("resource/general/default")));
        assertEquals(42, resourceTables.all().size());
        Set<ResourceLocation> supplied = new java.util.HashSet<>();
        Set<ResourceLocation> acquired = new java.util.HashSet<>();
        Set<ResourceLocation> boundRegistrations = new java.util.HashSet<>();
        Map<ResourceLocation, ResourceLocation> registrationByManufacturer = Map.of(
            id("aui"), id("aui_industry"),
            id("spl"), id("spl_logistics"),
            id("dmc"), id("dmc_mining"),
            id("vbs"), id("oasis_agriculture"),
            id("hec"), id("hec_energy"),
            id("hri"), id("hri_research"),
            id("bds"), id("bds_defense"),
            id("rex"), id("rex_exchange"));
        Map<ResourceLocation, Integer> sitesPerManufacturer = new LinkedHashMap<>();
        int finiteBatches = 0;
        int demandOnlySites = 0;
        for (var point : points.values()) {
            if (point.id().getPath().contains("/test_station/")) continue;
            if (point.manufacturer() != null) {
                assertTrue(manufacturers.containsKey(point.manufacturer()));
                sitesPerManufacturer.merge(point.manufacturer(), 1, Integer::sum);
            }
            assertEquals(point.id(), point.resourceTable(), "Each site owns its resource table");
            var siteCatalog = resourceTables.resolve(point.resourceTable()).orElseThrow();
            if (siteCatalog.sales().isEmpty()) demandOnlySites++;
            for (var sale : siteCatalog.sales()) {
                supplied.add(sale.cargoGood());
                assertTrue(sale.createInventory());
                assertTrue(sale.initialAmount() > 0, "New sites must offer an initial shipment");
                if (sale.dailyRestockPerGood() == 0) {
                    finiteBatches++;
                    assertEquals(5D, sale.initialAmount());
                    assertEquals(5D, sale.capacityPerGood());
                }
            }
            for (var acquisition : siteCatalog.acquisitions()) {
                acquired.add(acquisition.cargoGood());
            }
            assertTrue(Set.of("registration_point", "cargo_manufacturing_platform")
                .containsAll(point.modules().keySet()));
            var workshop = point.modules().get("cargo_manufacturing_platform");
            if (workshop != null) {
                assertEquals(0, workshop.minProsperityLevel());
                assertEquals(1, workshop.definitionsPool().size());
                assertEquals(point.id(), workshop.definitionsPool().getFirst().definition());
            }
            var registration = point.modules().get("registration_point");
            boolean groundStation = point.id().getPath().contains(
                "/ground_station/");
            if (point.manufacturer() != null && !groundStation) {
                assertNotNull(registration,
                    "Every manufacturer-operated sky station must offer registration: "
                        + point.id());
                assertEquals(0, registration.minProsperityLevel());
                assertEquals(1, registration.definitionsPool().size());
                var registrationId = registration.definitionsPool().getFirst().definition();
                assertTrue(registrationJson.containsKey(registrationId));
                assertEquals(registrationByManufacturer.get(point.manufacturer()),
                    registrationId, "Registration issuer must match manufacturer");
                boundRegistrations.add(registrationId);
            } else {
                assertNull(registration,
                    "Ground stations and independent sites do not host registration services");
            }
        }
        var formalGoods = data.goods().stream().filter(good -> good.cargoClass() != CargoClass.NONE)
            .map(CargoGoodDefinition::id).collect(java.util.stream.Collectors.toSet());
        assertEquals(formalGoods, supplied);
        assertEquals(formalGoods, acquired);
        assertEquals(manufacturers.keySet(), sitesPerManufacturer.keySet());
        assertTrue(sitesPerManufacturer.values().stream().allMatch(count -> count >= 3));
        assertEquals(registrationJson.keySet(), boundRegistrations);
        assertEquals(7, finiteBatches);
        assertEquals(0, demandOnlySites, "Every bundled site now offers a source or return shipment");
        var shops = cn.or15.cargoverse.shop.ItemShopDefinitionReloadListener
            .parseDefinitions(cn.or15.cargoverse.trade.TradePointTestData.bundled(
                cn.or15.cargoverse.shop.ItemShopDefinitionReloadListener.DIRECTORY), data);
        assertEquals(Set.of(id("resource/general/default_shop")), shops.keySet());
        var manufacturing = cn.or15.cargoverse.manufacturing.CargoManufacturingPlatformDefinitionReloadListener
            .parseDefinitions(cn.or15.cargoverse.trade.TradePointTestData.bundled(
                cn.or15.cargoverse.manufacturing.CargoManufacturingPlatformDefinitionReloadListener.DIRECTORY), data);
        var manufacturingPoints = points.values().stream()
            .filter(point -> !point.id().getPath().contains("/test_station/"))
            .filter(point -> point.modules().containsKey("cargo_manufacturing_platform"))
            .map(cn.or15.cargoverse.trade.TradePointDefinition::id)
            .collect(java.util.stream.Collectors.toSet());
        var formalManufacturing = new java.util.HashSet<>(manufacturing.keySet());
        formalManufacturing.remove(id("market/test_station/all_containers"));
        assertEquals(manufacturingPoints, formalManufacturing);
        assertEquals(153, manufacturing.values().stream().mapToInt(value -> value.recipes().size()).sum());
        var recipes = manufacturing.get(id("market/test_station/all_containers")).recipes();
        assertEquals(60, recipes.size());
        var recipe = recipes.stream().filter(value -> value.cargoContainerDefinition()
            .equals(id("aui/atlas_sd_s"))).findFirst().orElseThrow();
        assertEquals(id("aui/atlas_sd_s"), recipe.cargoContainerDefinition());
        assertEquals(80, recipe.currencyCost().amount());
        assertEquals("S", recipe.requiredLicenseLevel());
        assertEquals(0, recipe.minProsperityLevel());
        assertEquals(4, recipe.itemCosts().size());

        assertEquals(108, data.goods().size());
        assertEquals(4, data.goods().stream().filter(good -> good.cargoClass() == CargoClass.NONE).count());
        for (CargoClass cargoClass : CargoClass.values()) {
            assertTrue(data.goods().stream().filter(good -> good.cargoClass() == cargoClass).count() >= 4,
                "Missing goods for class " + cargoClass);
        }
        assertTrue(data.good(ORE_ID).isEmpty(), "Legacy generic ore must not remain registered");
        Set<ResourceLocation> iconLocations = new java.util.HashSet<>();
        Set<String> iconPixels = new java.util.HashSet<>();
        for (var good : data.goods()) {
            assertEquals(Math.rint(good.unitMass()), good.unitMass(), good.id().toString());
            assertEquals(Math.rint(good.licenseExperiencePerUnit()), good.licenseExperiencePerUnit(), good.id().toString());
            assertEquals(Math.rint(good.prosperityExperiencePerUnit()), good.prosperityExperiencePerUnit(), good.id().toString());
            var icon = good.icon();
            assertTrue(icon != null, "Missing bundled icon for " + good.id());
            assertTrue(iconLocations.add(icon), "Bundled goods must have distinct icons: " + good.id());
            String iconPath = "assets/" + icon.getNamespace() + "/" + icon.getPath();
            try (var stream = getClass().getClassLoader().getResourceAsStream(iconPath)) {
                assertTrue(stream != null, "Missing bundled texture " + iconPath);
                var image = javax.imageio.ImageIO.read(stream);
                assertTrue(image != null, "Unreadable PNG " + iconPath);
                assertEquals(32, image.getWidth(), iconPath);
                assertEquals(32, image.getHeight(), iconPath);
                assertTrue(image.getColorModel().hasAlpha(), "No transparency in " + iconPath);
                int[] pixels = image.getRGB(0, 0, 32, 32, null, 0, 32);
                assertTrue(java.util.Arrays.stream(pixels).anyMatch(pixel -> (pixel >>> 24) == 0),
                    "No transparent padding in " + iconPath);
                assertTrue(java.util.Arrays.stream(pixels).anyMatch(pixel -> (pixel >>> 24) > 0),
                    "Empty sprite " + iconPath);
                assertTrue(iconPixels.add(java.util.Arrays.toString(pixels)),
                    "Duplicate sprite content for " + good.id());
            }
            String exactTag = "ingredient." + good.id().getPath().replace('/', '.');
            assertTrue(good.tags().contains(exactTag), "Missing exact ingredient tag for " + good.id());
            assertEquals(1, data.goods().stream().filter(candidate -> candidate.tags().contains(exactTag)).count(),
                "Ingredient tag must identify exactly one good: " + exactTag);
            assertTrue(good.transportRequirements().size() <= 2, "Too many transport requirements for " + good.id());
            if (good.cargoClass() == CargoClass.NONE) {
                assertEquals(0, good.baseValue());
                assertTrue(resourceTables.all().stream()
                    .map(table -> resourceTables.resolve(table.id()).orElseThrow())
                    .flatMap(table -> table.sales().stream())
                    .noneMatch(entry -> entry.cargoGood().equals(good.id())),
                    "Reserved good must not have a bundled sale listing: " + good.id());
            }
        }
        assertEquals(8, data.manufacturers().size());
        assertEquals(60, data.containers().size());
        // Check the source inventory too: a stale retired JSON must not silently load alongside the manifest.
        var containerRoot = java.nio.file.Path.of("src/main/resources/data/cargoverse/cargo_containers");
        try (var files = java.nio.file.Files.walk(containerRoot)) {
            Set<String> sourceIds = files.filter(path -> path.toString().endsWith(".json"))
                .map(path -> containerRoot.relativize(path).toString().replace('\\', '/'))
                .map(path -> path.substring(0, path.length() - 5))
                .collect(java.util.stream.Collectors.toSet());
            assertEquals(Set.of(BUNDLED_CONTAINER_PATHS), sourceIds);
        }
        Set<ResourceLocation> placeholders = Set.of();
        for (CargoContainerDefinition container : data.containers()) {
            boolean placeholder = placeholders.contains(container.id());
            assertEquals(placeholder, container.tags().contains("placeholder_structure"), container.id().toString());
            if (placeholder) {
                assertEquals(id("cargo/aui/atlas/aui_atlas_sd_s"), container.template());
            } else {
                String[] parts = container.id().getPath().split("/");
                String family = parts[1].substring(0, parts[1].indexOf('_'));
                assertEquals(id("cargo/" + parts[0] + "/" + family + "/" + parts[0] + "_" + parts[1]),
                    container.template(), "Each completed model must use its own template");
            }
            assertTrue(container.designDefects().isEmpty(), container.id().toString());
            assertTrue(!container.specialDesigns().contains(id("time_limit")), container.id().toString());
            assertTrue(!container.supports(CargoClass.NONE), container.id().toString());
        }
        var hematite = id("cargoverse:raw_resource/hematite_ore");
        assertEquals(110, data.resolveContainer(CONTAINER_ID, hematite).orElseThrow().capacity());
        assertEquals(156, data.resolveContainer(id("dmc/boreal_sd_m"), hematite).orElseThrow().capacity());
        assertEquals(150, data.resolveContainer(id("vbs/harvest_lm_m"), id("cargoverse:agriculture/bagged_wheat")).orElseThrow().capacity());
        assertEquals(32, data.resolveEmptyContainer(id("hri/archive_si_s")).orElseThrow().capacity());
        for (String manufacturer : new String[]{"aui", "spl", "dmc", "vbs", "hec", "hri", "bds", "rex"}) {
            assertTrue(data.containers().stream().anyMatch(container -> container.manufacturer().equals(id(manufacturer))),
                "Missing baseline container for " + manufacturer);
        }
        for (ResourceLocation goodId : goods.keySet()) {
            CargoClass cargoClass = data.good(goodId).orElseThrow().cargoClass();
            if (cargoClass == CargoClass.NONE) continue; // Registered reserves are not deployed cargo.
            assertTrue(data.containers().stream().anyMatch(container -> container.supports(cargoClass)),
                "No baseline container supports " + goodId);
        }
        for (CargoContainerDefinition container : data.containers()) {
            int expectedDispatchPoints = switch (container.sizeClass()) {
                case S -> 1;
                case M -> 2;
                case L -> 4;
                case X -> 6;
                case XL -> 8;
                case SP -> throw new AssertionError("No first-version SP dispatch mapping");
            };
            assertEquals(expectedDispatchPoints, container.dispatchPoints(),
                "Unexpected dispatch cost for " + container.id());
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
              "trade_currency": "cargoverse:void_byte",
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
              "trade_currency": "cargoverse:void_byte",
              "dispatch_points": 2,
              "capacity": 20,
              "empty_mass": 45.0,
              "allowed_cargo_classes": ["raw_resource"],
              "cargo_class_capacity_modifiers": {"raw_resource": 1.3}
            }
            """.formatted(manufacturer));
    }

    private static JsonElement neutralManufacturerJson() {
        return json("""
            {
              "schema_version": 1,
              "code": "AUI",
              "display_name": { "text": "AUI" },
              "reputation": {
                "levels": [{"level":0,"required_points":0,"display_name":"Neutral","buy_price_modifier":1,"sell_price_modifier":1}],
                "trade_contribution":{"value_per_point":100,"cargo_class_preferences":{}}
              }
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
