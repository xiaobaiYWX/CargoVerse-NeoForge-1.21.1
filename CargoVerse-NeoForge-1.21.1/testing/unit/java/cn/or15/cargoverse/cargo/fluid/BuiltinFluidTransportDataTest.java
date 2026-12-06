package cn.or15.cargoverse.cargo.fluid;

import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Content contracts exercise the production parser and evaluator, using native mB. */
class BuiltinFluidTransportDataTest {
    private static final Path DATA = CargoVerseTestKit.projectRoot().resolve("src/main/resources/data");
    private static final List<String> SOURCES = List.of("minecraft:water", "minecraft:lava", "minecraft:milk",
        "create:honey", "create:chocolate", "create:tea", "create:potion", "aeronautics:levitite_blend",
        "cargoverse:industrial_sealant", "cargoverse:resin_liquid", "cargoverse:coolant",
        "cargoverse:hydraulic_oil", "cargoverse:nutrient_solution");

    private static JsonObject json(String id) throws Exception {
        var key = ResourceLocation.parse(id);
        return JsonParser.parseString(Files.readString(DATA.resolve(key.getNamespace())
            .resolve("cargoverse_fluid_properties/liquid/" + key.getPath() + ".json"))).getAsJsonObject();
    }
    private static FluidTransportSnapshot fluid(String id) throws Exception {
        var key = ResourceLocation.parse(id);
        return FluidPropertyDefinition.fromJson(ResourceLocation.fromNamespaceAndPath(key.getNamespace(),
            "liquid/" + key.getPath()), json(id)).snapshot();
    }
    private static TransportSnapshot rules(String id) throws Exception {
        return new TransportSnapshot(1, fluid(id).properties(), TransportCapabilities.NONE, null, TransportCalibration.DEFAULT);
    }
    private static TransportSnapshot rules(String id, String container) throws Exception {
        var o = JsonParser.parseString(Files.readString(DATA.resolve("cargoverse/cargo_containers/" + container + ".json"))).getAsJsonObject();
        var abilities = TransportConfiguration.abilities(o.get("abilities"), container).compile();
        return new TransportSnapshot(1, fluid(id).properties(), abilities.capabilities(), abilities.thermalControl(), TransportCalibration.DEFAULT);
    }
    private static TransportObservation at(long tick, double temperature, int light) {
        return new TransportObservation(tick, "fluid-data-test", temperature, 1.0, false, light, null, 0.0, 0.0, false);
    }
    private static int loss(TransportSnapshot rules, double temperature, int light, long ticks, int amount) {
        var settings = rules.defaultSettings();
        var state = TransportEvaluator.initialize(rules, settings, at(0, temperature, light));
        int remaining = amount;
        for (long tick = 20; tick <= ticks; tick += 20) {
            var result = TransportEvaluator.observe(rules, settings, state, at(tick, temperature, light), remaining);
            remaining -= result.lostAmount();
            state = result.state();
        }
        return amount - remaining;
    }

    @Test void allExplicitFluidsParseAndFlowingVariantsStayIdentical() throws Exception {
        long count;
        try (var paths = Files.walk(DATA)) {
            count = paths.filter(p -> p.toString().replace('\\', '/').contains("/cargoverse_fluid_properties/"))
                .filter(p -> p.toString().endsWith(".json")).count();
        }
        assertEquals(SOURCES.size() * 2, count);
        for (String id : SOURCES) {
            var key = ResourceLocation.parse(id);
            String flowing = key.getNamespace() + ":flowing_" + key.getPath();
            var data = json(id);
            assertEquals(data, json(flowing), id);
            assertEquals(Set.of("schema_version", "form", "mass_per_bucket", "decal", "transport_conditions"), data.keySet());
            assertEquals(3, data.get("schema_version").getAsInt());
            var p = fluid(id);
            assertEquals(p.properties(), fluid(flowing).properties());
            assertEquals(Math.rint(p.massPerBucket() * 10), p.massPerBucket() * 10);
            assertTrue(Files.exists(DATA.getParent().resolve("assets/cargoverse/blockstates/" + p.decal().getPath() + ".json")));
        }
    }

    @Test void bulkMassAndSmallTailsUseWholeLoadRounding() throws Exception {
        assertEquals(120, fluid("minecraft:water").massFor(120000));
        assertEquals(180, fluid("minecraft:lava").massFor(120000));
        assertEquals(180, fluid("cargoverse:industrial_sealant").massFor(120000));
        assertEquals(144, fluid("create:honey").massFor(120000));
        assertEquals(96, fluid("aeronautics:levitite_blend").massFor(120000));
        assertEquals(1.1, fluid("aeronautics:levitite_blend").massFor(1300));
        assertEquals(0.2, fluid("create:honey").massFor(125));
        assertEquals(0.1, fluid("minecraft:water").massFor(1));
        assertEquals(0, fluid("minecraft:water").massFor(0));
    }

    @Test void stableBulkFluidsDoNotGainInventedPhaseChangeOrVolatility() throws Exception {
        for (String id : List.of("minecraft:water", "minecraft:lava", "create:honey", "aeronautics:levitite_blend",
            "cargoverse:industrial_sealant"))
            assertEquals(TransportProperties.NONE, fluid(id).properties(), id);
    }

    @Test void processLiquidsRetainTheirIndividualTransportRequirements() throws Exception {
        var resin = fluid("cargoverse:resin_liquid").properties();
        assertEquals(1, resin.sealing().requiredLevel());
        assertEquals(125, loss(rules("cargoverse:resin_liquid"), 30, 8, 2400, 1000));
        assertEquals(50, fluid("cargoverse:coolant").properties().heatLimit().value());
        assertEquals(24, fluid("cargoverse:hydraulic_oil").properties().coldLimit().value());
        assertEquals(5, fluid("cargoverse:nutrient_solution").properties().lightExposure().max());
    }

    @Test void foodGraceAndLossIntervalsApplyDuringExposure() throws Exception {
        var budgets = Map.of("minecraft:milk", 18000L, "create:tea", 36000L, "create:chocolate", 54000L);
        for (var entry : budgets.entrySet()) {
            var r = rules(entry.getKey());
            assertEquals(entry.getValue().longValue(), (r.properties().frozenExposure()!=null?r.properties().frozenExposure():r.properties().warmExposure()).graceTicks());
            for (double temperature : new double[]{8, 10, 20, 30, 40}) {
                long first = entry.getValue() + 1200;
                assertEquals(0, loss(r, temperature, 0, first - 20, 1000), entry.getKey());
                assertEquals(125, loss(r, temperature, 0, first, 1000), entry.getKey());
                assertEquals(250, loss(r, temperature, 0, first + 1200, 1000));
            }
        }
    }

    @Test void potionUsesInternalLightAndLossIsPerBatchNotPerBucket() throws Exception {
        var r = rules("create:potion");
        assertEquals(0, loss(r, 20, 5, 6000, 1000));
        assertEquals(0, loss(r, 20, 6, 4780, 1000));
        assertEquals(125, loss(r, 20, 6, 4800, 1000));
        assertEquals(125, loss(r, 20, 6, 4800, 120000));
        assertEquals(50, loss(r, 20, 6, 4800, 50));
        assertEquals(0, loss(rules("create:potion", "hri/crucible_si_m"), 20, 15, 6000, 1000));
        assertEquals(0, loss(rules("create:potion", "hec/boreas_hd_m"), 20, 15, 6000, 1000));
    }

    @Test void activeThermalControlProtectsMilkFromExposure() throws Exception {
        assertEquals(125, loss(rules("minecraft:milk", "spl/cistern_sd_m"), 20, 0, 19200, 1000));
        for (String container : List.of("hri/crucible_si_m", "hec/boreas_hd_m")) {
            var r = rules("minecraft:milk", container);
            assertEquals(0, loss(r, 20, 0, 19200, 1000));
            assertEquals(0,loss(r, 20, 0, 80000, 1000), container);
        }
    }
}
