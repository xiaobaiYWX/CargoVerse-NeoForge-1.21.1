package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.trade.production.ProductionLinePools;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointDefinitionTest {
    @Test void readsNestedConfigurationAndLinearCapacityGrowth() {
        var value = definition();
        assertEquals(id("cargoverse:rex"), value.manufacturer());
        assertEquals("直接显示的名称",value.displayName());
        assertEquals(2,value.techLevel());
        assertEquals(24000,value.ticksPerDay());
        assertEquals(120,value.inputCapacity(0));
        assertEquals(180,value.inputCapacity(2));
        assertEquals(240,value.outputCapacity(2));
        assertEquals(80,value.prosperityRequirementForNextLevel(1));
        assertFalse(value.pricing().dynamicEnabled());
    }
    @Test void acceptsAnExplicitManufacturerlessTradePoint() {
        var json = config();
        json.addProperty("manufacturer", "none");
        assertNull(definition(json).manufacturer());
    }
    @Test void rejectsRemovedSectionsAndTranslatedDisplayName() {
        for (String field : new String[]{"sales","acquisitions","output_resources","consumed_resources","dynamic_economy","cargo_sale"}) {
            var json = config(); json.add(field,new JsonObject());
            assertThrows(IllegalArgumentException.class,()->definition(json),field);
        }
        var json = config(); json.add("display_name",json("{\"translate\":\"old.key\"}"));
        assertThrows(IllegalArgumentException.class,()->definition(json));
        var missingManufacturer = config(); missingManufacturer.remove("manufacturer");
        assertThrows(IllegalArgumentException.class, () -> definition(missingManufacturer));
        var invalidManufacturer = config(); invalidManufacturer.addProperty("manufacturer", "invalid id");
        assertThrows(IllegalArgumentException.class, () -> definition(invalidManufacturer));
    }
    @Test void validatesDirectoryGroupingAndVersion() {
        for (String path : new String[]{"test:resource/test","test:esource/general/test","test:resource//test"}) {
            assertThrows(IllegalArgumentException.class,()->TradePointDefinition.fromJson(id(path),config()));
        }
        for (String group : new String[]{"resource","factory","market"})
            assertNotNull(TradePointDefinition.fromJson(id("addon:"+group+"/general/deep/test"),config()));
        var json = config(); json.addProperty("schema_version",2);
        assertThrows(IllegalArgumentException.class,()->definition(json));
    }
    @Test void validatesRangesAndPoolModesWithoutCoercion() {
        for (String value : new String[]{"0","-1","null","\"1\"","1e309"}) {
            var json = config(); json.getAsJsonObject("activity").add("expected_daily_trade_value",JsonParser.parseString(value));
            assertThrows(IllegalArgumentException.class,()->definition(json),value);
        }
        var response = config(); response.getAsJsonObject("activity").addProperty("response_rate",1.1);
        assertThrows(IllegalArgumentException.class,()->definition(response));
        var invalid = fixed("a"); invalid.addProperty("draw_count",2);
        var json = config(); json.getAsJsonArray("production_pools").add(invalid);
        var copy = json;
        assertThrows(IllegalArgumentException.class,()->definition(copy));
        var duplicate = config(); duplicate.getAsJsonArray("production_pools").add(fixed("a","a"));
        assertThrows(IllegalArgumentException.class,()->definition(duplicate));
    }
    @Test void validatesFixedReferencesEvenWhenGatedOrWeightZero() {
        var pools = ProductionLinePools.fromJson(Map.of(POOL,pool(line("a",ORE,0))),goods());
        var json = config(); json.getAsJsonArray("production_pools").add(fixed("a"));
        assertDoesNotThrow(()->definition(json).validatePools(pools));
        assertThrows(IllegalArgumentException.class,()->definition(json).validatePools(ProductionLinePools.EMPTY));
        var missing = config(); missing.getAsJsonArray("production_pools").add(fixed("missing"));
        assertThrows(IllegalArgumentException.class,()->definition(missing).validatePools(pools));
    }
    @Test void modulesAreTypedAndDoNotGenerateInventory() {
        var json = config();
        json.getAsJsonObject("modules").add("test_module", json("""
            {"min_prosperity_level":1,"definitions_pool":[
              {"weight":1,"definition":"addon:shop/first"},
              {"weight":0,"definition":"addon:shop/disabled"}]}
            """));
        var config = definition(json);
        assertEquals(1,config.modules().size());
        assertEquals(1, config.modules().get("test_module").minProsperityLevel());
        assertEquals(id("addon:shop/first"),
            TradePointModuleSelector.select("point-a", config).get("test_module").definition());
        var state = TradePointState.initial("port",0,config,cn.or15.cargoverse.trade.production.TradePointProductionLayout.EMPTY);
        assertTrue(state.inputsCargoUnits().isEmpty());
        assertTrue(state.outputCargoUnits().isEmpty());
    }
    @Test void rejectsInvalidModulePools() {
        for (String module : new String[]{
            "{\"min_prosperity_level\":1,\"definitions_pool\":[]}",
            "{\"min_prosperity_level\":1,\"definitions_pool\":[{\"weight\":0,\"definition\":\"addon:none\"}]}",
            "{\"min_prosperity_level\":99,\"definitions_pool\":[{\"weight\":1,\"definition\":\"addon:test\"}]}"
        }) {
            var json = config(); json.getAsJsonObject("modules").add("item_shop", json(module));
            assertThrows(IllegalArgumentException.class, () -> definition(json));
        }
    }
}
