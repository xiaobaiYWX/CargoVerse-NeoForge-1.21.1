package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import cn.or15.cargoverse.trade.TradePointTestData;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuiltinContainerTemplatesTest {
    @Test void liveContainerDefinitionsRejectRetiredDesignAndCapabilityInputs() throws Exception {
        for(String field:java.util.List.of("transport_capabilities","thermal_control","special_designs","design_defects")) {
            var json=json(DATA.resolve("cargo_containers/aui/atlas_sd_s.json"));
            json.add(field,new JsonObject());
            assertThrows(IllegalArgumentException.class,()->CargoContainerDefinition.fromJson(ResourceLocation.parse("test:solid"),json),field);
        }
    }
    @Test void omittedCapabilitiesMeanZeroAndLiquidTightnessMustBeAuthoredExplicitly() throws Exception {
        var solid=json(DATA.resolve("cargo_containers/aui/atlas_sd_s.json"));
        solid.remove("abilities");
        var id=ResourceLocation.parse("test:solid");
        assertEquals(cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.NONE,
            CargoContainerDefinition.fromJson(id,solid).transportCapabilities());
        solid.add("abilities",JsonParser.parseString("{\"cargoverse:cushioning\":{\"level\":2,\"velocity_change_bonus\":4}}"));
        var partial=CargoContainerDefinition.fromJson(id,solid).transportCapabilities();
        assertEquals(2,partial.declarations().get("cushioning").level());
        assertEquals(4,cn.or15.cargoverse.cargo.transport.model.TransportAbilityResponse.velocityToleranceBonus(partial,
            cn.or15.cargoverse.cargo.transport.model.TransportCalibration.DEFAULT));
        assertEquals(0,partial.sealingLevel()); assertEquals(0,partial.containmentLevel());
        for(String file:java.util.List.of("hri/crucible_si_m","hri/crucible_si_l","spl/cistern_sd_m","spl/cistern_sd_l")) {
            var liquid=json(DATA.resolve("cargo_containers/"+file+".json"));
            assertEquals(1,CargoContainerDefinition.fromJson(id,liquid).transportCapabilities().sealingLevel());
            liquid.remove("abilities");
            assertThrows(IllegalArgumentException.class,()->CargoContainerDefinition.fromJson(id,liquid));
        }
    }
    private static final Path ROOT = CargoVerseTestKit.projectRoot();
    private static final Path DATA = ROOT.resolve("src/main/resources/data/cargoverse");
    private static JsonObject json(Path file) throws Exception {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
    private static Map<ResourceLocation, CargoContainerDefinition> definitions() throws Exception {
        return TradePointTestData.bundled("cargo_containers").entrySet().stream().collect(Collectors.toMap(
            Map.Entry::getKey, e -> CargoContainerDefinition.fromJson(e.getKey(), e.getValue().getAsJsonObject())));
    }
    @Test void allFormalManufacturableModelsHaveTheirConfirmedDedicatedTemplate() throws Exception {
        var definitions = definitions();
        var ids = new HashSet<ResourceLocation>();
        var templates = new HashSet<String>();
        var catalog = json(ROOT.resolve("tools/container-template-catalog.json")).getAsJsonArray("containers");
        assertEquals(65, catalog.size());
        for (var element : catalog) {
            var row = element.getAsJsonObject();
            var id = ResourceLocation.parse(row.get("id").getAsString());
            assertTrue(ids.add(id), id.toString());
            var definition = definitions.get(id);
            assertNotNull(definition, id.toString());
            assertTrue(definition.manufacturable(), id.toString());
            assertEquals(row.get("template").getAsString(), definition.template().toString());
            assertEquals(row.get("size").getAsString(), definition.sizeClass().name());
            assertTrue(templates.add(definition.template().toString()), id.toString());
            assertFalse(definition.description().contains("临时"));
        }
        assertEquals(ids, definitions.values().stream().filter(d -> d.manufacturable() && !d.isStarter())
            .map(CargoContainerDefinition::id).collect(Collectors.toSet()));
        assertFalse(definitions.containsKey(ResourceLocation.parse("cargoverse:dmc/silo_sd_m")));
    }
    @Test void structuresHaveCompleteMarkersCleanStateAndUniqueInBoundsBlocks() throws Exception {
        for (var element : json(ROOT.resolve("tools/container-template-catalog.json")).getAsJsonArray("containers")) {
            var row = element.getAsJsonObject();
            String template = row.get("template").getAsString();
            Path file = DATA.resolve("structure/" + ResourceLocation.parse(template).getPath() + ".nbt");
            assertEquals(row.get("sha256").getAsString(), HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))), template);
            try (var input = Files.newInputStream(file)) {
                var nbt = NbtIo.readCompressed(input, NbtAccounter.create(32L * 1024 * 1024));
                var size = nbt.getList("size", Tag.TAG_INT);
                for (int i = 0; i < 3; i++) assertEquals(row.getAsJsonArray("dimensions").get(i).getAsInt(), size.getInt(i));
                assertTrue(nbt.getList("entities", Tag.TAG_COMPOUND).isEmpty(), template);
                var palette = nbt.getList("palette", Tag.TAG_COMPOUND);
                int mass = 0, classification = 0, ports = 0;
                var slots = new HashSet<String>();
                var positions = new HashSet<String>();
                for (var value : nbt.getList("blocks", Tag.TAG_COMPOUND)) {
                    var block = (net.minecraft.nbt.CompoundTag) value;
                    var pos = block.getList("pos", Tag.TAG_INT);
                    assertTrue(positions.add(pos.toString()), template);
                    for (int i = 0; i < 3; i++) assertTrue(pos.getInt(i) >= 0 && pos.getInt(i) < size.getInt(i), template);
                    var state = palette.getCompound(block.getInt("state"));
                    String name = state.getString("Name");
                    if (name.equals("cargoverse:cargo_mass_placeholder")) {
                        mass++;
                        assertEquals("cargoverse:cargo_mass_placeholder", block.getCompound("nbt").getString("id"));
                        assertEquals(0, block.getCompound("nbt").getDouble("AssignedMass"));
                    }
                    if (name.equals("cargoverse:cargo_type_decal_marker")) classification++;
                    if (name.equals("cargoverse:affix_decal_marker")) slots.add(state.getCompound("Properties").getString("slot"));
                    if (name.equals("cargoverse:cargo_docking_port")) ports++;
                    var be = block.getCompound("nbt");
                    for (String forbidden : Set.of("Owner", "aeroclaims:Placer", "Items", "CargoId", "PhysicsId"))
                        assertFalse(be.contains(forbidden), template + " retains " + forbidden);
                    assertEquals(0, be.getDouble("Speed"), template);
                    assertFalse(be.getBoolean("Running"), template);
                }
                assertTrue(mass > 0, template);
                assertTrue(classification > 0, template);
                assertTrue(ports > 0, template);
                var expectedSlots = new HashSet<String>();
                row.getAsJsonArray("decal_slots").forEach(slot -> expectedSlots.add(slot.getAsString()));
                assertEquals(expectedSlots, slots, template);
            }
        }
    }
    @Test void manufacturingRecipesFollowActualSpecificationAndTestCatalogCoversNonStarterModels() throws Exception {
        var definitions = definitions();
        var testIds = new java.util.HashMap<Path, HashSet<ResourceLocation>>();
        try (var files = Files.walk(DATA.resolve(cn.or15.cargoverse.trade.TradePointFiles.DIRECTORY))) {
            for (var file : files.filter(f -> f.getFileName().toString().equals("blueprints.json")).toList()) {
                for (var element : json(file).getAsJsonArray("recipes")) {
                    var recipe = element.getAsJsonObject();
                    var id = ResourceLocation.parse(recipe.get("cargo_container_definition").getAsString());
                    var definition = definitions.get(id);
                    assertNotNull(definition, file + " " + id);
                    assertTrue(definition.manufacturable(), id.toString());
                    assertFalse(recipe.has("required_license_level"), file.toString());
                    assertFalse(recipe.has("min_prosperity_level"), file.toString());
                    if (file.getParent().getParent().getFileName().toString().equals("test_station")) {
                        assertTrue(testIds.computeIfAbsent(file, key -> new HashSet<>()).add(id), id.toString());
                    }
                }
            }
        }
        var expected = definitions.values().stream()
            .filter(definition -> definition.manufacturable() && !definition.isStarter())
            .map(CargoContainerDefinition::id)
            .collect(java.util.stream.Collectors.toSet());
        assertEquals(2, testIds.size());
        testIds.values().forEach(ids -> assertEquals(expected, ids));
    }
    @Test void adjustedSpecificationValuesAndEightStarterRightsRemainExplicit() throws Exception {
        var definitions = definitions();
        var expected = Map.of("dmc/silo_sd_l", new int[]{32768,150,4}, "dmc/silo_sd_x", new int[]{65536,285,6},
            "dmc/silo_sd_xl", new int[]{131072,475,8}, "hec/apollo_sd_s", new int[]{8192,60,2},
            "hec/apollo_sd_m", new int[]{16384,130,4}, "hec/apollo_sd_l", new int[]{32768,245,6});
        for (var entry : expected.entrySet()) {
            var definition = definitions.get(ResourceLocation.parse("cargoverse:" + entry.getKey()));
            assertEquals(entry.getValue()[0], definition.capacity());
            assertEquals(entry.getValue()[1], definition.emptyMass());
            assertEquals(entry.getValue()[2], definition.dispatchPoints());
        }
        assertTrue(definitions.get(ResourceLocation.parse("cargoverse:dmc/boreal_sd_m")).specialDesigns().isEmpty());
        for (var definition : definitions.values()) {
            if (!definition.manufacturable()) continue;
            long capacity = (long) definition.capacity();
            assertEquals(capacity, definition.capacity());
            assertEquals(0, capacity & (capacity - 1), definition.id().toString());
        }
        assertEquals(4096, definitions.get(ResourceLocation.parse("cargoverse:aui/atlas_sd_s")).capacity());
        int starters = 0;
        try (var files = Files.walk(DATA.resolve("manufacturers"))) {
            for (var file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                var id = ResourceLocation.parse(json(file).get("starter_container").getAsString());
                assertTrue(definitions.get(id).manufacturable(), id.toString());
                assertTrue(definitions.get(id).isStarter(), id.toString());
                assertEquals(0, definitions.get(id).dispatchPoints());
                starters++;
            }
        }
        assertEquals(8, starters);
    }
}
