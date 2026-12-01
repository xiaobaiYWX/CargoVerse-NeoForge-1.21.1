package cn.or15.cargoverse.trade.resource;
import cn.or15.cargoverse.trade.TradePointTestData;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class ResourceTablesTest {
    @Test void formalLivingMarketsHaveFiniteBudgetsAndSupportedSpecies() throws Exception {
        var tables = ResourceTables.fromJson(TradePointTestData.bundled(ResourceTableDefinition.DIRECTORY));
        var formal = tables.all().stream().filter(t -> !t.id().getPath().startsWith("market/test_station/")).toList();
        var species = new java.util.HashSet<net.minecraft.resources.ResourceLocation>();
        for (var table : tables.all()) {
            if (table.id().getPath().startsWith("market/test_station/")) continue;
            for (var sale : table.sales()) {
                if (!(sale.identity() instanceof cn.or15.cargoverse.cargo.entity.LivingCargoIdentity living)) continue;
                species.add(living.entityType());
                assertTrue(sale.tracked() && sale.initial() > 0 && sale.capacity() >= sale.initial()
                    && sale.dailyRestock() > 0 && sale.dailyRestock() <= sale.capacity());
                assertTrue(formal.stream().filter(other -> !other.id().equals(table.id()))
                    .flatMap(other -> other.acquisitions().stream())
                    .anyMatch(buy -> buy.identity().equals(living) && buy.unitPrice() > sale.unitPrice()),
                    "No inter-station delivery option for " + table.id() + ": " + living);
                assertFalse(table.acquisitions().stream().anyMatch(buy -> buy.identity().equals(living)),
                    "Same-station living overlap: " + table.id());
            }
            for (var buy : table.acquisitions()) {
                if (!(buy.identity() instanceof cn.or15.cargoverse.cargo.entity.LivingCargoIdentity living)) continue;
                species.add(living.entityType());
                assertTrue(buy.dailyLimit() > 0, "Unlimited living farm payout: " + table.id());
                assertTrue(buy.unitPrice() > 0 && buy.licenseExperiencePerItem() >= 0);
            }
        }
        assertFalse(species.contains(TradePointTestData.id("minecraft:wither")));
        assertFalse(species.contains(TradePointTestData.id("minecraft:ender_dragon")));
        for (var entity : species) {
            var fileId = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(entity.getNamespace(), "living/" + entity.getPath());
            var path = cn.or15.cargoverse.test.CargoVerseTestKit.projectRoot()
                .resolve("src/main/resources/data/" + entity.getNamespace() + "/cargoverse_entity_properties/" + fileId.getPath() + ".json");
            var definition = cn.or15.cargoverse.cargo.entity.EntityPropertyDefinition.fromJson(fileId,
                TradePointTestData.json(java.nio.file.Files.readString(path)));
            assertEquals(entity, definition.entity());
            assertTrue(definition.spaceUnits() > 0);
        }
    }
    @Test void manufacturerLivingRolesIncludeBreedingResearchAndDefense() throws Exception {
        var tables = ResourceTables.fromJson(TradePointTestData.bundled(ResourceTableDefinition.DIRECTORY));
        var vbs = tables.all().stream().filter(t -> t.id().getPath().equals("factory/sky_station/biosystems_station")).findFirst().orElseThrow();
        var hri = tables.all().stream().filter(t -> t.id().getPath().equals("factory/sky_station/precision_center")).findFirst().orElseThrow();
        var bds = tables.all().stream().filter(t -> t.id().getPath().equals("factory/sky_station/defense_arsenal")).findFirst().orElseThrow();
        for (String name : java.util.List.of("cow", "pig", "sheep")) {
            var identity = new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(TradePointTestData.id("minecraft:" + name));
            assertTrue(vbs.sales().stream().anyMatch(r -> r.identity().equals(identity) && r.minProsperityLevel() <= 1));
        }
        for (String name : java.util.List.of("chicken", "rabbit", "bee", "cod", "salmon")) {
            var identity = new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(TradePointTestData.id("minecraft:" + name));
            assertTrue(vbs.acquisitions().stream().anyMatch(r -> r.identity().equals(identity)));
        }
        for (String name : java.util.List.of("zombie", "creeper", "guardian", "shulker")) {
            var identity = new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(TradePointTestData.id("minecraft:" + name));
            assertTrue(hri.acquisitions().stream().anyMatch(r -> r.identity().equals(identity)));
            assertFalse(tables.all().stream().filter(t -> !t.id().getPath().startsWith("market/test_station/"))
                .flatMap(t -> t.sales().stream()).anyMatch(r -> r.identity().equals(identity)));
        }
        var golem = new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(TradePointTestData.id("minecraft:iron_golem"));
        assertTrue(bds.sales().stream().anyMatch(r -> r.identity().equals(golem) && r.minProsperityLevel() >= 3
            && r.dailyRestock() == 1 && r.capacity() <= 2));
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
        assertEquals(26,tables.all().size());
        for(var definition:tables.all()) {
            if (definition.id().getPath().startsWith("market/test_station/")) continue;
            assertFalse(definition.sales().isEmpty()); assertFalse(definition.acquisitions().isEmpty());
            assertFalse(tables.resolve(definition.id()).orElseThrow().sales().isEmpty());
            assertFalse(tables.resolve(definition.id()).orElseThrow().acquisitions().isEmpty());
        }
        var a = tables.all().stream().filter(d -> d.id().getPath().equals("market/test_station/a")).findFirst().orElseThrow();
        var b = tables.all().stream().filter(d -> d.id().getPath().equals("market/test_station/b")).findFirst().orElseThrow();
        assertEquals(102, a.sales().size());
        assertEquals(93, b.sales().size());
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
        assertEquals(195, allItems.size());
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
