package cn.or15.cargoverse.trade.resource;
import cn.or15.cargoverse.trade.TradePointTestData;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class ResourceTablesTest {
    @Test void formalLivingRoutesHaveFiniteSupplyDemandAndSupportedLandSpecies() throws Exception {
        var tables = ResourceTables.fromJson(TradePointTestData.bundled(ResourceTableDefinition.DIRECTORY));
        var sources = new java.util.HashSet<net.minecraft.resources.ResourceLocation>();
        var destination = tables.all().stream().filter(t -> t.id().getPath().equals("market/sky_station/civic_distribution"))
            .findFirst().orElseThrow();
        var demand = destination.acquisitions().stream()
            .filter(r -> r.identity().kind() == cn.or15.cargoverse.cargo.content.CargoKind.LIVING)
            .collect(java.util.stream.Collectors.toMap(r -> r.identity().key(), r -> r));
        for (var table : tables.all()) {
            if (table.id().getPath().startsWith("market/test_station/")) continue;
            for (var sale : table.sales()) {
                if (!(sale.identity() instanceof cn.or15.cargoverse.cargo.entity.LivingCargoIdentity living)) continue;
                assertTrue(sources.add(living.entityType()), "Duplicate formal supplier for first-batch species");
                assertTrue(sale.tracked() && sale.initial() > 0 && sale.capacity() >= sale.initial()
                    && sale.dailyRestock() > 0 && sale.dailyRestock() <= sale.capacity());
                var buy = demand.get(living.key());
                assertNotNull(buy, "Missing receiving station for " + living.entityType());
                assertTrue(buy.dailyLimit() > 0 && buy.unitPrice() > sale.unitPrice());
                var path = cn.or15.cargoverse.test.CargoVerseTestKit.projectRoot()
                    .resolve("src/main/resources/data/" + living.entityType().getNamespace()
                        + "/cargoverse_entity_properties/living/" + living.entityType().getPath() + ".json");
                var definition = TradePointTestData.json(java.nio.file.Files.readString(path));
                assertEquals("land", definition.get("environment").getAsString());
            }
        }
        assertEquals(java.util.Set.of(TradePointTestData.id("minecraft:cow"), TradePointTestData.id("minecraft:pig"),
            TradePointTestData.id("minecraft:sheep"), TradePointTestData.id("minecraft:chicken")), sources);
        assertEquals(sources.size(), demand.size());
    }
    @Test void nativeQuoteDiscriminatorIsExplicitAndUnsupportedKindsNeverResolveAsItems() {
        var id = TradePointTestData.id("test:typed");
        var solid = TradePointTestData.json("""
            {"schema_version":3,"sales":[{"rule_id":"stone","type":"solid","item":"minecraft:stone","unit_price":3}],"acquisitions":[]}
            """);
        var table = ResourceTableDefinition.fromJson(id, solid);
        assertEquals(cn.or15.cargoverse.cargo.content.CargoKind.SOLID, table.sales().getFirst().subject().kind());
        for (var kind : java.util.List.of("liquid", "gas", "living", "unknown")) {
            var unsupported = solid.deepCopy();
            unsupported.getAsJsonArray("sales").get(0).getAsJsonObject().addProperty("type", kind);
            assertThrows(IllegalArgumentException.class, () -> ResourceTableDefinition.fromJson(id, unsupported));
        }
    }
    @Test void naturalTablesProvideTwoSidedMarketsAndTestStationsHaveReciprocalActualItemQuotes() throws Exception {
        var source=TradePointTestData.bundled(ResourceTableDefinition.DIRECTORY);
        var tables=ResourceTables.fromJson(source);
        assertEquals(42,tables.all().size());
        for(var definition:tables.all()) {
            if (definition.id().getPath().startsWith("market/test_station/")) continue;
            assertFalse(definition.sales().isEmpty()); assertFalse(definition.acquisitions().isEmpty());
            assertFalse(tables.resolve(definition.id()).orElseThrow().sales().isEmpty());
            assertFalse(tables.resolve(definition.id()).orElseThrow().acquisitions().isEmpty());
        }
        var a = tables.all().stream().filter(d -> d.id().getPath().equals("market/test_station/a")).findFirst().orElseThrow();
        var b = tables.all().stream().filter(d -> d.id().getPath().equals("market/test_station/b")).findFirst().orElseThrow();
        assertEquals(87, a.sales().size());
        assertEquals(78, b.sales().size());
        var allItems = new java.util.HashSet<net.minecraft.resources.ResourceLocation>();
        for (var pair : java.util.List.of(java.util.List.of(a, b), java.util.List.of(b, a))) {
            var sourceTable = pair.getFirst();
            var destination = pair.getLast();
            var received = destination.acquisitions().stream().collect(java.util.stream.Collectors.toMap(
                row -> row.identity().key(), row -> row));
            assertEquals(sourceTable.sales().size(), received.size());
            for (var sale : sourceTable.sales()) {
                assertTrue(allItems.add(sale.identity().key()));
                var acquisition = received.get(sale.identity().key());
                assertNotNull(acquisition);
                assertTrue(acquisition.unitPrice() > sale.unitPrice());
                assertEquals(0, acquisition.dailyLimit());
                assertTrue(sale.tracked());
                boolean fluid=sale.identity().kind()==cn.or15.cargoverse.cargo.content.CargoKind.LIQUID;
                assertEquals(sale.identity().kind()==cn.or15.cargoverse.cargo.content.CargoKind.LIVING?32:fluid?120:2048, sale.initial());
                assertEquals(sale.identity().kind()==cn.or15.cargoverse.cargo.content.CargoKind.LIVING?64:fluid?240:4096, sale.capacity());
                assertEquals(sale.identity().kind()==cn.or15.cargoverse.cargo.content.CargoKind.LIVING?8:fluid?20:1024, sale.dailyRestock());
            }
            assertEquals(sourceTable.sales().size(), tables.resolve(sourceTable.id()).orElseThrow().sales().size());
        }
        assertEquals(165, allItems.size());
    }
    @Test void abstractCargoSelectorsAreRejectedRatherThanRecreatingAbstractGoods() {
        var id=TradePointTestData.id("test:market");
        var json=TradePointTestData.json("{\"schema_version\":2,\"sales\":[{\"cargo_good\":\"minecraft:stone\"}],\"acquisitions\":[]}");
        assertThrows(IllegalArgumentException.class,()->ResourceTables.fromJson(Map.of(id,json)));
    }
    @Test void stationQuotesOwnPricesAndAcquisitionExperienceDefaultsToZero() {
        var table=ResourceTableDefinition.fromJson(TradePointTestData.id("test:quotes"), TradePointTestData.json("""
            {"schema_version":3,"sales":[{"rule_id":"iron","item":"minecraft:iron_ingot","unit_price":7,
             "stock":{"initial":10,"capacity":100,"daily_restock":2}}],
             "acquisitions":[{"rule_id":"glass","item":"minecraft:glass","unit_price":11}]}
            """));
        var sale=table.catalog().sales().getFirst();
        var acquisition=table.catalog().acquisitions().getFirst();
        assertEquals(7,sale.unitPrice());
        assertEquals(11,acquisition.unitPrice());
        assertEquals(0,acquisition.licenseExperiencePerItem());
        assertEquals(0,acquisition.prosperityExperiencePerItem());
        var configured=ResourceTableDefinition.fromJson(TradePointTestData.id("test:quotes"), TradePointTestData.json("""
            {"schema_version":3,"sales":[],"acquisitions":[{"rule_id":"iron","item":"minecraft:iron_ingot",
             "unit_price":9,"license_experience_per_item":2,"prosperity_experience_per_item":3}]}
            """)).catalog().acquisitions().getFirst();
        assertEquals(2,configured.licenseExperiencePerItem());
        assertEquals(3,configured.prosperityExperiencePerItem());
    }
    @Test void quoteExperienceRequiresNonnegativeIntegersAndIsNotAcceptedOnSales() {
        for(String value:java.util.List.of("-1","1.5","\"2\"")) {
            var json=TradePointTestData.json("""
                {"schema_version":3,"sales":[],"acquisitions":[{"rule_id":"iron","item":"minecraft:iron_ingot",
                 "unit_price":9}]}
                """);
            json.getAsJsonArray("acquisitions").get(0).getAsJsonObject()
                .add("license_experience_per_item",com.google.gson.JsonParser.parseString(value));
            assertThrows(IllegalArgumentException.class,()->ResourceTableDefinition.fromJson(TradePointTestData.id("test:q"),json));
        }
        var invalid=TradePointTestData.json("""
            {"schema_version":3,"sales":[{"rule_id":"iron","item":"minecraft:iron_ingot","unit_price":9,
             "license_experience_per_item":2}],"acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,()->ResourceTableDefinition.fromJson(TradePointTestData.id("test:q"),invalid));
    }
}
