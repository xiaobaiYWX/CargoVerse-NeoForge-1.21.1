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
    void manufacturerPreferencesRemainIndependentOfTheDeferredNpcMarket() throws Exception {
        var data=CargoDataSet.fromJson(TradePointTestData.bundled("cargo_containers"),TradePointTestData.bundled("manufacturers"));
        for(var manufacturer:data.manufacturers()) assertFalse(manufacturer.reputation().tradeContribution().cargoClassPreferences().isEmpty());
        var tables=ResourceTables.fromJson(TradePointTestData.bundled(ResourceTableDefinition.DIRECTORY));
        assertTrue(tables.all().stream()
            .filter(table -> !table.id().getPath().startsWith("market/test_station/"))
            .allMatch(table -> table.sales().isEmpty() && table.acquisitions().isEmpty()));
    }
}
