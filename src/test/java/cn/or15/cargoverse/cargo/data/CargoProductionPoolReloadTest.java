package cn.or15.cargoverse.cargo.data;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class CargoProductionPoolReloadTest {
    private static final String POOL_PATH = "addon:trade_points/production_line_pools/factory/parts/example.json";

    @Test
    void preparationReadsNestedPoolsWithoutInterpretingThemAsTradePointsOrPublishingEarly() {
        var listener = CargoDataReloadListener.INSTANCE;
        var before = listener.snapshot();
        var prepared = listener.prepare(manager(Map.of(
            POOL_PATH, "{\"schema_version\":1,\"lines\":[]}",
            "addon:trade_points/type/resource/default.json", "{\"ignored_old_format\":true}",
            "addon:"+cn.or15.cargoverse.trade.TradePointDefinition.DIRECTORY+"/resource/general/default.json",
            tradePointWithoutManufacturer())), InactiveProfiler.INSTANCE);
        assertEquals(1, prepared.productionLinePools().all().size());
        assertTrue(prepared.productionLinePools().get(ResourceLocation.parse("addon:factory/parts/example")).isPresent());
        assertSame(before, listener.snapshot());
        assertEquals(java.util.Set.of(ResourceLocation.parse("addon:resource/general/default")),prepared.tradePoints().keySet());
    }

    @Test
    void invalidOutputOrPoolSchemaFailsPreparationWithoutChangingPublishedPair() {
        var listener = CargoDataReloadListener.INSTANCE;
        var before = listener.snapshot();
        long revision = listener.revision();
        for (String bad : new String[]{"{\"schema_version\":99,\"lines\":[]}", """
            {"schema_version":1,"lines":[{"id":"missing_output","weight":0,"display_name":"测试",
             "min_prosperity_level":0,"tech_level":0,"output":{"cargo_good":"addon:mechanical_parts/missing","amount":12},
             "inputs":[]}]}
            """}) {
            assertThrows(IllegalArgumentException.class, () -> listener.prepare(manager(Map.of(POOL_PATH, bad)), InactiveProfiler.INSTANCE));
            assertSame(before, listener.snapshot());
            assertEquals(revision, listener.revision());
        }
    }

    @Test
    void removingAllPoolFilesPreparesAnEmptyReplacementInsteadOfRetainingStaleDefinitions() {
        var listener = CargoDataReloadListener.INSTANCE;
        assertEquals(1, listener.prepare(manager(Map.of(POOL_PATH, "{\"schema_version\":1,\"lines\":[]}")),
            InactiveProfiler.INSTANCE).productionLinePools().all().size());
        assertTrue(listener.prepare(manager(Map.of()), InactiveProfiler.INSTANCE).productionLinePools().all().isEmpty());
    }

    @Test
    void danglingTradePointReferenceFailsBeforePublishingAnyRegistry() {
        var listener = CargoDataReloadListener.INSTANCE;
        var before = listener.snapshot();
        var config = cn.or15.cargoverse.trade.TradePointTestData.config();
        config.getAsJsonArray("production_pools").add(cn.or15.cargoverse.trade.TradePointTestData.fixed("missing"));
        String path = "addon:"+cn.or15.cargoverse.trade.TradePointDefinition.DIRECTORY+"/factory/parts/point.json";
        assertThrows(IllegalArgumentException.class,()->listener.prepare(manager(Map.of(path,config.toString())),InactiveProfiler.INSTANCE));
        assertSame(before,listener.snapshot());
        assertTrue(listener.prepare(manager(Map.of()),InactiveProfiler.INSTANCE).tradePoints().isEmpty());
    }

    @Test
    void structureBindingsJoinTheAtomicReloadAndRejectIncompleteRows() {
        String point = "addon:" + cn.or15.cargoverse.trade.TradePointDefinition.DIRECTORY
            + "/resource/general/default.json";
        String binding = "addon:trade_point_structure_bindings/resource/general/cloud_farm.json";
        String complete = """
            {"schema_version":1,"structure":"addon:cloud_farm","trade_point_definitions":[
              {"weight":1,"definition":"addon:resource/general/default"}]}
            """;

        var listener = CargoDataReloadListener.INSTANCE;
        var prepared = listener.prepare(manager(Map.of(
            point, tradePointWithoutManufacturer(),
            binding, complete)), InactiveProfiler.INSTANCE);
        assertTrue(prepared.structureBindings().containsKey(
            ResourceLocation.parse("addon:cloud_farm")));

        var before = listener.snapshot();
        assertThrows(IllegalArgumentException.class, () -> listener.prepare(manager(Map.of(
            point, tradePointWithoutManufacturer(),
            binding, "{\"schema_version\":1,\"structure\":\"addon:cloud_farm\"}"
        )), InactiveProfiler.INSTANCE));
        assertSame(before, listener.snapshot());
    }

    private static String tradePointWithoutManufacturer() {
        var tradePoint = cn.or15.cargoverse.trade.TradePointTestData.config();
        tradePoint.addProperty("manufacturer", "none");
        return tradePoint.toString();
    }

    @SuppressWarnings("unchecked")
    private static ResourceManager manager(Map<String, String> files) {
        Map<ResourceLocation, Resource> resources = new LinkedHashMap<>();
        files.forEach((path, json) -> resources.put(ResourceLocation.parse(path), new Resource(null,
            () -> new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)))));
        return (ResourceManager) Proxy.newProxyInstance(ResourceManager.class.getClassLoader(), new Class<?>[]{ResourceManager.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "listResources" -> {
                    String prefix = (String) args[0];
                    Predicate<ResourceLocation> filter = (Predicate<ResourceLocation>) args[1];
                    Map<ResourceLocation, Resource> matching = new LinkedHashMap<>();
                    resources.forEach((id, value) -> {
                        if (id.getPath().startsWith(prefix + "/") && filter.test(id)) matching.put(id, value);
                    });
                    yield matching;
                }
                case "getResource" -> Optional.ofNullable(resources.get(args[0]));
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }
}
