package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CargoClassResourcesTest {
    private static final Path ROOT = CargoVerseTestKit.projectRoot().resolve("src/main/resources");
    private static final Path ASSETS = ROOT.resolve("assets/cargoverse");
    @Test void containerDefinitionsRejectMissingMultipleAndOverflowingMedia() throws Exception {
        var entry=TradePointTestData.bundled("cargo_containers").entrySet().iterator().next();
        var json=entry.getValue().getAsJsonObject().deepCopy();
        for(String declaration:List.of("[]","[\"solid\",\"liquid\"]","[\"solid\",\"solid\"]")) {
            json.add("allowed_cargo_classes",JsonParser.parseString(declaration));
            assertThrows(IllegalArgumentException.class,()->cn.or15.cargoverse.cargo.data.CargoContainerDefinition.fromJson(entry.getKey(),json));
        }
        json.add("allowed_cargo_classes",JsonParser.parseString("[\"liquid\"]"));
        json.remove("cargo_class_capacity_modifiers"); json.addProperty("capacity",Integer.MAX_VALUE);
        assertThrows(ArithmeticException.class,()->cn.or15.cargoverse.cargo.data.CargoContainerDefinition.fromJson(entry.getKey(),json));
    }
    @Test
    void legacyNamesAreReadOnlyAndUnknownNamesHaveNoResources() throws Exception {
        var expected = java.util.Set.of("agriculture", "raw_resource", "processed_resource",
            "construction_material", "food", "energy_fuel", "chemical_material", "mechanical_parts",
            "machinery", "electronics", "vehicle", "logistics_equipment", "tools_equipment", "general_supplies", "bulk", "powder");
        assertEquals(expected, java.util.Arrays.stream(CargoClass.values()).filter(type -> type != CargoClass.NONE && !type.current())
            .map(CargoClass::id).collect(java.util.stream.Collectors.toSet()));
        for (String id : expected) assertEquals(id, CargoClass.require(id).id());
        for (String removed : List.of("aquatic", "livestock", "refined_resource", "hazardous_material",
            "prefab_structure", "medical_supply", "weapon_armor", "valuables", "research_sample",
            "anomalous_cargo", "special_resource")) {
            assertEquals(CargoClass.NONE, CargoClass.from(removed));
            assertThrows(IllegalArgumentException.class, () -> CargoClass.require(removed));
            assertFalse(Files.exists(ASSETS.resolve("blockstates/decal_" + removed + ".json")));
            assertFalse(Files.exists(ASSETS.resolve("textures/block/decal/cargo_class/" + removed + ".png")));
        }
        assertThrows(IllegalArgumentException.class, () -> CargoClass.require("none"));
        assertThrows(IllegalArgumentException.class, () -> CargoClass.require("unknown"));
        assertThrows(IllegalArgumentException.class, () -> CargoClass.require(null));
    }

    @Test
    void everyBusinessClassHasMatchingBlockAndGuiTranslations() throws Exception {
        for (String locale : List.of("zh_cn", "en_us")) {
            var language = json(ASSETS.resolve("lang/" + locale + ".json"));
            for (CargoClass type : CargoClass.values()) {
                assertTrue(language.has(type.translationKey()), type.id());
                assertFalse(language.get(type.translationKey()).getAsString().isBlank());
            }
        }
    }

    @Test
    void everyContainerDeclaresExactlyOneCurrentMedium() throws Exception {
        var containers = cn.or15.cargoverse.trade.TradePointTestData.bundled("cargo_containers");
        var covered = new java.util.HashSet<CargoClass>();
        assertFalse(containers.isEmpty());
        for (var entry : containers.entrySet()) {
            var definition = cn.or15.cargoverse.cargo.data.CargoContainerDefinition.fromJson(
                entry.getKey(), entry.getValue().getAsJsonObject());
            assertEquals(1, definition.allowedCargoClasses().size());
            assertFalse(definition.allowedCargoClasses().contains(CargoClass.NONE));
            covered.addAll(definition.allowedCargoClasses());
            assertTrue(definition.allowedCargoClasses().containsAll(definition.cargoClassCapacityModifiers().keySet()));
            var templatePath = ROOT.resolve("data/" + definition.template().getNamespace()
                + "/structure/" + definition.template().getPath() + ".nbt");
            if (!Files.exists(templatePath)) {
                assertFalse(definition.manufacturable(), "Buildable container lacks its template: " + entry.getKey());
                assertTrue(definition.tags().contains("missing_template"), "Undeclared missing template: " + entry.getKey());
                continue;
            }
            try (var input = Files.newInputStream(templatePath)) {
                var template = net.minecraft.nbt.NbtIo.readCompressed(input, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                var palette = template.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
                for (int i = 0; i < palette.size(); i++) {
                    String block = palette.getCompound(i).getString("Name");
                    String prefix = "cargoverse:decal_";
                    if (!block.startsWith(prefix)) continue;
                    String suffix = block.substring(prefix.length());
                    if (suffix.startsWith("manufacturer_") || suffix.startsWith("letter_") || suffix.startsWith("warning_")) continue;
                    assertTrue(suffix.equals("none") || CargoClass.from(suffix) != CargoClass.NONE,
                        entry.getKey() + " still embeds a removed decal " + block);
                }
            }
        }
        assertEquals(java.util.Set.of(CargoClass.SOLID,CargoClass.LIQUID,CargoClass.LIVING), covered);
    }

    private static JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
