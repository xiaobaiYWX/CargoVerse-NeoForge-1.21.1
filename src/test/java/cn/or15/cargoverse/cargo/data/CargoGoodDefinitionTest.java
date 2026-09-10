package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CargoGoodDefinitionTest {
    private static final ResourceLocation ID = ResourceLocation.parse("cargoverse:mechanical_parts/create_mechanism");

    @Test
    void parsesProductionMetadataWithoutChangingTradeOrTransportFields() {
        var good = CargoGoodDefinition.fromJson(ID, validJson());
        assertEquals(ID, good.id());
        assertEquals(CargoClass.MECHANICAL_PARTS, good.cargoClass());
        assertEquals(2, good.techLevel());
        assertEquals(Set.of("mechanical_part", "create_component", "precision_component", "industrial_component"), good.tags());
        assertEquals("精密构件", good.displayName());
        assertNull(good.icon());
        assertEquals(ResourceLocation.parse("cargoverse:void_byte"), good.tradeCurrency());
        assertEquals(2.0D, good.unitMass());
        assertEquals(10, good.baseValue());
        assertEquals(1.0D, good.licenseExperiencePerUnit());
        assertEquals(0.5D, good.prosperityExperiencePerUnit());
        assertEquals(100.0D, good.baseIntegrity());
        assertEquals(ResourceLocation.parse("cargoverse:time_limit"), good.transportRequirements().getFirst().id());
        assertThrows(UnsupportedOperationException.class, () -> good.tags().add("changed"));
    }

    @Test
    void requiresNonNegativeIntegerTechLevel() {
        for (String invalid : new String[]{"-1", "1.5", "\"2\"", "true", "null", "2147483648"}) {
            var json = validJson();
            json.add("tech_level", JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class, () -> CargoGoodDefinition.fromJson(ID, json), invalid);
        }
        var missing = validJson();
        missing.remove("tech_level");
        assertThrows(IllegalArgumentException.class, () -> CargoGoodDefinition.fromJson(ID, missing));
        var zero = validJson();
        zero.addProperty("tech_level", 0);
        assertEquals(0, CargoGoodDefinition.fromJson(ID, zero).techLevel());
    }

    @Test
    void allowsEmptyOrOmittedTagsButRejectsMalformedAndDuplicateTags() {
        for (String invalid : new String[]{"{}", "null", "\"create_component\"", "[1]", "[true]", "[null]",
            "[\"\"]", "[\"   \"]", "[\"create_component\", \" create_component \"]"}) {
            var json = validJson();
            json.add("tags", JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class, () -> CargoGoodDefinition.fromJson(ID, json), invalid);
        }
        var json = validJson();
        json.add("tags", JsonParser.parseString("[]"));
        assertTrue(CargoGoodDefinition.fromJson(ID, json).tags().isEmpty());
        json.remove("tags");
        assertTrue(CargoGoodDefinition.fromJson(ID, json).tags().isEmpty());
    }

    @Test
    void supportsNewGoodNamesAndNamespacesButNotExtraFolders() {
        for (String id : new String[]{"cargoverse:mechanical_parts/new_mechanism", "addon:mechanical_parts/create_mechanism",
            "addon:none/unknown_cargo"}) {
            var good = CargoGoodDefinition.fromJson(ResourceLocation.parse(id), validJson());
            assertEquals(id, good.id().toString());
        }
        for (String id : new String[]{"addon:mechanical_parts/create/mechanism", "addon:create_mechanism"}) {
            assertThrows(IllegalArgumentException.class, () ->
                CargoGoodDefinition.fromJson(ResourceLocation.parse(id), validJson()), id);
        }
    }

    @Test
    void unknownClassFallsBackToNoneWithoutChangingGoodIdentityOrMetadata() {
        for (String id : new String[]{"cargoverse:mechanical_part/create_mechanism", "addon:future/create_mechanism"}) {
            var good = CargoGoodDefinition.fromJson(ResourceLocation.parse(id), validJson());
            assertEquals(id, good.id().toString());
            assertEquals(CargoClass.NONE, good.cargoClass());
            assertEquals(CargoClass.NONE.decalTexturePath(), good.cargoClass().decalTexturePath());
            assertEquals(2, good.techLevel());
            assertTrue(good.tags().contains("create_component"));
            assertEquals(10, good.baseValue());
            assertEquals("精密构件", good.displayName());
        }
    }

    @Test
    void metadataIsCopiedAndDoesNotFollowLaterJsonEdits() {
        var json = validJson();
        var good = CargoGoodDefinition.fromJson(ID, json);
        json.addProperty("tech_level", 9);
        json.getAsJsonArray("tags").add("new_tag");
        assertEquals(2, good.techLevel());
        assertFalse(good.tags().contains("new_tag"));
    }

    @Test
    void acceptsOptionalIconWithoutClientResourceLookupOrChangingGameplaySnapshot() {
        var json = validJson();
        var before = CargoGoodDefinition.fromJson(ID, json);
        String icon = "addon:textures/gui/cargo_goods/mechanical_parts/create_mechanism.png";
        json.addProperty("icon", icon);
        var after = CargoGoodDefinition.fromJson(ID, json);
        assertEquals(ResourceLocation.parse(icon), after.icon());
        assertEquals(new CargoGoodPresentation(after.displayName(), after.icon()), after.presentation());
        assertEquals(before.cargoClass(), after.cargoClass());
        assertEquals(before.unitMass(), after.unitMass());
        assertEquals(before.baseValue(), after.baseValue());
        assertEquals(before.transportRequirements().size(), after.transportRequirements().size());
        assertEquals(before.transportRequirements().getFirst().id(), after.transportRequirements().getFirst().id());
        assertEquals(before.transportRequirements().getFirst().parameters(), after.transportRequirements().getFirst().parameters());
    }

    @Test
    void rejectsMalformedIconFieldsButDoesNotRequireTextureToExistOnServer() {
        for (String invalid : new String[]{"null", "true", "123", "{}", "[]", "\"\"",
            "\"textures/gui/ore.png\"", "\"addon:items/ore\"", "\"addon:textures/gui/ore.jpg\"",
            "\"addon:textures/../ore.png\"", "\"addon:textures/./ore.png\"", "\"addon:textures//ore.png\"",
            "\"addon:textures/gui/ORE.png\"", "\"https://example.com/ore.png\"",
            "\"addon:textures/" + "a".repeat(256) + ".png\""}) {
            var json = validJson();
            json.add("icon", JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class, () -> CargoGoodDefinition.fromJson(ID, json), invalid);
        }
    }

    private static JsonObject validJson() {
        return JsonParser.parseString("""
            {
              "schema_version": 1,
              "display_name": "精密构件",
              "tech_level": 2,
              "tags": ["mechanical_part", "create_component", "precision_component", "industrial_component"],
              "trade_currency": "cargoverse:void_byte",
              "unit_mass": 2.0,
              "base_value": 10,
              "license_experience_per_unit": 1.0,
              "prosperity_experience_per_unit": 0.5,
              "base_integrity": 100.0,
              "transport_requirements": [
                {"id": "cargoverse:time_limit", "time_tick": 48000}
              ]
            }
            """).getAsJsonObject();
    }
}
