package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointTestData;
import cn.or15.cargoverse.trade.resource.ResourceTableDefinition;
import cn.or15.cargoverse.trade.resource.ResourceTables;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ManufacturerResourcesTest {
    @Test
    void bundledManufacturerTextAndReputationTitlesHaveBothTranslations() throws Exception {
        var manufacturers = TradePointTestData.bundled("manufacturers");
        for (String locale : new String[]{"zh_cn", "en_us"}) {
            var language = JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/assets/cargoverse/lang", locale + ".json"))).getAsJsonObject();
            for (var entry : manufacturers.entrySet()) {
                var manufacturer = ManufacturerDefinition.fromJson(entry.getKey(), entry.getValue().getAsJsonObject());
                var texts = new java.util.ArrayList<CargoDataText>();
                texts.add(manufacturer.displayName());
                texts.add(manufacturer.description());
                var levels = manufacturer.reputation().levels();
                assertTrue(levels.size() > 1, "Placeholder reputation: " + entry.getKey());
                var titles = new HashSet<String>();
                for (var level : levels) {
                    texts.add(level.displayName());
                    assertEquals(Math.rint(level.requiredPoints()), level.requiredPoints());
                    var key = level.displayName().toJson().getAsJsonObject().get("translate").getAsString();
                    assertTrue(language.has(key), locale + ": " + key);
                    assertTrue(titles.add(language.get(key).getAsString()), "Repeated title: " + entry.getKey());
                }
                for (var text : texts) {
                    var key = text.toJson().getAsJsonObject().get("translate").getAsString();
                    assertTrue(language.has(key), locale + ": " + key);
                    assertFalse(language.get(key).getAsString().isBlank(), locale + ": " + key);
                }
            }
        }
    }

    @Test
    void everyPreferredClassCanBeDeliveredToAnAffiliatedFormalStation() throws Exception {
        var data = CargoDataSet.fromJson(TradePointTestData.bundled("cargo_goods"),
            TradePointTestData.bundled("cargo_containers"), TradePointTestData.bundled("manufacturers"));
        var tables = ResourceTables.fromJson(TradePointTestData.bundled(ResourceTableDefinition.DIRECTORY), data);
        var points = TradePointDefinitionReloadListener.parseDefinitions(
            TradePointTestData.bundled(TradePointDefinition.DIRECTORY), tables);
        for (var manufacturer : data.manufacturers()) {
            var accepted = new HashSet<net.minecraft.resources.ResourceLocation>();
            for (var point : points.values()) {
                if (point.id().getPath().contains("/test_station/")
                    || !manufacturer.id().equals(point.manufacturer())) continue;
                tables.resolve(point.resourceTable()).orElseThrow().acquisitions()
                    .forEach(acquisition -> accepted.add(acquisition.cargoGood()));
            }
            var preferences = manufacturer.reputation().tradeContribution()
                .cargoClassPreferences();
            assertFalse(preferences.isEmpty(), "No preferences for " + manufacturer.id());
            for (var preference : preferences.entrySet()) {
                var matching = data.goods().stream()
                    .filter(good -> good.cargoClass() == preference.getKey()).toList();
                assertFalse(matching.isEmpty(), "Unmatched preferred class: "
                    + manufacturer.id() + "/" + preference.getKey().id());
                var deliverable = matching.stream()
                    .filter(good -> accepted.contains(good.id())).toList();
                assertFalse(deliverable.isEmpty(), manufacturer.id()
                    + " never acquires preferred class " + preference.getKey().id());
                assertTrue(deliverable.stream().allMatch(good -> good.baseValue() > 0),
                    "Preferred class contains a deliverable good that cannot award reputation: "
                        + preference.getKey().id());
            }
        }
    }
}
