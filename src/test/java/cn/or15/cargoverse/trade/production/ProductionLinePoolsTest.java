package cn.or15.cargoverse.trade.production;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ProductionLinePoolsTest {
    private static final ResourceLocation POOL = id("cargoverse:resource/agriculture/wheat");
    private static final ResourceLocation WHEAT = id("cargoverse:agriculture/wheat");
    private static final ResourceLocation FERTILIZER = id("cargoverse:chemical_material/fertilizer");
    private static final ResourceLocation ENERGY = id("cargoverse:energy_fuel/battery");
    private static final Set<ResourceLocation> CURRENCIES = Set.of(id("cargoverse:enderite"));

    @Test
    void readsUserSchemaAndCalculatesPerBatchConsumptionWithoutRounding() {
        var pools = compile(pool(line("wheat_basic", 1, 1, 1, 12,
            input(0.5, "all", "[\"fertilizer\"]"), input(1, "any", "[\"energy\"]"))));
        var result = pools.draw(POOL, 1, 1, RandomSource.create(1)).orElseThrow();
        assertEquals("wheat_basic", result.lineId());
        assertEquals("测试生产线", result.displayName());
        assertEquals(POOL, result.poolId());
        assertEquals(WHEAT, result.output().cargoGood());
        assertEquals(12, result.output().amount());
        assertEquals(Map.of(FERTILIZER, 6.0, ENERGY, 12.0), result.inputAmounts());
        assertEquals(0.5, result.inputs().getFirst().consumptionRate());
        assertThrows(UnsupportedOperationException.class, () -> result.inputs().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.inputAmounts().clear());
        var fractional = compile(pool(line("fractional", 1, 0, 0, 1.5, input(0.5, "all", "[\"fertilizer\"]"))))
            .draw(POOL, 0, 0, RandomSource.create(1)).orElseThrow();
        assertEquals(0.75, fractional.inputAmounts().get(FERTILIZER));
    }

    @Test
    void allRequiresExactUnorderedTagSetAndInclusiveTechnologyRange() {
        var selector = selector("all", "[\"fertilizer\",\"organic\"]", 1, 2);
        assertTrue(selector.matches(good(1, "[\"organic\",\"fertilizer\"]")));
        assertTrue(selector.matches(good(2, "[\"fertilizer\",\"organic\"]")));
        assertFalse(selector.matches(good(0, "[\"fertilizer\",\"organic\"]")));
        assertFalse(selector.matches(good(3, "[\"fertilizer\",\"organic\"]")));
        assertFalse(selector.matches(good(1, "[\"fertilizer\"]")));
        assertFalse(selector.matches(good(1, "[\"fertilizer\",\"organic\",\"extra\"]")));
    }

    @Test
    void anyRequiresIntersectionWhileEmptyTagsAreWildcardForBothModes() {
        assertTrue(selector("any", "[\"energy\",\"organic\"]", 0, 2).matches(good(2, "[\"energy\",\"battery\"]")));
        assertFalse(selector("any", "[\"energy\"]", 0, 2).matches(good(2, "[\"Energy\"]")));
        for (String mode : new String[]{"all", "any"}) {
            assertTrue(selector(mode, "[]", 0, 2).matches(good(2, "[]")));
            assertTrue(selector(mode, "[]", 0, 2).matches(good(2, "[\"anything\"]")));
            assertFalse(selector(mode, "[]", 0, 2).matches(good(3, "[]")));
        }
        var omitted = json("{\"tags\":[\"energy\"],\"min_tech_level\":0,\"max_tech_level\":2}");
        assertEquals(CargoGoodSelector.MatchMode.ALL, CargoGoodSelector.fromJson(omitted, "test").matchMode());
    }

    @Test
    void unknownCargoClassStillParticipatesInTagSelectionAsNone() {
        var unknownId = id("addon:future/fertilizer");
        var goods = goodsJson();
        goods.remove(FERTILIZER);
        goods.put(unknownId, goodJson(2, "[\"fertilizer\"]"));
        var data = data(goods);
        assertEquals(CargoClass.NONE, data.good(unknownId).orElseThrow().cargoClass());
        var pools = ProductionLinePools.fromJson(Map.of(POOL, pool(line("fallback", 1, 0, 0, 12,
            input(0.5, "all", "[\"fertilizer\"]")))), data);
        assertEquals(Map.of(unknownId, 6.0), pools.draw(POOL, 0, 0, RandomSource.create(1)).orElseThrow().inputAmounts());
    }

    @Test
    void validatesSelectorsWithoutSilentlyBroadeningMalformedFilters() {
        for (String raw : new String[]{
            "{\"match_mode\":\"other\",\"min_tech_level\":0,\"max_tech_level\":2}",
            "{\"match_mode\":null,\"min_tech_level\":0,\"max_tech_level\":2}",
            "{\"tags\":[\"x\",\" x \"],\"min_tech_level\":0,\"max_tech_level\":2}",
            "{\"tags\":[1],\"min_tech_level\":0,\"max_tech_level\":2}",
            "{\"tags\":null,\"min_tech_level\":0,\"max_tech_level\":2}",
            "{\"min_tech_level\":2,\"max_tech_level\":1}",
            "{\"min_tech_level\":-1,\"max_tech_level\":2}",
            "{\"min_tech_level\":0.5,\"max_tech_level\":2}",
            "{\"min_tech_level\":0,\"max_tech_level\":\"2\"}", "{}"}) {
            assertThrows(IllegalArgumentException.class, () -> CargoGoodSelector.fromJson(json(raw), "test"), raw);
        }
    }

    @Test
    void enforcesBothLineLevelGatesButNotOutputGoodsTechnologyLevel() {
        var pools = compile(pool(line("gated", 1, 1, 1, 12)));
        assertTrue(pools.draw(POOL, 0, 1, RandomSource.create(1)).isEmpty());
        assertTrue(pools.draw(POOL, 1, 0, RandomSource.create(1)).isEmpty());
        assertTrue(pools.draw(POOL, 1, 1, RandomSource.create(1)).isPresent());
        assertTrue(pools.draw(POOL, 5, 5, RandomSource.create(1)).isPresent());
    }

    @Test
    void zeroWeightNeverDrawsAndEmptyOrUnavailablePoolsHaveNoImplicitFallback() {
        var pools = compile(pool(line("zero", 0, 0, 0, 6)));
        assertEquals(1, pools.get(POOL).orElseThrow().lines().size());
        assertTrue(pools.draw(POOL, 9, 9, RandomSource.create(1)).isEmpty());
        assertTrue(compile(pool()).draw(POOL, 9, 9, RandomSource.create(1)).isEmpty());
        assertTrue(pools.draw(id("addon:market/test/missing"), 9, 9, RandomSource.create(1)).isEmpty());
    }

    @Test
    void weightsAffectFrequencyAndVeryLargeWeightsDoNotOverflow() {
        var pools = compile(pool(line("one", 1, 0, 0, 1), line("three", 3, 0, 0, 1), line("zero", 0, 0, 0, 1)));
        var random = RandomSource.create(12345);
        int three = 0;
        for (int i = 0; i < 4000; i++) {
            String selected = pools.draw(POOL, 0, 0, random).orElseThrow().lineId();
            assertNotEquals("zero", selected);
            if (selected.equals("three")) three++;
        }
        assertTrue(three > 2800 && three < 3200, "3:1 weights should draw near 75%, got " + three);
        var huge = compile(pool(line("huge1", Double.MAX_VALUE, 0, 0, 1), line("huge2", Double.MAX_VALUE, 0, 0, 1)));
        Set<String> selected = new java.util.HashSet<>();
        for (int i = 0; i < 30; i++) selected.add(huge.draw(POOL, 0, 0, random).orElseThrow().lineId());
        assertEquals(Set.of("huge1", "huge2"), selected);
    }

    @Test
    void selectorsWithoutCandidatesExcludeTheLineButDoNotInvalidateThePool() {
        var missing = line("missing", 100, 0, 0, 12, input(1, "any", "[\"not_defined_yet\"]"));
        assertTrue(compile(pool(missing)).draw(POOL, 0, 0, RandomSource.create(1)).isEmpty());
        var pools = compile(pool(missing, line("natural", 1, 0, 0, 6)));
        var result = pools.draw(POOL, 0, 0, RandomSource.create(1)).orElseThrow();
        assertEquals("natural", result.lineId());
        assertTrue(result.inputs().isEmpty());
        assertTrue(result.inputAmounts().isEmpty());
    }

    @Test
    void repeatedGoodSelectionsAccumulateConsumptionAndZeroRateConsumesNothing() {
        var pools = compile(pool(line("merged", 1, 0, 0, 12,
            input(0.5, "all", "[\"fertilizer\"]"), input(1, "any", "[\"fertilizer\"]"),
            input(0, "any", "[\"energy\"]"))));
        var result = pools.draw(POOL, 0, 0, RandomSource.create(1)).orElseThrow();
        assertEquals(3, result.inputs().size());
        assertEquals(Map.of(FERTILIZER, 18.0), result.inputAmounts());
    }

    @Test
    void newRegistryUsesNewMetadataWhilePreviousRegistryRemainsImmutable() {
        var definition = pool(line("chosen", 1, 0, 0, 12, input(1, "all", "[\"fertilizer\"]")));
        var goods = goodsJson();
        var old = ProductionLinePools.fromJson(Map.of(POOL, definition), data(goods));
        goods.get(FERTILIZER).getAsJsonObject().add("tags", JsonParser.parseString("[\"different\"]"));
        var replacement = id("addon:chemical_material/new_fertilizer");
        goods.put(replacement, goodJson(1, "[\"fertilizer\"]"));
        var reloaded = ProductionLinePools.fromJson(Map.of(POOL, definition), data(goods));
        assertEquals(Map.of(replacement, 12.0), reloaded.draw(POOL, 0, 0, RandomSource.create(1)).orElseThrow().inputAmounts());
        assertEquals(Map.of(FERTILIZER, 12.0), old.draw(POOL, 0, 0, RandomSource.create(1)).orElseThrow().inputAmounts());
        assertThrows(UnsupportedOperationException.class, () -> old.all().clear());
        assertThrows(UnsupportedOperationException.class, () -> old.get(POOL).orElseThrow().lines().clear());
    }

    @Test
    void rejectsMissingOutputEvenWhenWeightIsZeroAndAllowsRemovingWholePool() {
        var goods = goodsJson();
        goods.remove(WHEAT);
        var error = assertThrows(IllegalArgumentException.class, () -> ProductionLinePools.fromJson(
            Map.of(POOL, pool(line("zero", 0, 0, 0, 6))), data(goods)));
        assertTrue(error.getMessage().contains(WHEAT.toString()));
        assertTrue(error.getMessage().contains(POOL.toString()));
        assertTrue(ProductionLinePools.fromJson(Map.of(), data(goods)).all().isEmpty());
    }

    @Test
    void resolvesIndependentPoolAndTradePointIdsInAllGroups() {
        Map<ResourceLocation, JsonElement> resources = new LinkedHashMap<>();
        for (String group : new String[]{"resource","factory","market"})
            resources.put(id("addon:"+group+"/test/example"),pool(line("same_local_id",1,0,0,6)));
        var pools = ProductionLinePools.fromJson(resources,data(goodsJson()));
        assertEquals(3,pools.all().size());
        var points = TradePointDefinitionReloadListener.parseDefinitions(Map.of(
            id("addon:resource/general/default"),cn.or15.cargoverse.trade.TradePointTestData.config()),pools);
        assertEquals(Set.of(id("addon:resource/general/default")),points.keySet());
        assertTrue(TradePointDefinitionReloadListener.parseDefinitions(Map.of(),pools).isEmpty());
    }

    @Test
    void rejectsInvalidPathsVersionsDuplicateLineIdsAndMalformedObjects() {
        var line = line("same", 1, 0, 0, 6);
        for (String path : new String[]{"addon:other/category/test", "addon:resource/test", "addon:resource//test"}) {
            assertThrows(IllegalArgumentException.class, () -> ProductionLinePoolDefinition.fromJson(id(path), pool(line)));
        }
        assertThrows(IllegalArgumentException.class, () -> compile(pool(line, line)));
        for (String raw : new String[]{"{}", "{\"schema_version\":2,\"lines\":[]}",
            "{\"schema_version\":1,\"lines\":null}", "{\"schema_version\":1,\"lines\":[1]}",
            "{\"schema_version\":1,\"lines\":[{}]}"}) {
            assertThrows(IllegalArgumentException.class, () -> compile(json(raw)), raw);
        }
        var translation = line.deepCopy();
        translation.add("display_name", json("{\"translate\":\"not.a.key\"}"));
        assertThrows(IllegalArgumentException.class, () -> compile(pool(translation)));
        var malformedOutput = line.deepCopy();
        malformedOutput.getAsJsonObject("output").addProperty("cargo_good", "agriculture/wheat");
        assertThrows(IllegalArgumentException.class, () -> compile(pool(malformedOutput)));
    }

    @Test
    void rejectsInvalidNumericFieldsIncludingOverflowInsteadOfClamping() {
        for (String field : new String[]{"weight", "min_prosperity_level", "tech_level"}) {
            for (String invalid : new String[]{"-1", "\"1\"", "null", "1e309"}) {
                var line = line("invalid", 1, 0, 0, 12);
                line.add(field, JsonParser.parseString(invalid));
                assertThrows(IllegalArgumentException.class, () -> compile(pool(line)), field + "=" + invalid);
            }
        }
        for (String invalid : new String[]{"0", "-1", "\"12\"", "null", "1e309"}) {
            var line = line("invalid", 1, 0, 0, 12);
            line.getAsJsonObject("output").add("amount", JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class, () -> compile(pool(line)));
        }
        for (String invalid : new String[]{"-1", "\"0.5\"", "null", "1e309"}) {
            var input = input(1, "all", "[]");
            input.add("consumption_rate", JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class, () -> compile(pool(line("invalid", 1, 0, 0, 12, input))));
        }
        assertThrows(IllegalArgumentException.class, () -> compile(pool(line("overflow", 1, 0, 0, Double.MAX_VALUE,
            input(1, "all", "[]"), input(1, "all", "[]")))));
    }

    @Test
    void equalSeedsChooseSameInputsRegardlessOfGoodsMapOrder() {
        var forward = goodsJson();
        forward.put(id("addon:chemical_material/fertilizer"), goodJson(2, "[\"fertilizer\"]"));
        Map<ResourceLocation, JsonElement> reversed = new LinkedHashMap<>();
        forward.sequencedEntrySet().reversed().forEach(entry -> reversed.put(entry.getKey(), entry.getValue()));
        var definition = Map.<ResourceLocation, JsonElement>of(POOL, pool(line("choose", 1, 0, 0, 12,
            input(1, "all", "[\"fertilizer\"]"))));
        var first = ProductionLinePools.fromJson(definition, data(forward));
        var second = ProductionLinePools.fromJson(definition, data(reversed));
        assertEquals(first.draw(POOL, 0, 0, RandomSource.create(42)), second.draw(POOL, 0, 0, RandomSource.create(42)));
    }

    private static CargoGoodSelector selector(String mode, String tags, int min, int max) {
        return CargoGoodSelector.fromJson(json("{\"match_mode\":\"" + mode + "\",\"tags\":" + tags
            + ",\"min_tech_level\":" + min + ",\"max_tech_level\":" + max + "}"), "test");
    }

    private static CargoGoodDefinition good(int tech, String tags) { return CargoGoodDefinition.fromJson(FERTILIZER, goodJson(tech, tags)); }

    private static LinkedHashMap<ResourceLocation, JsonElement> goodsJson() {
        var goods = new LinkedHashMap<ResourceLocation, JsonElement>();
        goods.put(WHEAT, goodJson(2, "[\"food\"]"));
        goods.put(FERTILIZER, goodJson(2, "[\"fertilizer\"]"));
        goods.put(ENERGY, goodJson(1, "[\"energy\",\"battery\"]"));
        return goods;
    }

    private static JsonObject goodJson(int tech, String tags) {
        return json("""
            {"schema_version":1,"display_name":"测试货物","tech_level":%d,"tags":%s,
             "trade_currency":"cargoverse:enderite","unit_mass":2,"base_value":10,
             "license_experience_per_unit":1,"prosperity_experience_per_unit":0.5,"base_integrity":100,
             "transport_requirements":[]}
            """.formatted(tech, tags));
    }

    private static JsonObject line(String id, double weight, int prosperity, int tech, double amount, JsonObject... inputs) {
        var line = json("""
            {"weight":%s,"id":"%s","display_name":"测试生产线","min_prosperity_level":%d,"tech_level":%d,
             "output":{"cargo_good":"cargoverse:agriculture/wheat","amount":%s},"inputs":[]}
            """.formatted(weight, id, prosperity, tech, amount));
        for (var input : inputs) line.getAsJsonArray("inputs").add(input);
        return line;
    }

    private static JsonObject input(double rate, String mode, String tags) {
        return json("{\"consumption_rate\":" + rate + ",\"selector\":{\"match_mode\":\"" + mode
            + "\",\"tags\":" + tags + ",\"min_tech_level\":0,\"max_tech_level\":2}}");
    }

    private static JsonObject pool(JsonObject... lines) {
        var pool = json("{\"schema_version\":1,\"lines\":[]}");
        for (var line : lines) pool.getAsJsonArray("lines").add(line);
        return pool;
    }

    private static ProductionLinePools compile(JsonObject pool) { return ProductionLinePools.fromJson(Map.of(POOL, pool), data(goodsJson())); }
    private static CargoDataSet data(Map<ResourceLocation, JsonElement> goods) { return CargoDataSet.fromJson(goods, Map.of(), Map.of(), CURRENCIES); }
    private static ResourceLocation id(String id) { return ResourceLocation.parse(id); }
    private static JsonObject json(String raw) { return JsonParser.parseString(raw).getAsJsonObject(); }
}
