package cn.or15.cargoverse.trade;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TradePointStructureBindingReloadListenerTest {
    private static final ResourceLocation POINT = id("addon:resource/general/point");

    @Test
    void parsesCompleteBindingsFromAllThreeRequiredCategories() {
        for (String category : new String[]{"factory", "market", "resource"}) {
            ResourceLocation point = id("addon:" + category + "/general/point");
            ResourceLocation source = id("addon:" + category + "/general/example");
            ResourceLocation structure = id("addon:" + category + "_structure");
            var bindings = TradePointStructureBindingReloadListener.parseDefinitions(
                Map.of(source, binding(structure.toString(), point.toString())),
                Map.of(point, TradePointDefinition.fromJson(point,
                    TradePointTestData.config()))
            );

            var binding = bindings.get(structure);
            assertEquals(category, binding.category());
            assertEquals(source, binding.sourceId());
            assertEquals(point, binding.definitions().getFirst().definition());
        }
    }

    @Test
    void rejectsIncompleteLegacyOrOutOfCategorySchemas() {
        Map<ResourceLocation, TradePointDefinition> points = Map.of(
            POINT, TradePointDefinition.fromJson(POINT, TradePointTestData.config()));
        Map<ResourceLocation, String> invalid = new LinkedHashMap<>();
        invalid.put(id("addon:resource/missing_version"), """
            {"structure":"addon:test","trade_point_definitions":[
              {"weight":1,"definition":"addon:resource/general/point"}]}
            """);
        invalid.put(id("addon:resource/legacy"), """
            {"structures_pool":"addon:test","trade_point_id":[
              {"weight":1,"id":"addon:resource/general/point"}]}
            """);
        invalid.put(id("addon:resource/empty"), """
            {"schema_version":1,"structure":"addon:test","trade_point_definitions":[]}
            """);
        invalid.put(id("addon:resource/zero_weight"), """
            {"schema_version":1,"structure":"addon:test","trade_point_definitions":[
              {"weight":0,"definition":"addon:resource/general/point"}]}
            """);
        invalid.put(id("addon:resource/fractional_weight"), """
            {"schema_version":1,"structure":"addon:test","trade_point_definitions":[
              {"weight":1.5,"definition":"addon:resource/general/point"}]}
            """);
        invalid.put(id("addon:resource/wrong_category"), """
            {"schema_version":1,"structure":"addon:test","trade_point_definitions":[
              {"weight":1,"definition":"addon:factory/general/point"}]}
            """);
        invalid.put(id("addon:other/unknown_category"), """
            {"schema_version":1,"structure":"addon:test","trade_point_definitions":[
              {"weight":1,"definition":"addon:resource/general/point"}]}
            """);
        invalid.put(id("addon:resource/unknown_field"), """
            {"schema_version":1,"structure":"addon:test","trade_point_definitions":[
              {"weight":1,"definition":"addon:resource/general/point"}],"extra":true}
            """);

        invalid.forEach((source, raw) -> assertThrows(IllegalArgumentException.class,
            () -> TradePointStructureBindingReloadListener.parseDefinitions(
                Map.of(source, JsonParser.parseString(raw)), points), source.toString()));
    }

    @Test
    void rejectsDanglingDefinitionsAndDuplicateWorldStructures() {
        assertThrows(IllegalArgumentException.class,
            () -> TradePointStructureBindingReloadListener.parseDefinitions(
                Map.of(id("addon:resource/dangling"), binding(
                    "addon:cloud_farm", "addon:resource/general/missing")),
                Map.of()));

        Map<ResourceLocation, JsonElement> duplicates = new LinkedHashMap<>();
        duplicates.put(id("addon:resource/first"), binding(
            "addon:cloud_farm", POINT.toString()));
        duplicates.put(id("addon:resource/second"), binding(
            "addon:cloud_farm", POINT.toString()));
        assertThrows(IllegalArgumentException.class,
            () -> TradePointStructureBindingReloadListener.parseDefinitions(duplicates,
                Map.of(POINT, TradePointDefinition.fromJson(POINT,
                    TradePointTestData.config()))));
    }

    private static JsonElement binding(String structure, String definition) {
        return JsonParser.parseString("""
            {"schema_version":1,"structure":"%s","trade_point_definitions":[
              {"weight":1,"definition":"%s"}]}
            """.formatted(structure, definition));
    }

    private static ResourceLocation id(String value) {
        return ResourceLocation.parse(value);
    }
}
