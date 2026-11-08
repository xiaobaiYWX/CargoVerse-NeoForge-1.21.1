package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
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
    void allClassTexturesMatchDeclaredDimensions() throws Exception {
        for (CargoClass cargoClass : CargoClass.values()) {
            var image = ImageIO.read(ASSETS.resolve(cargoClass.decalTexturePath()).toFile());
            assertNotNull(image, cargoClass.id());
            assertEquals(cargoClass.decalWidth(), image.getWidth(), cargoClass.id());
            assertEquals(cargoClass.decalHeight(), image.getHeight(), cargoClass.id());
        }
        try (var files = Files.list(ASSETS.resolve("textures/block/decal/cargo_class"))) {
            assertEquals(15,
                files.filter(path -> path.toString().endsWith(".png")).count());
        }
    }

    @Test
    void everyClassHasCompleteBlockItemPhysicsAndLanguageResources() throws Exception {
        for (CargoClass cargoClass : CargoClass.values()) {
            String id = "decal_" + cargoClass.decalId();
            String texture = "cargoverse:block/decal/cargo_class/" + cargoClass.decalId();
            var variants = json(ASSETS.resolve("blockstates/" + id + ".json")).getAsJsonObject("variants");
            assertEquals(12, variants.size());
            for (int size = 1; size <= 3; size++) {
                var model = json(ASSETS.resolve("models/block/" + id + "/" + id + "_" + size + "x" + size + ".json"));
                if(cargoClass==CargoClass.NONE) {
                    assertFalse(model.has("parent"),"Empty world decal must not inherit visible geometry");
                    assertTrue(model.getAsJsonArray("elements").isEmpty(),"Empty world decal must have no faces");
                    continue;
                }
                assertEquals(texture, model.getAsJsonObject("textures").get("decal").getAsString());
                var face = model.getAsJsonArray("elements").get(0).getAsJsonObject();
                var from = face.getAsJsonArray("from");
                var to = face.getAsJsonArray("to");
                double width = to.get(0).getAsDouble() - from.get(0).getAsDouble();
                double height = to.get(1).getAsDouble() - from.get(1).getAsDouble();
                assertEquals(cargoClass.decalWidth() / (double) cargoClass.decalHeight(), width / height, 0.00001);
            }
            assertEquals(texture, json(ASSETS.resolve("models/item/" + id + ".json"))
                .getAsJsonObject("textures").get("layer0").getAsString());
            assertEquals(0.0D, json(ROOT.resolve("data/cargoverse/physics_block_properties/" + id + ".json"))
                .getAsJsonObject("properties").get("sable:mass").getAsDouble());
            for (String language : List.of("zh_cn", "en_us")) {
                assertTrue(json(ASSETS.resolve("lang/" + language + ".json")).has("block.cargoverse." + id));
            }
        }
    }

    @Test
    void allLocalDecalTextureReferencesResolve() throws Exception {
        try (var files = Files.walk(ASSETS.resolve("models"))) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                var textures = json(file).getAsJsonObject("textures");
                if (textures == null) continue;
                for (var entry : textures.entrySet()) {
                    String texture = entry.getValue().getAsString();
                    if (texture.startsWith("cargoverse:block/decal/")) {
                        assertTrue(Files.exists(ASSETS.resolve("textures/" + texture.substring("cargoverse:".length()) + ".png")),
                            file + " references missing texture " + texture);
                    }
                }
            }
        }
    }

    @Test
    void everyConditionHasIndependentWarningTexturesOutsideTheGuiAtlas() throws Exception {
        var conditions=cn.or15.cargoverse.cargo.transport.model.TransportTypes.CONDITIONS;
        var expected=new java.util.HashSet<String>();
        for(var type:conditions) {
            String id="decal_warning_"+type.name();
            expected.add(id+".json");
            var art=type.decalArtwork();
            assertNotNull(art,type.id());
            String texture=art.texture().getNamespace()+":"+art.texture().getPath()
                .replaceFirst("^textures/","").replaceFirst("\\.png$","");
            assertTrue(texture.startsWith("cargoverse:block/decal/transport/"),texture);
            var image=ImageIO.read(ASSETS.resolve(art.texture().getPath()).toFile());
            assertEquals(art.width(),image.getWidth());
            assertEquals(art.height(),image.getHeight());
            var variants=json(ASSETS.resolve("blockstates/"+id+".json")).getAsJsonObject("variants");
            assertEquals(12,variants.size(),id);
            for(var variant:variants.entrySet()) {
                var modelId=variant.getValue().getAsJsonObject().get("model").getAsString();
                var model=json(ASSETS.resolve("models/"+modelId.substring("cargoverse:".length())+".json"));
                assertEquals(texture,model.getAsJsonObject("textures").get("decal").getAsString(),id);
                var element=model.getAsJsonArray("elements").get(0).getAsJsonObject();
                var from=element.getAsJsonArray("from"); var to=element.getAsJsonArray("to");
                double ratio=(to.get(0).getAsDouble()-from.get(0).getAsDouble())
                    /(to.get(1).getAsDouble()-from.get(1).getAsDouble());
                assertEquals(art.width()/(double)art.height(),ratio,0.0001,id);
            }
            assertEquals(texture,json(ASSETS.resolve("models/item/"+id+".json"))
                .getAsJsonObject("textures").get("layer0").getAsString(),id);
            assertEquals(0.0,json(ROOT.resolve("data/cargoverse/physics_block_properties/"+id+".json"))
                .getAsJsonObject("properties").get("sable:mass").getAsDouble(),id);
            for(String locale:List.of("zh_cn","en_us")) {
                var language=json(ASSETS.resolve("lang/"+locale+".json"));
                assertTrue(language.get("block.cargoverse."+id).getAsString()
                    .startsWith(language.get(type.nameKey()).getAsString()),id);
            }
        }
        try(var files=Files.list(ASSETS.resolve("blockstates"))) {
            assertEquals(expected,files.map(p->p.getFileName().toString())
                .filter(p->p.startsWith("decal_warning_")).collect(java.util.stream.Collectors.toSet()));
        }
    }

    @Test
    void allSixteenAnchorSlotsHaveModelsForEverySupportedSquareSizeAndFacing() throws Exception {
        var variants=json(ASSETS.resolve("blockstates/affix_decal_marker.json")).getAsJsonObject("variants");
        assertEquals(16*3*4,variants.size());
        for(int slot=0;slot<16;slot++) for(int size=1;size<=3;size++) for(String facing:List.of("north","east","south","west")) {
            var variant=variants.getAsJsonObject("facing="+facing+",size="+size+"x"+size+",slot="+slot);
            assertNotNull(variant);
            var id=variant.get("model").getAsString();
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/"+id.substring("cargoverse:".length())+".json")),id);
            assertEquals("cargoverse:block/affix_decal_marker/affix_slot_"+slot+"_"+size+"x"+size,id);
        }
    }

    @Test void runtimeDisplayBlocksAreBlankAndHaveNoPlayerItems() throws Exception {
        for(String name:List.of("cargo_artwork_display_anchor","cargo_condition_display_anchor")) {
            var variants=json(ASSETS.resolve("blockstates/"+name+".json")).getAsJsonObject("variants");
            assertEquals("cargoverse:block/cargo_display_anchor/blank",variants.getAsJsonObject("").get("model").getAsString());
            assertFalse(Files.exists(ASSETS.resolve("models/item/"+name+".json")));
            assertEquals(0.0,json(ROOT.resolve("data/cargoverse/physics_block_properties/"+name+".json"))
                .getAsJsonObject("properties").get("sable:mass").getAsDouble());
        }
        var blank=json(ASSETS.resolve("models/block/cargo_display_anchor/blank.json"));
        assertFalse(blank.has("parent")); assertTrue(blank.getAsJsonArray("elements").isEmpty());
        for(int size=1;size<=3;size++) {
            var editor=json(ASSETS.resolve("models/block/cargo_type_decal_marker/template_"+size+"x"+size+".json"));
            assertFalse(editor.getAsJsonArray("elements").isEmpty(),"Artwork template markers must remain visible");
        }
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
