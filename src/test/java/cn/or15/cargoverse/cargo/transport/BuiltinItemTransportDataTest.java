package cn.or15.cargoverse.cargo.transport;

import static org.junit.jupiter.api.Assertions.*;

import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.item.ItemCargoLoad;
import cn.or15.cargoverse.cargo.item.ItemCargoPayload;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Exercises the shipped data through the real compiler, not a second classification algorithm. */
class BuiltinItemTransportDataTest {
    private static final Path DATA = CargoVerseTestKit.projectRoot()
        .resolve("src/main/resources/data/cargoverse");

    private record Catalog(List<ItemTransportProfile> profiles,
                           Map<ResourceLocation, Set<ResourceLocation>> tags,
                           ItemTransportRules rules) {}

    private static Catalog catalog() throws Exception {
        var profiles = new ArrayList<ItemTransportProfile>();
        var tags = new HashMap<ResourceLocation, Set<ResourceLocation>>();
        var registered = new HashSet<ResourceLocation>();
        Path directory = DATA.resolve(ItemTransportProfile.DIRECTORY);
        try (var files = Files.walk(directory)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                String name = directory.relativize(file).toString().replace('\\', '/').replace(".json", "");
                JsonObject json = json(file);
                assertEquals(Set.of("schema_version", "cargo_class", "unit_mass", "transport_requirements"),
                    json.keySet().stream().filter(key -> !key.equals("membership_tag")).collect(Collectors.toSet()));
                var profile = ItemTransportProfile.fromJson(id("cargoverse:" + name), json);
                profiles.add(profile);
                if (profile.isDefault()) continue;
                assertEquals(id("cargoverse:transport/" + name), profile.membershipTag());
                assertEquals(profile.cargoClass().id(), name.substring(0, name.indexOf('/')));
                assertTrue(profile.unitMass() > 0, name);
                var tagJson = json(DATA.resolve("tags/item/" + profile.membershipTag().getPath() + ".json"));
                assertFalse(tagJson.get("replace").getAsBoolean());
                var values = new HashSet<ResourceLocation>();
                for (var value : tagJson.getAsJsonArray("values")) {
                    assertTrue(value.isJsonPrimitive() && value.getAsJsonPrimitive().isString(), name);
                    String item = value.getAsString();
                    assertFalse(item.startsWith("#"), "First-batch membership is explicit, not broad third-party tags");
                    assertTrue(values.add(id(item)), "Repeated item in " + name + ": " + item);
                }
                assertFalse(values.isEmpty(), "Empty transport group " + name);
                assertNull(tags.put(profile.membershipTag(), Set.copyOf(values)));
                registered.addAll(values);
            }
        }
        long tagCount;
        try (var files = Files.walk(DATA.resolve("tags/item/transport"))) {
            tagCount = files.filter(path -> path.toString().endsWith(".json")).count();
        }
        assertEquals(tags.size(), tagCount, "Orphan membership tag without a transport profile");
        return new Catalog(List.copyOf(profiles), Map.copyOf(tags),
            ItemTransportRules.compile(profiles, registered, tags::get));
    }

    @Test void allFourteenClassesHaveExplicitNonConflictingMembershipAndNoEconomyFields() throws Exception {
        var catalog = catalog();
        assertEquals(1, catalog.profiles().stream().filter(ItemTransportProfile::isDefault).count());
        assertEquals(Arrays.stream(CargoClass.values()).filter(type -> type != CargoClass.NONE).collect(Collectors.toSet()),
            catalog.profiles().stream().filter(profile -> !profile.isDefault())
                .map(ItemTransportProfile::cargoClass).collect(Collectors.toSet()));
        assertTrue(catalog.rules().classifiedItemCount() >= 1100, "First-batch item coverage regressed");
        assertEquals(Set.of("minecraft", "create", "aeronautics", "simulated", "offroad"),
            catalog.tags().values().stream().flatMap(Set::stream).map(ResourceLocation::getNamespace).collect(Collectors.toSet()));
        assertEquals(id("cargoverse:default"), catalog.rules().resolve(id("other_mod:unconfigured")).profileId());
        assertEquals(0.001, catalog.rules().resolve(id("other_mod:unconfigured")).unitMass());
    }

    @Test void boundaryExamplesUsePurposeRatherThanNamesOrModNamespaces() throws Exception {
        var rules = catalog().rules();
        Map<String, CargoClass> examples = Map.ofEntries(
            Map.entry("minecraft:wheat", CargoClass.AGRICULTURE),
            Map.entry("minecraft:sugar", CargoClass.FOOD),
            Map.entry("create:wheat_flour", CargoClass.FOOD),
            Map.entry("create:cinder_flour", CargoClass.CHEMICAL_MATERIAL),
            Map.entry("create:blaze_cake", CargoClass.ENERGY_FUEL),
            Map.entry("create:electron_tube", CargoClass.ELECTRONICS),
            Map.entry("create:precision_mechanism", CargoClass.MECHANICAL_PARTS),
            Map.entry("create:steam_engine", CargoClass.MACHINERY),
            Map.entry("create:packager", CargoClass.LOGISTICS_EQUIPMENT),
            Map.entry("aeronautics:levitite", CargoClass.RAW_RESOURCE),
            Map.entry("aeronautics:white_envelope", CargoClass.VEHICLE),
            Map.entry("simulated:engine_assembly", CargoClass.MECHANICAL_PARTS),
            Map.entry("simulated:white_portable_engine", CargoClass.MACHINERY),
            Map.entry("simulated:velocity_sensor", CargoClass.ELECTRONICS),
            Map.entry("offroad:tire", CargoClass.VEHICLE),
            Map.entry("create:goggles", CargoClass.TOOLS_EQUIPMENT),
            Map.entry("minecraft:filled_map", CargoClass.GENERAL_SUPPLIES));
        examples.forEach((item, type) -> assertEquals(type, rules.resolve(id(item)).cargoClass(), item));
    }

    @Test void materialMassRatiosAndGlassSizesAreExplicit() throws Exception {
        var rules = catalog().rules();
        for (String metal : List.of("iron", "gold", "copper")) {
            String nugget = metal.equals("copper") ? "create:copper_nugget" : "minecraft:" + metal + "_nugget";
            double ingot = rules.resolve(id("minecraft:" + metal + "_ingot")).unitMass();
            assertEquals(rules.resolve(id("minecraft:" + metal + "_block")).unitMass(), ingot * 9, 0.0001);
            assertEquals(ingot, rules.resolve(id(nugget)).unitMass() * 9, 0.0001);
        }
        assertEquals(1, rules.resolve(id("minecraft:glass")).unitMass());
        assertEquals(0.25, rules.resolve(id("minecraft:glass_pane")).unitMass());
        assertEquals(rules.resolve(id("minecraft:glass")), rules.resolve(id("minecraft:red_stained_glass")));
    }

    @Test void freshFoodUsesIntegerLossAndReplenishmentRefreshesProtection() throws Exception {
        var transport = catalog().rules().resolve(id("minecraft:beef"));
        var payload = new ItemCargoPayload(new ItemCargoIdentity(id("minecraft:beef"), new CompoundTag()), 100);
        var container = new CargoContainerSnapshot("Test", "", "test:box", "", "S", 1, 200, 5,
            List.of("food"), List.of(), "", 0);
        var load = ItemCargoLoad.load(payload, transport, container, 0);
        assertEquals(0, load.settle(12000).lostItems());
        assertEquals(0, load.settle(13199).lostItems());
        assertEquals(1, load.settle(13200).lostItems());
        var replenished = load.append(new ItemCargoPayload(payload.identity(), 1), transport, container, 13200);
        assertEquals(1, replenished.lostItems());
        assertEquals(100, replenished.load().orElseThrow().payload().count());
        assertEquals(0, replenished.load().orElseThrow().settle(26399).lostItems());
        assertEquals(1, replenished.load().orElseThrow().settle(26400).lostItems());
    }

    @Test void environmentalIntervalsMatchSamplingAndHazardsAreNotInventedForEveryItem() throws Exception {
        var catalog = catalog();
        for (var profile : catalog.profiles()) {
            for (var spec : profile.requirements()) {
                var params = spec.parameters();
                if (params.has("loss_interval_ticks")) {
                    int interval = params.get("loss_interval_ticks").getAsInt();
                    assertTrue(interval >= 100 && interval % 100 == 0, profile.id().toString());
                }
            }
        }
        assertTrue(catalog.rules().resolve(id("minecraft:iron_ingot")).requirements().isEmpty());
        assertTrue(catalog.rules().resolve(id("aeronautics:levitite")).requirements().isEmpty());
        assertEquals("cargoverse:fragile", catalog.rules().resolve(id("minecraft:glass"))
            .requirements().get(0).getAsJsonObject().get("id").getAsString());
        assertEquals(10, catalog.rules().resolve(id("minecraft:glass"))
            .requirements().get(0).getAsJsonObject().get("loss_count").getAsInt());
    }

    private static ResourceLocation id(String value) { return ResourceLocation.parse(value); }
    private static JsonObject json(Path path) throws Exception {
        try (var reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
